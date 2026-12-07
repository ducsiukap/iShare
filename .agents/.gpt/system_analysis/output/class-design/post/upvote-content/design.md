# Đặt trạng thái upvote bài và bình luận — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:upvote-content revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M12-001 có47nhánh cho Post Star/Comment Star, thêm/rút, quyền/cờ và badge. AUT-M12-006 chỉ handoff thông báo của actualdelta trong scope này; lịch danh hiệu/batch bảng thuộc statisticsTV2, không tạo feature riêng ởPost.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md)
- [SC-M12.md](../../../../../../../docs/specs/scenarios/M12/SC-M12.md)
- [US-M12.md](../../../../../../../docs/specs/us/US-M12.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [Upvote.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Upvote.java)
- [Comment.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Comment.java)
- [CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java)
- [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Phân tích theo SC: boundary, từng control và owner

| Control / SC trigger | in/out/sub | Operation / logical owner / kết quả |
|---|---|---|
| Nút/count Post hoặc Comment | sub/out | setState(target,active), UpvoteView |
| active boolean | in | Desired state, khôngtoggle |
| Actualtransition | system | StatisticsService immediatepoints/badges +NotificationService |
| SSE receipt | out | Sau commit, no transportunderlock |

### SC-M12-001 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Cường bấm upvote trên P1 của An. | P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT | M2 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| M2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. | P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại | END:SUCCESS | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

## 3. Thiết kế client: composition, state, API và UML

UpvoteButton dùng trong post và comment, nhận target type/id và server active/count. Click capture desiredActive=!currentActive, không gửi toggle. Trong pending disable nút để giữ thứ tự ý định, không cộng/trừ điểm hoặc count optimistic. Nút của chính mình ẩn/disabled; Guest click nhắc login, không tự replay command. Unknown network outcome: đọc lại active/count rồi cho người dùng quyết định, không đảo active để “hoàn tác”. HEAVY không disable; FULLY_LOCKED chặn cả thêm và rút, COMMENT_LOCKED vẫn upvote được. AllowedActions chỉ UX, server recheck. Không trả tổng điểm riêng tư của tác giả cho người cho chỉ vì mutation thành công.

```mermaid
classDiagram
    direction TB
    namespace View {
      class UpvoteButton {
        +button Button
        +count Text
        +pendingStatus Status
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view UpvoteView
        -target ContentRef
        -desiredActive boolean
        +load() Promise~void~
        +setUpvote(input) Promise~void~
        +setCommentUpvote(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
        +setUpvote(postId,input) Promise~UpvoteView~
        +setCommentUpvote(commentId,input) Promise~UpvoteView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class UpvoteView {
        +target ContentRef
        +active boolean
        +count number
        +effectiveAt string nullable
      }
    }
    UpvoteButton --> PostApi
    PostApi --> SharedApi
    UpvoteButton --> UpvoteView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-02--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--anonymous--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--banned--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop--dark.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--deleted--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--flagged--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--forbidden--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--group-mod--desktop.dc.html): 45input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--guest--desktop.dc.html): 33input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--hidden--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--loading--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked-full--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--long--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--menu-muted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu-muted--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod--desktop.dc.html): 48input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod-hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod-hidden--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--not-found--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner--desktop.dc.html): 49input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-mod-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-mod-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-self-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-self-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--pending--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--poll-closed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--poll-closed--desktop.dc.html): 38input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected-ai--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--results-visible--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--results-visible--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--review--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--review-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review-deleted--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--scanning--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--scanning--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--tag-disabled--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--voted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--voted--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--default--desktop--dark.dc.html): 27input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--default--desktop.dc.html): 27input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--deleted--desktop.dc.html): 25input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--editing--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--editing--desktop.dc.html): 34input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--empty--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--guest--desktop.dc.html): 20input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--hidden--desktop.dc.html): 24input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--loading--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--locked--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--locked-full--desktop.dc.html): 15input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--long--desktop.dc.html): 39input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-group-mod--desktop.dc.html): 29input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-mod--desktop.dc.html): 29input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-other--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-other--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-own--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-own--desktop.dc.html): 29input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--replying--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--replying--desktop.dc.html): 34input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--validation--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--warned--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--default--desktop--dark.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--default--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--deleted--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--forbidden--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--hidden--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

Upvote thuộc post theo ADR001. UpvoteWorkflow điều phối owner Post UpvoteService, UserMutationAccess, GroupInteractionAccess, StatisticsService và NotificationService; required writes join cùng tx. UpvoteService chỉ repository thuộc post. Statistics quyết định điểm/badge và currenttotal, không cập nhật bảng tuần/tháng tức thời. Notification sở hữu cửa sổ gộp5 phút và CountedUpvoter. Mỗi actual transition tạo đúng một typed delta tới từng owner, không phát lại từ nhiều UC. SSE sau commit, không broker/outbox.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class UpvoteController {
        +setPost(actor,id,command) ApiResponse~UpvoteView~
        +setComment(actor,id,command) ApiResponse~UpvoteView~
      }
      class UpvoteWorkflow {
        +setState(actor,target,active) UpvoteView
      }
    }
    namespace Service {
      class UserMutationAccess {
        +lockActorsAndRecipient(actor,authorId) ActorGrant
      }
      class GroupInteractionAccess {
        +requireCurrentUpvoteAccess(actor,groupId) GroupGrant
      }
      class FeatureFlagService {
        +requireGamificationOrAdmin(actor) void
      }
      class UpvoteService {
        <<interface>>
        +targetHeader(target) UpvoteTargetHeader
        +setState(actor,target,active) UpvoteDelta
        +view(actor,target) UpvoteView
      }
      class UpvoteServiceImpl {
        +targetHeader(target) UpvoteTargetHeader
        +setState(actor,target,active) UpvoteDelta
        +view(actor,target) UpvoteView
      }
      class StatisticsService {
        +applyUpvoteDelta(delta) StatisticsReceipt
      }
      class NotificationService {
        +recordUpvoteDelta(delta) NotificationReceipt
        +recordEarnedBadges(receipt) NoticeReceiptList
        +publishAfterCommit(receipts) void
      }
    }
    namespace Repository {
      class PostRepository {
        +findByIdForUpdate(id) Optional~Post~
      }
      class CommentRepository {
        +findByIdForUpdate(id) Optional~Comment~
      }
      class UpvoteRepository {
        +findForActorAndTarget(actor,target) Optional~Upvote~
        +save(upvote) Upvote
        +delete(upvote) void
        +countForTarget(target) long
      }
      class UpvoteChangeRepository {
        +append(delta) ChangeReceipt proposed
      }
    }
    namespace Entity {
      class Upvote {
        +id Long
        +upvotedAt Instant
        +upvoter User nullable
        +post Post nullable
        +comment Comment nullable
        +Upvote(now,user,post,comment)
      }
      class Post {
        +lockLevel PostLockLevel
        +isPointsDeducted boolean
      }
      class Comment {
        +modState CommentModState
        +deletedAt Instant nullable
        +isPointsDeducted boolean
      }
      class UpvoteDelta {
        +changed boolean
        +added boolean
        +target ContentRef
        +giverId long
        +authorId long
        +effectiveAt Instant
        +pointsEligible boolean
        +changeId UUID proposed
      }
    }
    UpvoteController --> UpvoteWorkflow
    UpvoteWorkflow --> UserMutationAccess
    UpvoteWorkflow --> GroupInteractionAccess
    UpvoteWorkflow --> FeatureFlagService
    UpvoteWorkflow --> UpvoteService
    UpvoteWorkflow --> StatisticsService
    UpvoteWorkflow --> NotificationService
    UpvoteServiceImpl ..|> UpvoteService
    UpvoteServiceImpl --> PostRepository
    UpvoteServiceImpl --> CommentRepository
    UpvoteServiceImpl --> UpvoteRepository
    UpvoteServiceImpl --> UpvoteChangeRepository
    PostRepository --> Post
    CommentRepository --> Comment
    UpvoteRepository --> Upvote
    UpvoteServiceImpl --> UpvoteDelta
    namespace NotificationOwner {
      class NotificationRepository {
        +lockLatestUpvoteWindow(content) Optional~Notification~
        +saveOrUpdateNotification(content,window) Notification
      }
      class CountedUpvoterRepository {
        +exists(notificationId,giverId) boolean
        +save(row) CountedUpvoter
      }
      class CountedUpvoter {
        +CountedUpvoter(notification,upvoter)
      }
    }
    NotificationService --> NotificationRepository
    NotificationService --> CountedUpvoterRepository
    CountedUpvoterRepository --> CountedUpvoter
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type ContentRef={type:'POST'|'COMMENT';id:number}
type SetUpvoteCommand={active:boolean}
type UpvoteView={target:ContentRef;active:boolean;count:number;effectiveAt:string|null}
```
PUT `/api/v1/posts/{id}/upvote` hoặc `/api/v1/comments/{id}/upvote` body `{active:true|false}`:200 desired/current DTO kể cả no-op;400 missing/notboolean;401 guest;403 self/private/banned;404 missing/invisible masked;409 FULL/stateconflict;503 Gamificationoff nonADMIN. READ active/count lấy qua read-post/commentread, không dùng mutation để dò privatecontent.

Source Upvote chỉ id/upvotedAt/upvoter?/post?/comment?. Row hiện hữu là active; withdraw DELETE row và re-add tạo row mới với timestamp mới, không bịa field isActive/withdrawnAt. `new Upvote(now,userRef,post,null)` hoặc `(now,userRef,null,comment)`. Đề xuất checkXOR,partialunique actor+post/actor+comment với actorNOTNULL, FKgiver SETNULL theo userdeletion contract; nullgiver row vẫn đóng góp count/point của recipient.

Để batch tuần/tháng và cửa sổ retry không mất lịch sử, cần immutable UpvoteChange/receipt proposed (changeId,target,giverRef nullable,recipientRef,operation,effectiveAt,changedAt,appliedPointDelta) hoặc history tương đương trong statisticsowner. Bảng mới chưa ởsource, không dùng currentUpvote rows để khẳng định lịch sử kỳ đúng. DR-POST-UPVOTE-HISTORY cần thống nhất ownership/historyvới statistics, không tạo doubleledger haiowner. Currentstate idempotent nhờ rowlock+unique, history/points chỉactualdelta.

StatisticsService.applyUpvoteDelta trả pointreceipt với appliedamount vànewbadgeRefs, joinsameTx. +2Post/+1Comment khi tínhđiểm; rút trừ đúngđãcộng, isPointsDeducted không cộng/trừlặp. Mốc25/100/300/600/1000 uniqueearnedbadge, persisted badge khôngthu hồi khiđiểmgiảm. Không trả recipienttotal choFEgiver nếukhôngcó quyền; M02 đọc tổngtức thời quaownerview.

Notification source Notification(eventType,isRead,occurredAt,lastUpdatedAt,appealLink,recipient,actor,post,comment,group,report,warning,ban,appeal,proposal,badge,earnedTitle); CountedUpvoter(notification,upvoter). Ownerwindow5min từoccurredAt đầu tiên, exactdeadline mởwindowmới; rútgiữnotification/counteddistinct, readdsamegiver tronglivewindow khôngđếmthêm. NoSMTP, noextra milestoneevent. NotificationRepository/CountedUpvoterRepository chỉnotificationservice dùng.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. PUT active=true/false là trạng thái đích, không toggle. Header scalar xác định parentPost/recipient; khóa các User ID tăng dần rồi Post→Comment, kiểm lại header và current authority dưới lock. Guest/BANNED actor bị chặn; HEAVY được thao tác.
2. GamificationOFF chỉ ADMIN được miễn cờ. Mọi actor vẫn phải khác tác giả nội dung, được xem/tương tác và có quyền Group hiện tại. FULLY_LOCKED chặn cả thêm/rút trên Post và Comment; COMMENT_LOCKED không cấm upvote. ADMIN không bypass Private membership/self/full guard.
3. Row Upvote tồn tại nghĩa active. Desired bằng current trả200 không sửa timestamp/điểm/notice. Actual add tạo Upvote(now,user,post,null) hoặc(null,comment); withdraw DELETE đúng row actor sau capture context. Re-add có effectiveAt mới. Giver đã DELETED=null vẫn giữ row/count/điểm người nhận.
4. Chỉ actual transition ghi immutable receipt/history đề xuất, gọi Statistics cùng transaction: +2Post/+1Comment nếu đang tính điểm, rút đúng số đã cộng; không trừ/cộng lại nội dung đã bị deduction. Badge mới xét ngay mốc25/100/300/600/1000, unique recipient+badge; rút không thu hồi badge. Bảng kỳ không tính lại tức thời.
5. Một delta gọi Notification owner đúng một lần. Gộp riêng từng nội dung, cửa sổ5 phút từ lượt đầu không gia hạn; CountedUpvoter giữ distinct giver khi rút/re-add. Phải persist Notification trước tạo FK CountedUpvoter. Rút giữ thông báo, badge chính là milestone, không event mốc điểm thứ hai/no email.
6. Required Upvote/points/badge/DB notice cùng transaction; any failure rollback toàn bộ. SSE sau commit, lỗi transport không đảo DB. Không trả recipient total riêng tư cho giver nếu presentation policy không cho.
7. Current rows không đủ lịch sử kỳ qua nhiều lần add/rút/add, cần DR-POST-UPVOTE-HISTORY thống nhất owner Statistics. Active rows+history thêm schema nhưng giữ được timeline; chỉ thêm withdrawnAt trên một row không lưu đủ nhiều chu kỳ. GAP003/005/006 vẫn cần review.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as UpvoteButton
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    P->>API: getPost(postId)
    API->>H: apiFetch initial model
    H->>BE: GET /api/v1/posts/id
    BE-->>H:200 PostDetailView or denied
    H-->>API: validated initial data
    API-->>P: current model
    alt Đặt upvote bài
    U->>P: Đặt upvote bài
    P->>P: validate and capture SetUpvoteCommand
    P->>API: setUpvote(postId,input)
    API->>H: apiFetch setUpvote
    H->>BE: PUT /api/v1/posts/id/upvote
    BE-->>H: UpvoteView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: UpvoteView
    else Đặt upvote bình luận
    U->>P: Đặt upvote bình luận
    P->>P: validate and capture SetUpvoteCommand
    P->>API: setCommentUpvote(commentId,input)
    API->>H: apiFetch setCommentUpvote
    H->>BE: PUT /api/v1/comments/commentId/upvote
    BE-->>H: UpvoteView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: UpvoteView
    end
    P->>P: finalize pending for live request
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Khởi mở dùng read-post contract để lấy model/allowedActions; không lấy quyền từ role trên FE.

2. Chụp route generation và auth epoch, hủy/loại response cũ khi chuyển trang hoặc tài khoản.

3. Normal read, contextual review nếu flow yêu cầu phải thay bằng endpoint context riêng đã mô tả.

4. Model được BE lọc; chỉ dựng controls khi có quyền, lỗi không đưa dữ liệu cũ lên màn hình.

5. Numeric envelope, đọc scalar view thay JPA entity.

6. Khởi tạo state từ phiên bản/quyền hiện hành; model chỉ giúp UX, command vẫn phải recheck.

7. Actor chủ động thực hiện nhánh Đặt upvote bài; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

8. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

9. Feature API nhận đúng SetUpvoteCommand, actor/role từ credential chứ không body.

10. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

11. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

12. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

13. Giữ status/data.errors và domain details, không điều khiển bằng message.

14. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

15. Actor chủ động thực hiện nhánh Đặt upvote bình luận; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

16. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

17. Feature API nhận đúng SetUpvoteCommand, actor/role từ credential chứ không body.

18. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

19. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

20. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

21. Giữ status/data.errors và domain details, không điều khiển bằng message.

22. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

23. Refresh DTO/cache theo committed state, bỏ stale result; khôi phục focus/aria-live. Không làm mất draft của command khác trên cùng trang.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as UpvoteController
    participant W as UpvoteWorkflow
    participant U as UserMutationAccess
    participant F as FeatureFlagService
    participant G as GroupInteractionAccess
    participant A as UpvoteServiceImpl
    participant P as PostRepository
    participant CR as CommentRepository
    participant R as UpvoteRepository
    participant E as Upvote
    participant S as StatisticsService
    participant N as NotificationService
    participant HIST as UpvoteChangeRepository
    C->>W: setState(actor,target,active)
    W->>A: targetHeader(target)
    A-->>W: target header
    W->>U: lockActorsAndRecipient(actor,authorId)
    W->>F: requireGamificationOrAdmin(actor)
    W->>G: requireCurrentUpvoteAccess(actor,groupId)
    W->>A: setState(actor,target,active)
    A->>P: findByIdForUpdate(parentPostId)
    opt Comment target
    A->>CR: findByIdForUpdate(commentId)
    end
    A->>R: findForActorAndTarget(actor,target)
    R-->>A: Optional current active Upvote
    alt Desired equals current state
    A-->>W: changed=false
    else Actual add
    A->>E: new Upvote(now,userRef,postOrNull,commentOrNull)
    A->>R: save(upvote)
    A-->>W: changed=true added delta
    else Actual withdraw
    A->>R: delete(currentUpvote)
    A-->>W: changed=true removed delta
    end
    opt Actual change requires immutable receipt
    A->>HIST: append(delta)
    end
    opt changed=true only
    W->>S: applyUpvoteDelta(delta)
    S-->>W: StatisticsReceipt and newly earned badges
    W->>N: recordUpvoteDelta(delta)
    N-->>W: NotificationReceipt
    W->>N: recordEarnedBadges(receipt)
    end
    W->>A: view(actor,target)
    A->>R: countForTarget(target)
    R-->>A: committed candidate count
    A-->>W: UpvoteView
    W->>N: publishAfterCommit(receipts)
    W-->>C:200 UpvoteView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. PUT boolean active bắt buộc, không body actor/author/delta/count/points.

2. Minimal scalar authorId,parentPostId/groupId; missing404; header không được serialize cho client.

3. Comment target phải gắn đúng parentPost; không lock child trước parent.

4. User IDs tăng dần để serialize giver/currentauthority và recipientpoints; current session, BANNED actor403, HEAVY vẫn được.

5. OFF nonADMIN503 bận; MODERATOR không được miễn. ADMIN vẫn phải mọi guard còn lại.

6. Public ngoài nhóm allowed; Private phải member, lockedgroup hoặc GroupOFF theo currentrolepolicy từ groupowner.

7. Join workflow transaction, recheck target author/parent sau header để tránh TOCTOU.

8. Postlock trước Comment/Upvote; current publish/mod/full-lock/groupremoved guards, không contextualreview bypass.

9. Check same parent, visible modState/deletedAt/isRemovedFromGroup; no commentthread phantom.

10. Actor != contentauthor, FULL chặn cả add/remove, desired no-op cũng không cấp bypass access.

11. Source row tồn tại=active, không có isActive/withdrawnAt trong source.

12. Không UPDATE timestamp/điểm/badge/notice; no-op request200 currentview nếu guards hợp lệ.

13. Constructor4args source, exactlyone contentFK; now sau lock, re-add là timestamp mới.

14. Partial unique(actor,post) hoặc(actor,comment), upvoter nullable giữ row khi giver DELETED.

15. Count +1; changeId đề xuất persistent receipt; không tin FE cho pointsEligible.

16. Chỉ row của actor trên target, không xóa CountedUpvoter/notification lịch sử.

17. Count -1, lưu original effectiveAt/point context trước delete, không tái tính bằng clock mới.

18. Post owner ghi lịch sử transition cùng tx trước bàn giao points/notice. DR-POST-UPVOTE-HISTORY cần thống nhất statistics schema; không dùng current-row timestamp thay mọi chu kỳ.

19. Statisticsowner +2post/+1comment, rút đúng đãcộng, isPointsDeducted không doubleapply. Cùng tx vớiUpvote.

20. Immediate total/currentprofile, uniqueearnedbadge mốc25/100/300/600/1000, không thu hồi badge khi rút, không tính lại bảng kỳ.

21. AUT006 một lần, gộp percontent5min từfirst; withdraw giữ notice, readd cùngngười trongwindow không tăngdistinct.

22. DB effect sameTx, error rollbackupvote/points/badge; transport không gọi tronglock.

23. Mỗi badge đúng1notice, mốcđiểm chínhlàbadge, không thêm notification milestone riêng/noemail.

24. Count includes rows upvoter=null khi giver deleted; không lọcjoinUserACTIVE để làm mấtcount/points.

25. Batched count/queryindex; không load allUpvotes graph.

26. TrảDTOactive/count/effectiveAt, không authorprivate total nếu policykhôngcho.

27. Commit proxy boundary trước HTTP200; nếu commitfail không gửiack.

28. SSE saucommit, disconnected không rollback hoặc tạo lạiDBnotification.

29. Không optimistic tăngđiểmFE hoặc tựreplay toggles.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as UpvoteWorkflow
    participant N as NotificationService
    participant R as NotificationRepository
    participant C as CountedUpvoterRepository
    participant E as CountedUpvoter
    W->>N: recordUpvoteDelta(delta)
    alt Added
    N->>R: lockLatestUpvoteWindow(content)
    R-->>N: current window or none
    N->>C: exists(notificationId,giverId)
    opt New distinct giver in live window or new window
    N->>R: saveOrUpdateNotification(content,window)
    N->>E: new CountedUpvoter(notificationRef,userRef)
    N->>C: save(countedUpvoter)
    end
    else Withdrawn
    N->>N: retain existing notification unchanged
    end
    N-->>W: receipt for commit
```

[![Sequence — notification-sequence](diagrams/notification-sequence.svg)](diagrams/notification-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Đúng một call cho actualtransition; no-op khôngcall. Giver/recipient theo verifieddomaincontext.

2. Ownernotification query event/source, lock serialize firstwindow; không grouping tất cả bài tác giả.

3. occuredAt làfirsttimestamp, deadline=occurredAt+5min không lastUpdatedAt+5min.

4. Không tính lại người đãwithdraw/readd trongwindow. Tên/bảnxóaPII theoUserPresentation, không pháanonymouspolicy.

5. Firstadd tạoimmediate notice, subsequentdistinct update theoM07. Target post/comment riêng, noSMTP.

6. Constructor2args source, unique(notification,upvoter) đề xuất; rút không xóarow này.

7. Không overwritefirstwindowtime; lastUpdatedAt chỉ làUIupdatedtime.

8. Khôngxóanotice/CountedUpvoter, không âmcountnotice, khôngmởwindowmới chỉvìrút.

9. Ownerwrites join sameTx, khôngtransactionREQUIRES_NEW; SSE saucommit ởworkflow.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M12-001 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Bài P1 có upvote hiệu lực của Cường nên lần bấm là rút | E1.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E2 | user-choice | M1 | Bình luận C1 chưa có upvote hiệu lực của Cường | E2.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E3 | user-choice | M1 | Bình luận C1 có upvote hiệu lực của Cường nên lần bấm là rút | E3.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E4 | user-choice | M1 | Cường bấm tiếp sau khi đã rút ở thời điểm cũ | E4.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E5 | user-choice | M1 | Một chu kỳ bật→rút→bật, mỗi lượt được actor chủ động bấm | E5.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-26 |
| E6 | system | M1 | Cường HEAVY vẫn đánh giá bài viết | E6.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E7 | system | M1 | Bài cha chỉ Khóa bình luận, yêu cầu upvote P1 không thuộc Khóa toàn bộ | E7.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E8 | system | M1 | Cường HEAVY vẫn đánh giá bình luận | E8.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E9 | system | M1 | Bài cha chỉ Khóa bình luận, yêu cầu upvote C1 không thuộc Khóa toàn bộ | E9.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E10 | system | M1 | An cố tự upvote P1 | E10.1 | FR-M12-01.07, FR-M12-01.06, BR-M12-03 |
| E11 | system | M1 | Upvote mới trên P1 khi bài cha Khóa toàn bộ | E11.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E12 | system | M1 | Rút trên P1 khi bài cha Khóa toàn bộ | E12.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E13 | system | M1 | P1 Đã xóa trước khi xử lý yêu cầu | E13.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E14 | system | M1 | P1 Bị ẩn trước khi xử lý yêu cầu | E14.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E15 | system | M1 | An cố tự upvote C1 | E15.1 | FR-M12-01.07, FR-M12-01.06, BR-M12-03 |
| E16 | system | M1 | Upvote mới trên C1 khi bài cha Khóa toàn bộ | E16.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E17 | system | M1 | Rút trên C1 khi bài cha Khóa toàn bộ | E17.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E18 | system | M1 | C1 Đã xóa trước khi xử lý yêu cầu | E18.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E19 | system | M1 | C1 Bị ẩn trước khi xử lý yêu cầu | E19.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E20 | user-choice | M1 | Đánh giá bài nhóm Public, Cường người ngoài nhóm | E20.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M11-03.08, FR-M11-03.13 |
| E21 | user-choice | M1 | Đánh giá bài nhóm Private, Cường thành viên nhóm | E21.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M11-03.08, FR-M11-03.13 |
| E22 | system | M2 | P1 thuộc Private, Cường không thành viên kể cả vừa Public→Private sau lần tải | E22.1 | FR-M12-01.11, BR-M12-04, FR-M11-02.03, FR-M11-03.07 |
| E23 | system | M2 | P1 thuộc nhóm Bị khóa | E23.1 | FR-M11-16.04 |
| E24 | system | M2 | P1 thuộc nhóm có cờ Group Tắt và Cường không ADMIN | E24.1 | FR-M11-17.08 |
| E25 | system | M2 | Tài khoản người thao tác chuyển BANNED | E25.1 | FR-M01-05.06 |
| E26 | system | M2 | Một trong các lượt đã cho An trước đây thuộc tài khoản nay DELETED | E26.1 | FR-M12-01.01, FR-M12-01.03, FR-M12-01.13, FR-M12-02.01, FR-M12-02.04, BR-M12-05, BR-M12-07, FR-M01-12.09, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E27 | system | M1 | Post Star mới làm tổng 23→25 vượt mốc 25 | E27.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E28 | system | M1 | Post Star mới làm tổng 99→101 vượt mốc 100 | E28.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E29 | system | M1 | Post Star mới làm tổng 299→301 vượt mốc 300 | E29.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E30 | system | M1 | Post Star mới làm tổng 599→601 vượt mốc 600 | E30.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E31 | system | M1 | Post Star mới làm tổng 999→1001 vượt mốc 1000 | E31.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E32 | system | M2 | Gamification Tắt và người yêu cầu không ADMIN | E32.1 | FR-M12-08.01, FR-M12-08.02, FR-M12-08.03, FR-M12-08.04, FR-M12-08.05, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.09, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E33 | system | M1 | Tác giả An bị loại khỏi bảng vì HEAVY vẫn nhận điểm khi người khác đánh giá hợp lệ | E33.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-04.19, FR-M12-07.01, FR-M12-07.02, BR-M12-20, BR-M12-27, FR-M14-01.06 |
| E34 | system | M1 | Tác giả An bị loại khỏi bảng vì BANNED vẫn nhận điểm khi người khác đánh giá hợp lệ | E34.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-04.19, FR-M12-07.01, FR-M12-07.02, BR-M12-20, BR-M12-27, FR-M14-01.06 |
| E35 | system | M1 | ACT-001 — Guest yêu cầu upvote. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E35.1 | FR-M12-01.08, BR-M12-04 |
| E36 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; thêm Post Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E36.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E37 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; rút Post Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E37.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E38 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; thêm Comment Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E38.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E39 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; rút Comment Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E39.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E40 | system | M1 | ACT-008 — Mod không qua cờ Gamification Tắt. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E40.1 | FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E41 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; thêm Post Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E41.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E42 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; rút Post Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E42.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E43 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; thêm Comment Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E43.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E44 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; rút Comment Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E44.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E45 | system | M1 | ACT-007 — ADMIN qua cờ nhưng bị chặn vìtự upvote. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E45.1 | FR-M12-01.07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E46 | system | M1 | ACT-007 — ADMIN qua cờ nhưng bị chặn vìbài cha Khóa toàn bộ. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E46.1 | FR-M12-01.10, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E47 | system | M1 | ACT-007 — ADMIN qua cờ nhưng bị chặn vìnhóm Private mình không thành viên. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E47.1 | FR-M12-01.11, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 200 | Actual withdraw: count-1, điểm trừ đúng đã cộng khieligible; giữ thông báo đã tạo, không mất badge. |
| E2 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E3 | 200 | Actual withdraw: count-1, điểm trừ đúng đã cộng khieligible; giữ thông báo đã tạo, không mất badge. |
| E4 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E5 | 200 each actor command | Chu kỳ add→withdraw→add là3intent, timestamps mới khiadd, không double-notice distinct trong5min. |
| E6 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E7 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E8 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E9 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E10 | 403 | Self upvote bị chặn, kể cả ADMIN qua cờ; no writes. |
| E11 | 409 | Parent FULLY_LOCKED chặn cả thêm/rút post/comment; no delta. |
| E12 | 409 | Parent FULLY_LOCKED chặn cả thêm/rút post/comment; no delta. |
| E13 | 404/403 theo read policy | Không còn visible/interactable, không tạo/rút Upvote hoặc point/notice. |
| E14 | 404/403 theo read policy | Không còn visible/interactable, không tạo/rút Upvote hoặc point/notice. |
| E15 | 403 | Self upvote bị chặn, kể cả ADMIN qua cờ; no writes. |
| E16 | 409 | Parent FULLY_LOCKED chặn cả thêm/rút post/comment; no delta. |
| E17 | 409 | Parent FULLY_LOCKED chặn cả thêm/rút post/comment; no delta. |
| E18 | 404/403 theo read policy | Không còn visible/interactable, không tạo/rút Upvote hoặc point/notice. |
| E19 | 404/403 theo read policy | Không còn visible/interactable, không tạo/rút Upvote hoặc point/notice. |
| E20 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E21 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E22 | 403 | Private không member hiện tại, kể cả đổi sau load và ADMIN, no writes. |
| E23 | 403/503 theo group owner | Group locked/featureoff current grant từ chối, không upvote/points. |
| E24 | 403/503 theo group owner | Group locked/featureoff current grant từ chối, không upvote/points. |
| E25 | 403 | BANNED actor current, không dùng quyền cũ từ lúc mở trang. |
| E26 | 200 | Giver đã DELETED giữ active Upvote(upvoter=null), giữ điểm/count người nhận, không phục dựng PII. |
| E27 | 200 | Immediate total vượt mốc25/100/300/600/1000, owner xét badge mới unique +1notice/badge, không chờ batch. |
| E28 | 200 | Immediate total vượt mốc25/100/300/600/1000, owner xét badge mới unique +1notice/badge, không chờ batch. |
| E29 | 200 | Immediate total vượt mốc25/100/300/600/1000, owner xét badge mới unique +1notice/badge, không chờ batch. |
| E30 | 200 | Immediate total vượt mốc25/100/300/600/1000, owner xét badge mới unique +1notice/badge, không chờ batch. |
| E31 | 200 | Immediate total vượt mốc25/100/300/600/1000, owner xét badge mới unique +1notice/badge, không chờ batch. |
| E32 | 503 | Hệ thống đang bận, vui lòng thử lại sau; chỉ ADMIN miễn Gamification flag. |
| E33 | 200 | Recipient HEAVY/BANNED vẫn nhận điểm hợp lệ dù excluded leaderboard; chỉ nhãn ở tên được phép hiện. |
| E34 | 200 | Recipient HEAVY/BANNED vẫn nhận điểm hợp lệ dù excluded leaderboard; chỉ nhãn ở tên được phép hiện. |
| E35 | 401 | Guest không tự cấp phiên, no Upvote/point/notice. |
| E36 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E37 | 200 | Actual withdraw: count-1, điểm trừ đúng đã cộng khieligible; giữ thông báo đã tạo, không mất badge. |
| E38 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E39 | 200 | Actual withdraw: count-1, điểm trừ đúng đã cộng khieligible; giữ thông báo đã tạo, không mất badge. |
| E40 | 503 | Hệ thống đang bận, vui lòng thử lại sau; chỉ ADMIN miễn Gamification flag. |
| E41 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E42 | 200 | Actual withdraw: count-1, điểm trừ đúng đã cộng khieligible; giữ thông báo đã tạo, không mất badge. |
| E43 | 200 | Actual add:+1count,+2post/+1comment nếuđang tínhđiểm; HEAVY/COMMENT_LOCKED không tự chặn; ownernotification1delta. |
| E44 | 200 | Actual withdraw: count-1, điểm trừ đúng đã cộng khieligible; giữ thông báo đã tạo, không mất badge. |
| E45 | 403 | Self upvote bị chặn, kể cả ADMIN qua cờ; no writes. |
| E46 | 409 | Parent FULLY_LOCKED chặn cả thêm/rút post/comment; no delta. |
| E47 | 403 | Private không member hiện tại, kể cả đổi sau load và ADMIN, no writes. |

### SC-M12-001 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E1.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E2.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E3.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E4.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E5.6 | SUCCESS | Hệ thống kiểm quyền, ghi một lượt Có hiệu lực tại10:02, count3→4 và tổng An 10→12 ngay; không dùng timestamp10:00 cho lượt mới. Gửi sự kiện M07; upvote lại cùng người/cùng cửa sổ10:00–trước 10:05 không đếm thêm một người hoặc mở lại cửa sổ. Trả kết quả bật. Dữ liệu kết quả theo bước: P1 state Có hiệu lực; effective At10:02; count4; An 12; cùng cửa sổ M07 không thêm người |
| E6.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E7.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E8.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E9.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E10.2 | REJECTED | Hệ thống từ chối tự upvote, không đổi count/điểm hoặc phát sự kiện upvote. Nút trên nội dung của chính người xem phải ẩn hoặc tắt nhưng yêu cầu vẫn bị kiểm. Dữ liệu kết quả theo bước: Count/điểm giữ; không có self-vote |
| E11.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; P1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E12.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; P1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E13.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì P1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Đã xóa; không lượt upvote mới hoặc điểm do lần bấm |
| E14.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì P1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Bị ẩn; không lượt upvote mới hoặc điểm do lần bấm |
| E15.2 | REJECTED | Hệ thống từ chối tự upvote, không đổi count/điểm hoặc phát sự kiện upvote. Nút trên nội dung của chính người xem phải ẩn hoặc tắt nhưng yêu cầu vẫn bị kiểm. Dữ liệu kết quả theo bước: Count/điểm giữ; không có self-vote |
| E16.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; C1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E17.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; C1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E18.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì C1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Đã xóa; không lượt upvote mới hoặc điểm do lần bấm |
| E19.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì C1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Bị ẩn; không lượt upvote mới hoặc điểm do lần bấm |
| E20.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Quyền nhóm đã kiểm: Public, Cường người ngoài nhóm. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E21.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Quyền nhóm đã kiểm: Private, Cường thành viên nhóm. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E22.1 | REJECTED | Hệ thống kiểm quyền nhóm hiện tại và từ chối; bản P1 đã tải công khai không cấp quyền tương tác mới. Dữ liệu kết quả theo bước: P1 nhóm Private; U-C ngoài nhóm; count3/An 10 giữ |
| E23.1 | REJECTED | Hệ thống từ chối tương tác vote của nhóm Bị khóa, kể cả người có vai trò quản trị nhóm; không tạo lượt/điểm mới. Dữ liệu kết quả theo bước: Nhóm Bị khóa; P1 vẫn có thể đọc theo quyền, không upvote mới |
| E24.1 | REJECTED | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau” theo cờ Group dù Gamification vẫn Bật. Không ghi upvote/điểm. Dữ liệu kết quả theo bước: Gamification=true; Group=false; Cường USER; count3/An 10 giữ |
| E25.1 | REJECTED | Hệ thống áp M01, từ chối thao tác thường của tài khoản BANNED; HEAVY có quyền vote không có nghĩa BANNED được vote. Dữ liệu kết quả theo bước: Người thao tác BANNED; yêu cầu không hợp lệ; count/điểm giữ |
| E26.1 | SUCCESS | Hệ thống kiểm quyền Cường/nội dung bình thường; giữ3 Post Star cũ gồm một lượt không còn ghi người cho do DELETED, thêm lượt Cường tại T: P1 count3→4, An 10→12. Không xóa lượt/điểm của người đã xóa, không khôi phục danh tính người cho; gửi sự kiện mới của Cường cho M07 và trả trạng thái. Dữ liệu kết quả theo bước: P1 count4; An 12; lượt cũ DELETED vẫn tính nhưng không ghi người cho; new Cường/T |
| E27.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 23→25. AUT003 trao huy hiệu Người mới nổi chưa có vì đạt ngưỡng 25, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=25; Người mới nổi ngày đầu11/11/2026; recipient An |
| E28.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 99→101. AUT003 trao huy hiệu Cây bút triển vọng chưa có vì đạt ngưỡng 100, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=101; Cây bút triển vọng ngày đầu11/11/2026; recipient An |
| E29.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 299→301. AUT003 trao huy hiệu Cây bút tích cực chưa có vì đạt ngưỡng 300, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=301; Cây bút tích cực ngày đầu11/11/2026; recipient An |
| E30.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 599→601. AUT003 trao huy hiệu Chuyên gia cộng đồng chưa có vì đạt ngưỡng 600, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=601; Chuyên gia cộng đồng ngày đầu11/11/2026; recipient An |
| E31.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 999→1001. AUT003 trao huy hiệu Huyền thoại iShare chưa có vì đạt ngưỡng 1000, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=1001; Huyền thoại iShare ngày đầu11/11/2026; recipient An |
| E32.1 | REJECTED | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; nút upvote/lối vào bảng vẫn hiện, số upvote/điểm/thành tích/nhãn vẫn hiện theo quyền. Không ghi nhận lần bấm hoặc mở bảng thành công. Dữliệu và tác vụ nền vẫn chạy; bật lại không bù yêu cầu bịtừ chối. Dữ liệu kết quả theo bước: Gamification=false; không ADMIN; yêu cầu hiện tại bị chặn |
| E33.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. An là tác giả đang HEAVY, vẫn tích điểm; việc bị loại khỏi bảng xếp hạng không chặn nhận điểm từ upvote hợp lệ của Cường. Không công bố mức cảnh cáo của An trên nội dung; loại khỏi bảng không là loại khỏi Trending. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E34.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. An là tác giả đang BANNED, vẫn tích điểm; việc bị loại khỏi bảng xếp hạng không chặn nhận điểm từ upvote hợp lệ của Cường. Nhãn Tài khoản đã bị khóa được cung cấp tại tên An nếu được owner hiển thị, không tự ẩn P1 vì ban. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E35.2 | REJECTED | Hệ thống từ chối vì chưa đăng nhập; không upvote hoặc cộng điểm, không tự tạo phiên M01. Dữ liệu kết quả theo bước: P1 count3/An 10 giữ; chưa có lượt mới |
| E36.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E37.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E38.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E39.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E40.2 | REJECTED | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; Mod không được miễn cờ. Dữ liệu kết quả theo bước: Không lượt/điểm mới |
| E41.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E42.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E43.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E44.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E45.2 | REJECTED | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện tự upvote; không đặc quyền nội dung/self-vote. Dữ liệu kết quả theo bước: Không lượt/điểm mới |
| E46.2 | REJECTED | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện bài cha Khóa toàn bộ; không đặc quyền nội dung/self-vote. Dữ liệu kết quả theo bước: Không lượt/điểm mới |
| E47.2 | REJECTED | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện nhóm Private mình không thành viên; không đặc quyền nội dung/self-vote. Dữ liệu kết quả theo bước: Không lượt/điểm mới |

### AUT-M12-006

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M12-006 | Upvote hợp lệ được thêm/rút hoặc badge/danh hiệu tuần được trao | Cung cấp sự kiện M07: upvote/rút cùng nội dung/tác giả/thời điểm; M07 gộp riêng mỗi bài/bình luận, cửa sổ5 phút từ lượt đầu, không gia hạn. Rút giữ thông báo đã tạo, cùng người upvote lại trong cửa sổ không đếm thêm người. Badge mỗi huy hiệu đúng một sự kiện, chính là mốc điểm; danh hiệu có tuần đạt, chỉ ứng dụng không email. Không thông báo chốt tháng. Cờ Tắt vẫn báo badge/danh hiệu, không phát upvote từ thao tác bị chặn. Mô tả ở core020 và UC002 là một sự kiện, không hai lần phát. Lỗi giao/trùng còn GAP006; delivery không là BF M12. | FR-M12-01.13, FR-M12-03.10, FR-M12-03.12, FR-M12-05.07, FR-M12-05.11, FR-M12-08.09, BR-M12-26, BR-M12-28, FR-M07-02.01, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

Kiểm kê luồng này: **47nhánh E, 48terminal rows**, 1AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Duplicate desiredstate parallel | Oneactive,row/timestamp unchanged onrepeat,noextra points/notices |
| IMP-02 | Withdraw/readdtimeline | Actualdeltas only,newtimestamp,readdsamegiverwindowdistinct1 |
| IMP-03 | Self/Guest/BANNED vsHEAVY | 403/401/403,HEAVYallowed |
| IMP-04 | FULL vsCOMMENT lock | FULLblocksadd/removeboth;COMMENTallowsupvote |
| IMP-05 | Private/groupchanges/admin | Currentmembership,ADMINonlyflagexempt |
| IMP-06 | Points/sourcegiverdeleted | +2/+1andcorrectwithdraw,deletedgivernullkeepscount/points |
| IMP-07 | Badgecrossingconcurrent | Oneearnedbadgeandnoticeeachthreshold,noduplicate milestone |
| IMP-08 | OwnerDBfailure/SSEdisconnect | Rollbackrequiredwrites;committedSSEfailuredoesnotrollback |
| IMP-09 | Windowexact5min | Separatepercontent,notextend,withdrawkeepsnotice |
| IMP-10 | Weeklyhistoryanddeductedcontext | Receiptsrequired,donotclaimcurrentrowssufficient;GAP003kept |

## 11. Quyết định, source gap, dependency và trade-off

Giữ GAP-SC-M12-003 (đãtrừ/nhiềulầngỡ-hoàn),005 (nhãnban/ẩn danh/giverxóa),006 (trùng/lỗilưu/giao). DR-POST-UPVOTE-HISTORY bổ sung lịch sửactualtransition cầncho statisticsbatch, ownership/schema chưachốt. Contractcục bộ theoADRQ17desiredstate vàrequiredwritesatomic, khôngđồngnghĩachốthết nguồnM12. Khôngđưa leaderboard/badgeadmincodevàomodulePost.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M12.md` | 7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430 |
| `docs/specs/scenarios/M12/SC-M12.md` | 2a6d2360bc2b254b45cdb3d1d015f0c7b5eff4eb430569414a499849b1af3099 |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `source/backend/src/main/java/vn/ishare/post/entity/Upvote.java` | d4395ee375fa02a5ee78c9adcfd97427813ba813e40445e83acf0b01205b1944 |
| `source/backend/src/main/java/vn/ishare/post/entity/Comment.java` | 0ad9c5cd96a9ab8d02d3bf62b9f902d1c98484cb11805af2630e4d0984767704 |
| `source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java` | bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137 |
| `source/backend/src/main/java/vn/ishare/notification/entity/Notification.java` | 8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc |

### Kết quả tự review07/12/2026

- Render/--check: 5Mermaid/5SVG khớp source.
- Authored walkthrough --check --require-authored: 3sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 87tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 47E/48terminal và1AUT; 10ca IMP dự kiến. Không có runtime pass được báo.
