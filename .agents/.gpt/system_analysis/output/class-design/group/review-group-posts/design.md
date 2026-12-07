# Hàng chờ, nhận và duyệt bài nhóm — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC019/020/021: queue→open→claim→approve/reject, mỗi command có quyền/kết quả riêng. AUT003 timeout vàAUT004 acceptedAIappeal tiếp tục cổngnhóm. Luồng gửi bài/AIgateSC018 đã có mẫuđại diện, khôngsinh lạibáocáo.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md)
- [FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [design.md](../../post/embedding-job/design.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [routes.tsx](../../../../../../../source/frontend/src/features/group/routes.tsx)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java)
- [Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java)
- [GroupJoinBlock.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java)
- [GroupJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java)
- [GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Suy dẫn từ kịch bản đến control và operation

| SC / boundary / control | in / out / sub | Operation, typed input/result và owner |
|---|---|---|
| Queuecards/trueauthor/holder | out | GroupQueueService.list→PostQueryService |
| Open detail/claim | sub | PostModerationService owner locks; activity renewal chỉexplicitopenholder |
| Approve/reject reason | in/sub | QueueDecisionRequest vớireview/holdversion |
| Timeout/acceptedappeal | system | Postownerexpiry hoặcverifiedM09continuation |

### SC-M11-019 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình mở hàng chờ duyệt N11. | Bình Group Mod N11; không tự nhận P19/P20 | M2 | FR-M11-13.01 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/không Khóa, UC021 pha xem không cần giữ và không cấm nhìn bài mình. Trả P19/P20 đang chờ nhóm duyệt riêng N11, thông tin nội dung/tác giả thật cho Group Mod; không P21 queue Mod hệ thống/P22 nhóm khác/vụ báo cáo. Chỉ xem chưa nhận hoặc kết luận. | queueN11={P19 Chi,P20 Bình}; holder không đổi; P21/P22 không thuộc tập | END:SUCCESS | FR-M11-13.01, FR-M11-13.08, FR-M11-13.09, BR-M11-17, BR-M11-20, BR-M11-33, BR-M11-39, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

### SC-M11-020 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình chọn nhận P19 trong hàng chờ N11. | Bình Group Mod; P19/Chi; holder=trống; T | M2 | FR-M11-13.02 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha nhận: kiểm bài đúng queue, không tự nhận bài mình, chưa người khác giữ; ghi Bình là holder P19 và mốc thao tác cuối=T. Trả đã nhận giữ; người khác không kết luận được. Không biến nhận bài thành chấp nhận. Nếu không thao tác đủ 30 phút sẽ tự nhả; chỉ lượt người giữ mở xem/chấp nhận/từ chối cập nhật mốc theo nguồn. | P19 vẫn Chờ duyệt; holder=U-B; lastActionAt=10:00+07; không thao tác thêm thì 10:30 tự nhả | END:SUCCESS | FR-M11-13.02, FR-M11-13.03, FR-M11-13.04, FR-M11-13.08, FR-M11-13.09, FR-M11-13.13, BR-M11-20, BR-M11-33, BR-M11-39, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

### SC-M11-021 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình chọn Chấp nhận P19 đang giữ. | P19 của Chi; Bình holder; lastAction09:50; T10:00; Chấp nhận | M2 | FR-M11-13.05 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha kết luận: kiểm Bình còn Group Mod, P19 đang chờ đúng nhóm và Bình đúng holder, không tự duyệt. Chuyển P19→Đã đăng/ra khỏi tập chờ nhóm, cập nhật mốc thao tác cuối theo nguồn. Trả đã chấp nhận, cung cấp sự kiện bài được đăng M03/M07 và mốc embedding M13; Public theo phạm vi/ẩn danh của bài, không mặc định ra Newest. | P19 Chờ duyệt→Đã đăng; tác giả Chi; anonymous=true; group N11; không đổi quyết định kiểm duyệt hệ thống | END:SUCCESS | FR-M11-13.03, FR-M11-13.05, FR-M11-13.08, FR-M11-13.09, FR-M11-13.13, FR-M11-12.12, FR-M11-12.13, BR-M11-17, BR-M11-18, BR-M11-20, BR-M11-33, BR-M11-39, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M13-03.01, FR-M14-04.09, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/queue`**. SCR-M11-10 tách queue/list, selected detail và holder bar. Reviewer được nhìn bài mình trong list nhưng Group Mod không nhận hoặc kết luận bài mình. Không nút nhả tay, steal holder, tự approve khi claim hoặc polling làm heartbeat. Mở detail của chính holder là activity theo nguồn; mở list không renew. Server trả deadline/version; FE countdown chỉ UX, hết hạn refresh và cần nhận lại. Reject bắt buộc reason; lỗi400 giữ lý do,409 reload holder/reviewVersion trước thao tác mới. Không hiện link appeal cho group-rejection; AI-rejection đi M09 riêng.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupQueuePage {
        +queueCards PostCardList
        +openButtons ButtonList
        +claimButtons ButtonList
        +approveButton Button
        +rejectReason TextArea
        +rejectButton Button
        +holderStatus StatusLabel
        -selectedPostId number nullable
        -reviewVersion number nullable
        -holdVersion number nullable
        -holderDeadline string nullable
        -reason string
        -initialModel GroupQueuePageView nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view QueueCommandView nullable
        +load() Promise~void~
        +openQueuePost(input) Promise~void~
        +claimQueuePost(input) Promise~void~
        +approveQueuePost(input) Promise~void~
        +rejectQueuePost(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +queuePage(params) Promise~GroupQueuePageView~
        +openQueuePost(input) Promise~QueuePostView~
        +claimQueuePost(input) Promise~QueueCommandView~
        +approveQueuePost(input) Promise~QueueCommandView~
        +rejectQueuePost(input) Promise~QueueCommandView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class QueueCommandView {
        +postId number
        +publishState PublishState
        +holder HolderView nullable
        +reviewVersion number
        +holdVersion number nullable
      }
    }
    GroupQueuePage --> GroupApi
    GroupApi --> SharedApi
    GroupQueuePage --> QueueCommandView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-10--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-10--default--desktop--dark.dc.html): 13 button, 2 input/select/textarea.
- [SCR-M11-10--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-10--default--desktop.dc.html): 13 button, 2 input/select/textarea.
- [SCR-M11-10--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-10--empty--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M11-10--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-10--forbidden--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-10--held--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-10--held--desktop.dc.html): 13 button, 1 input/select/textarea.
- [SCR-M11-10--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-10--locked--desktop.dc.html): 16 button, 1 input/select/textarea.
- [SCR-M11-10--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-10--validation--desktop.dc.html): 13 button, 2 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupQueueService quản lý Group grant rồi gọi PostQueryService/PostModerationService; repository posts chỉ Post owner dùng. GroupQueueWorkflow bao required publication/rejection notices trong transaction. GroupHoldExpiryJob gọi Post owner, không foreign SQL. GroupPostPolicy SPI được Group cài đặt và không kiểm cờ Group: user entry wrapper mới kiểm cờ, để M08/M09/system continuations không bị chặn nhầm khi featureOFF. Post owner giữ holder FK GroupMember và version đề xuất, không giả queue record mới đã có trong source.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupQueueController {
        +list(actor,gid,cursor) ApiResponse~GroupQueuePageView~
        +open(actor,gid,pid,input) ApiResponse~QueuePostView~
        +claim(actor,gid,pid,input) ApiResponse~QueueCommandView~
        +decide(actor,gid,pid,input) ApiResponse~QueueCommandView~
      }
    }
    namespace Service {
      class GroupQueueService {
        <<interface>>
        +list(actor,gid,cursor) GroupQueuePageView
        +execute(actor,gid,pid,command) QueueOutcome
        +authorize(actor,gid,operation) GroupQueueGrant
      }
      class GroupQueueServiceImpl {
        +list(actor,gid,cursor) GroupQueuePageView
        +execute(actor,gid,pid,command) QueueOutcome
        +authorize(actor,gid,operation) GroupQueueGrant
      }
    }
    namespace Workflow {
      class GroupQueueWorkflow {
        +execute(actor,gid,pid,command) QueueCommandView
      }
      class GroupHoldExpiryJob {
        +tick() long
      }
      class AppealPublishWorkflow {
        +applyAcceptedAiAppeal(caseGrant,postKey) PublicationOutcome
      }
    }
    namespace PostOwner {
      class PostQueryService {
        +groupQueuePage(grant,cursor) GroupQueuePageView
        +queuePostHeader(gid,pid) QueuePostHeader
      }
      class PostModerationService {
        +openGroupQueuePost(grant,key) QueuePostView
        +claimGroupPost(grant,key) QueueOutcome
        +decideGroupPost(grant,key,input) QueueOutcome
        +expireGroupHolds(now,limit) long
        +publishAfterAppeal(pid,rejectedAt) PublicationOutcome
      }
      class PostRepository {
        +findByIdForUpdate(pid) Optional~Post~
        +dueGroupHoldIds(cutoff,limit) IdList
        +flush() void
      }
      class Post {
        +publishState PublishState
        +modState ModState
        +isAwaitingGroupReview boolean
        +isInReviewQueue boolean
        +groupHolder GroupMember nullable
        +lastHolderActionAt Instant nullable
        +rejectionReason String nullable
        +rejectedAt Instant nullable
        +violationCategory ViolationCategory nullable
        +publishedAt Instant nullable
        +needsEmbedding boolean
        +groupReviewVersion long proposed
        +groupHoldVersion long proposed
        +claimGroupReview(member,now) void
        +touchGroupHold(now) void
        +publishFromGroup(now) void
        +rejectFromGroup(reason,now) void
        +releaseGroupHold() void
      }
    }
    namespace OwnerPorts {
      class UserActionService {
        +lockQueueActors(actor,header) UserReferenceMap
      }
      class GroupPermissions {
        +requireQueueAccess(actor,group,role,operation) GroupQueueGrant
      }
      class NotificationService {
        +recordPostRejected(context) NoticeReceiptList
        +pushAfterCommit(receipts) void
      }
      class ContentPublicationService {
        +onPublished(outcome) PublicationEffects
      }
      class GroupPostPolicy {
        <<interface>>
        +evaluateCleanAfterAppeal(context) GroupPublishDecision
      }
      class QueueMapper {
        +view(outcome) QueueCommandView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(gid) Optional~Group~
      }
      class GroupMemberRepository {
        +findCurrentForUpdate(gid,uid) Optional~GroupMember~
        +resolveHolderUser(memberId) long
      }
    }
    namespace Entities {
      class GroupMember {
        +id Long
        +role GroupRole
        +joinedAt Instant
        +modAppointedAt Instant nullable
        +user User
        +group Group
        +GroupMember(role,joinedAt,modAppointedAt,user,group)
        +leftAt Instant nullable proposed
      }
    }
    GroupQueueController --> GroupQueueService
    GroupQueueServiceImpl ..|> GroupQueueService
    GroupQueueServiceImpl --> GroupRepository
    GroupQueueServiceImpl --> GroupMemberRepository
    GroupQueueController --> GroupQueueWorkflow
    GroupQueueWorkflow --> UserActionService
    GroupQueueWorkflow --> GroupQueueService
    GroupQueueServiceImpl --> GroupPermissions
    GroupQueueServiceImpl --> PostQueryService
    GroupQueueServiceImpl --> PostModerationService
    PostModerationService --> PostRepository
    PostRepository --> Post
    Post --> GroupMember
    GroupQueueWorkflow --> NotificationService
    GroupQueueWorkflow --> ContentPublicationService
    GroupQueueWorkflow --> QueueMapper
    GroupHoldExpiryJob --> PostModerationService
    AppealPublishWorkflow --> PostModerationService
    PostModerationService --> GroupPostPolicy
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type QueueVersionRequest={reviewVersion:number}
type QueueDecisionRequest=QueueVersionRequest&{holdVersion:number}
type QueueRejectRequest=QueueDecisionRequest&{reason:string}
type HolderView={memberId:number;displayName:string;lastActionAt:string;expiresAt:string}
type QueueCommandView={postId:number;publishState:'PENDING'|'PUBLISHED'|'REJECTED';holder:HolderView|null;reviewVersion:number;holdVersion:number|null}
```
GET `/api/v1/groups/{gid}/queue?cursor=...`200page; POST`/{pid}/open`200QueuePostView (explicitactivity); POST`/{pid}/claim`200hold; POST`/{pid}/approve`or`/reject`200state.400reason/shape;401;403wrongGroupRole/self;404missing/crossgroup/deleted/HIDDEN;409LOCKED/notgroupqueue/otherholder/expired/versionchanged;503GroupOFFnonADMIN. No manual-release/stealroute. OPEN làPOST đểkhôngbrowserprefetch/cacheGETgia hạnlease; khôngrenewquaqueuepolling.

Postquery `group_id=:gid AND publish_state='PENDING' AND is_awaiting_group_review=true`; không `is_in_review_queue` Mod hệthống/reportcase. Ownpostcóthểlist, khôngGroupModselfclaim/decide. SourcegroupHolder FKGroupMember, notUser; Groupowner resolvescurrent/archivedholder identity, cấpboundgrant, Postownerkhôngforeignrepojoin.Group policycurrentrole/sourceidentity phảireread.

**DR-GROUP-QUEUE-VERSION:** Post source có groupHolder/lastHolderActionAt/queueflags, chưa cógroupReviewVersion/groupHoldVersion. Đềxuất2bigint: reviewVersion tăng khi enqueue/resubmit/reviewedpayloadđổi, holdVersion tăng khiactualclaim/release/terminal. Clientdecisioncảhaiversions; oldtabkhôngapprovephiêngửimớiofthe samepost/sameholder. Exactexpiry now>=lastAction+30min, duplicateCLAIMsameholder khôngtouch, explicitOPENholderunexpired mớitouch. Reclaimedleasefencesolddecision.

Approve: PUBLISHED, isAwaitingGroupReviewfalse, publishedAt ifnull, needsEmbeddingtrue; terminalholder/timeclear, khôngđổi systemmod decision. Reject: REJECTED,rejectionReasonnonblank,rejectedAtnow,violationCategorynull (chỉAIrejectcócategory); groupdecisionkhôngappeal, authorsửa/resubmitquacổnglại. LastHolderActionAtđượccậpnhậtkhiactivity nhưng terminalreleaseclearvìnóchỉcókhiđanggiữtheoDBdescription; khôngbịaapprovedAtcolumn.

Publicationrequiredwrites: ownerauthorPOST_PUBLISHED/REJECTED, mentionnewtargets/firstpublicfollowerpolicycurrentprivacy/anonymous, markerembedding.ResponsibilitychínhNoticechỉmộtintegrationservice; khôngWvàContentPublicationcùngINSERTPOST_PUBLISHEDhai lần.Followernoticekhôngchobàiẩn danh/outsiderPrivate, khôngmặcđịnhraNewest. AIprovider/logkhônggọilạichoGroupmanualdecision. AUTOappealviolationCategory+rejectedAtcycleguard, khôngoverwriteđãsửagửilại.

### Hợp đồng nền và ranh giới thực thi

`ApiResponse<T>={code:number,message:string,data:T}` theo source hiện tại; validation `data.errors:[{field,message}]`. Endpoint có JSON không dùng204. Không thêm businessCode chuỗi hoặc RFC9457 từ mẫu cũ. Actor/sid/role lấy từ principal và User owner kiểm current state; ADMIN chỉ qua cờ Group, không qua quyền nhóm, Private hoặc LOCKED. `FeatureSwitchService.isOn(GROUP_ENABLED)` là method thực; wrapper policy thực hiện exemption theo current role, không tự giả overload requireOn(name,actor) đã có.

Group sở hữu `groups/group_members/group_join_requests/group_join_blocks`. `posts/comments` thuộc post; notices thuộc notification; User thuộc user. Workflow gọi service owner, không đọc/ghi foreign repository hoặc đi xuyên JPA association để thay owner service. Post→Group không được tạo cycle service: Group gọi Post, Post khai báo SPI `GroupPostPolicy`, Group cài đặt SPI; các tên policy trong bộ Post cũ phải adapter về SPI này khi code.

Transaction ghi khóa User IDs tăng→Group IDs tăng→GroupMember/Request/Block→Post/Comment khi cần, nhất quán với workflow Account. Mọi caller dùng cùng protocol; tránh User lock được lấy sau Group/Post bằng cách đọc scalar IDs trước transaction và recheck tập dưới lock. Nếu tập đổi thì abort/reload ở một transaction mới; không retry vô hạn hoặc coi snapshot là authority. Điểm cần review về chọn ứng viên kế nhiệm không tự được giải bằng lock.

Required DB writes liên module chung một transaction qua bean proxy/TransactionTemplate; không REQUIRES_NEW nối tiếp, không @Async/broker/outbox cho ghi bắt buộc. Notification owner chọn recipient/payload theo quyền; SSE chỉ sau commit. SMTP/AI/storage ngoài write lock. Mỗi domain method/index/constraint ghi proposed cần triển khai, source hiện mới có entity/skeleton, không phải runtime đã chạy. ORM hydrate implicit, chỉ vẽ constructor khi tạo mới entity/DTO; helper association có thể initialize collection, phải đo SQL/N+1 thật.

Group.creator là người tạo bất biến để tính hạn5/24h, **không phải Owner hiện tại**. Owner lấy từ GroupMember(role=OWNER). `isInstantJoin` derive PUBLIC và joinQuestion trống, không thêm cột đã loại ở CODE/SYS. Không GroupChat/followGroup/Invitation entity/quota tổng số nhóm. Soft-delete/hidden giữ graph và điểm; không cascade/xóa file hoặc trừ points chỉ vì nhóm biến mất.

### Phụ thuộc schema và tích hợp chung cần review

`DR-GROUP-MEMBERSHIP-LIFECYCLE` đề xuất thêm `GroupMember.leftAt:Instant?`; **source chưa có trường này**. Đây là baseline thiết kế tích hợp của bộ Group, chưa phải migration đã được duyệt. Current membership luôn có `left_at IS NULL`: áp cho Owner/Group Mod/Member, count/list, quyền Private, join/auto-accept, notification recipients, hierarchy, GroupPostPolicy và kế nhiệm. Rời/kick chỉ đặt leftAt, giữ row lịch sử vì `Post.groupHolder` còn FK. Tham gia lại tạo row mới, joinedAt mới và không phục hồi thâm niên Mod cũ. Unique membership phải là partial unique `(group_id,user_id) WHERE left_at IS NULL`; partial unique Owner cũng chỉ áp row hiện hành. Không giữ unique vô điều kiện rồi đồng thời cho phép tạo row khi tham gia lại. Constructor source năm tham số của GroupMember vẫn được trích nguyên, domain factory mới khởi tạo leftAt=null. Nhãn query findByGroupAndUser/findRole trong sơ đồ là **query hiện hành** theo predicate trên, không đọc row lịch sử như membership đang hoạt động. Cần sửa đồng bộ tất cả consumer trước khi code; các flow chỉ đọc không tự thực hiện migration.

ARCH phân biệt gate tại user entry với SPI nội bộ: `GroupPostPolicyImpl`, `applyModeration`, `OwnerSuccessionService` **không kiểm feature Group**; system/M08 continuations vẫn chạy khi OFF. Controller/workflow user-entry mới áp exemption ADMIN và kiểm role nhóm/lifecycle. Không bỏ LOCKED/Private chỉ vì ADMIN hoặc vì đã có case. Không có broker/outbox chỉ để thay required transaction.

## 6. Thứ tự thực thi, invariant và transaction

1. User entry kiểm current GroupRole/cờ/state. List chỉ đọc đúng Group queue và có thể gồm own post, không renew/claim. Detail explicit OPEN chỉ renew nếu viewer là holder hiện hành và chưa hết30 phút.
2. CLAIM khóa User→Group→Post, current membership và same queue/reviewVersion. Other holder chưa hết hạn409; đến hạn coi expired ngay dù job chưa chạy, clear/refence rồi nhận. Không tự approve hoặc renew khi cùng holder gửi lại CLAIM.
3. DECIDE cần đúng holder, current GroupRole, review/holdVersion và deadline; Group Mod không tự duyệt. Reject thiếu reason400/no-write; approve/reject terminal chuyển đúng state, clear group queue/holder metadata, không sửa systemmoderation ngoài scope.
4. Publication marker/required notices cùng transaction với Post transition; actor notice/ContentPublication không ghi trùng. Không chờ AI/vector, không promise embedding đã xong. SSE sau commit.
5. AUT003 qua Postowner, query due candidates bounded và khóa/recheck từng Post. Chỉ clear lease sau30 phút, không kết luận/xóa bài; không nhả sớm chỉ vì role mất khi nguồn cònGAP006.
6. AUT004 chỉ verified M09 AI-reject acceptance, đúng rejection cycle và chưa resubmit. Không quét lại, coi sạch và gọi cổng nhóm; chờ nhóm hoặc PUBLISHED theo rule Owner/preApproval. Giao nhau Group/Owner/role/cờ/state chưa rõ giữ GAP006/008.
7. Version/lease fields chống stale-tab/same-holderreclaim, nhưng thêm migration và cần mọi enqueue/edit path tăng đúng version. Chỉ holderId+timestamp không đủ chống phiên gửi mới; genericupdatedAt còn đổi vì việc khác nên không dùng thay reviewVersion. Group lock dễ đúng quyền nhưng cần đo contention nhiều reviewer.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupQueuePage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/queue
    P->>P: capture route and auth epoch
    P->>A: queuePage(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/queue
    S-->>H:200 GroupQueuePageView or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupQueuePageView
    alt Mở xem bài chờ
    U->>P: Mở xem bài chờ
    P->>P: validate and capture QueueVersionRequest
    P->>A: openQueuePost(input)
    A->>H: apiFetch openQueuePost
    H->>S: POST /api/v1/groups/id/queue/postId/open
    S-->>H: QueuePostView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: QueuePostView
    else Nhận giữ bài
    U->>P: Nhận giữ bài
    P->>P: validate and capture QueueVersionRequest
    P->>A: claimQueuePost(input)
    A->>H: apiFetch claimQueuePost
    H->>S: POST /api/v1/groups/id/queue/postId/claim
    S-->>H: QueueCommandView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: QueueCommandView
    else Chấp nhận bài
    U->>P: Chấp nhận bài
    P->>P: validate and capture QueueDecisionRequest
    P->>A: approveQueuePost(input)
    A->>H: apiFetch approveQueuePost
    H->>S: POST /api/v1/groups/id/queue/postId/approve
    S-->>H: QueueCommandView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: QueueCommandView
    else Từ chối bài kèm lý do
    U->>P: Từ chối bài kèm lý do
    P->>P: validate and capture QueueRejectRequest
    P->>A: rejectQueuePost(input)
    A->>H: apiFetch rejectQueuePost
    H->>S: POST /api/v1/groups/id/queue/postId/reject
    S-->>H: QueueCommandView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: QueueCommandView
    end
    P->>P: render current model and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Route/component thuộc bàn giao UI; khởi tạo state theo mục3, không lấy role nhóm từ role hệ thống trên client.

2. Xóa dữ liệu quyền cao của viewer/target trước; abort request cũ và chỉ apply response đúng generation/epoch.

3. Đọc model bằng endpoint riêng của luồng; tham số từ route/cursor/context, không tự đọc PostDetail như prerequisite giả.

4. URLSearchParams/cursor và credential policy của contract, không querystring chứa JWT.

5. Một Server tại HTTP boundary; authorization/query/mapper thuộc sequence server.

6. Dữ liệu được server lọc theo current quyền/cờ/state, lỗi không chứa body hoặc danh tính bị cấm.

7. code khớp HTTP số, data.errors giữ field/message, không branch bằng chuỗi message.

8. Chỉ apply đúng epoch; khi403/404 clear dữ liệu,503 giữ lối vào và hiển thị bận theo contract.

9. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

10. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

11. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

12. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

13. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

14. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

15. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

16. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

17. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

18. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

19. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

20. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

21. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

22. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

23. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

24. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

25. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

26. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

27. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

28. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

29. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

30. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

31. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

32. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

33. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

34. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

35. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

36. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

37. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

38. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

39. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

40. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

41. Nội dung/tên/câu hỏi render như text an toàn; lỗi403/404 xóa model bị cấm, cleanup pending không ghi đè request mới.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: read, constructor, mutation và commit

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupQueueController
    participant W as GroupQueueWorkflow
    participant U as UserActionService
    participant S as GroupQueueServiceImpl
    participant G as GroupRepository
    participant M as GroupMemberRepository
    participant P as GroupPermissions
    participant Q as PostQueryService
    participant A as PostModerationService
    participant R as PostRepository
    participant E as Post
    participant PUB as ContentPublicationService
    participant N as NotificationService
    participant MAP as QueueMapper
    C->>S: list(actor,gid,cursor)
    S->>S: authorize(actor,gid,READ_QUEUE)
    S->>Q: groupQueuePage(grant,cursor)
    Q-->>S: GroupQueuePageView
    S-->>C:200 queue list
    C->>W: execute(actor,gid,pid,command)
    W->>Q: queuePostHeader(gid,pid)
    Q-->>W: QueuePostHeader
    W->>U: lockQueueActors(actor,header)
    W->>S: execute(actor,gid,pid,command)
    S->>G: findByIdForUpdate(gid)
    S->>M: findCurrentForUpdate(gid,actorId)
    S->>P: requireQueueAccess(actor,group,role,operation)
    P-->>S: GroupQueueGrant
    alt OPEN explicit detail
    S->>A: openGroupQueuePost(grant,key)
    A->>R: findByIdForUpdate(pid)
    opt Viewer is current holder and now before deadline
    A->>E: touchGroupHold(now)
    end
    else CLAIM
    S->>A: claimGroupPost(grant,key)
    A->>R: findByIdForUpdate(pid)
    opt Existing hold expired
    A->>E: releaseGroupHold()
    end
    A->>E: claimGroupReview(currentMemberRef,now)
    else APPROVE or REJECT
    S->>A: decideGroupPost(grant,key,input)
    A->>R: findByIdForUpdate(pid)
    alt Approve
    A->>E: publishFromGroup(now)
    else Reject with nonblank reason
    A->>E: rejectFromGroup(reason,now)
    end
    end
    A->>R: flush()
    A-->>S: QueueOutcome or detail view
    S-->>W: QueueOutcome
    alt Actual publication
    W->>PUB: onPublished(outcome)
    else Actual rejection
    W->>N: recordPostRejected(context)
    end
    W->>MAP: view(outcome)
    MAP-->>W: QueueCommandView
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. SC019 read queue riêng, không tự claim và không renew lease qua GETlist.

2. Current Owner/GroupMod, cờ/lifecycle/LOCKED; systemMod/Admin nonmember không đủ.

3. Own Post query gid đúng, PENDING+isAwaitingGroupReview=true, không systemqueue/report/nhómkhác.

4. List có thể chứa bài của chính GroupMod; dữ liệu tác giả thật theo grant, không cấp quyền selfclaim.

5. Readtx kết thúc, holder/lastActionAt không đổi vì chỉ liệt kê.

6. OPEN/CLAIM/APPROVE/REJECT là request mới do actor, typed review/hold version.

7. Scalar author/group/review keys để chuẩn bị Userlock; Post service không serialize body trước quyền.

8. Header chỉ plan, recheck dưới locks; không cho client đổi authorId.

9. Sorted User IDs trướcGroup/Post; current actor, owner refs cho notice, không role User thay GroupRole.

10. Proxy sharedtx; Group grant và Post effects cùng operation.

11. Currentdeleted/HIDDEN/LOCKED/flags, userADMIN chỉ qua featureOFF.

12. Current membership, leftAt predicate theoDR; archived holder row không tự cấp quyền.

13. Owner/GroupMod đúnggroup; selfrestriction choCLAIM/DECIDE, READ vẫncho nhìn bài mình.

14. Bound actor/currentmember/group/operation, không grant từ requestbody.

15. Post owner lock/reread queue/version; chỉ holder còn lease mở detail mới touch activity.

16. Guard samegid/PENDING/groupqueue; metadata-onlyshorttx, no provider.

17. lastHolderActionAt=now; người khác mở không renew, expired holder không hồi sinh bằng OPEN.

18. Post lock/current reviewVersion, current role/selfcheck trước apply.

19. Đọc holder/time dưới lock. Deadline=lastActionAt+30min; exactdeadline coi expired dùjoblag.

20. Clear holder/time, tăng proposedholdVersion để fence old requests; không dequeue/publish.

21. Chỉ trống hoặc expired. Otherunexpiredholder409, duplicate sameholder không renew time vì CLAIM không phải activityrenew nguồn.

22. Current holder/user/lease/reviewVersion/holdVersion phải khớp. Wrongholder/expired/selfGroupMod409/403 trước statewrite.

23. Serialize với resubmit/edit/expire/otherdecision, không duyệt lần gửi mới bằng tab cũ.

24. PUBLISHED,isAwaitingGroupReview=false; publishedAt nếuchưacó,needsEmbedding=true; giữ quyết định systemmod, không gọi AI lại.

25. REJECTED,rejectionReason, rejectedAt=now, violationCategory=null vìkhôngAIreject; cleargroupqueue/holder metadata.

26. Post mutation/version/holder sameworkflowtx; source fields lastHolderActionAt chỉ khi đang giữ, terminalreleaseclear null.

27. Nêuactualpublication/rejection/open/claim, không notification vìOPEN/CLAIM.

28. Groupowner không chạm Post entity/repository trực tiếp.

29. ContentPublicationService ghi duy nhất POST_PUBLISHED cho tác giả cùng mention/follower notices theo lần công khai đầu, privacy và anonymous hiện tại. Trả receipt cho SSE; workflow không ghi lại POST_PUBLISHED. Không đợi vector hoặc gửi nội dung Private cho người ngoài.

30. POST_REJECTED+reason, groupdecision không appeal, no ai log/provider mới.

31. DTOstate/holder/deadline/version từ current Post, không directJPAentity.

32. OPENdetaildata làtyped QueuePostView theo command route, không giả publish vìclaim.

33. Sau required effects commit; failed noticepersist rollbackdecision/marker, failed transport không rollback.

34. FE refresh list/selecteddetail theo currentversion; không auto-retry decision.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant J as GroupHoldExpiryJob
    participant A as PostModerationService
    participant R as PostRepository
    participant E as Post
    J->>A: expireGroupHolds(now,limit)
    A->>R: dueGroupHoldIds(nowMinus30min,limit)
    R-->>A: due IDs
    loop Each due candidate short transaction
    A->>R: findByIdForUpdate(pid)
    opt Still due group hold
    A->>E: releaseGroupHold()
    A->>R: flush()
    end
    end
    A-->>J: released count
```

[![Sequence — hold-expiry-sequence](diagrams/hold-expiry-sequence.svg)](diagrams/hold-expiry-sequence.svg)

<!-- sequence-steps:authored:start -->

1. AUT003 system tick mỗi phút technical theo job pattern, không Group feature/controller gate.

2. OwnPost query PENDING/groupqueue/holdernonnull/time<=cutoff; scalar bounded keys.

3. Snapshot chưa quyết định expiry, reread row dưới lock để tránh xóa lease vừa được holder mở.

4. Lấy Clock sau chờlock, so currentlastHolderActionAt/deadline, nếu đã touch/terminal skip.

5. Clear groupHolder,lastHolderActionAt; tăngholdVersion; vẫn PENDING/isAwaitingGroupReview=true.

6. Không approve/reject/delete/notice, không manualrelease hoặc tự nhả sớm vì mất role.

7. Quyền nhận lại thuộc commandCLAIM hiện tại, joblag không kéo dài authority.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as AppealPublishWorkflow
    participant A as PostModerationService
    participant R as PostRepository
    participant G as GroupPostPolicy
    participant E as Post
    participant PUB as ContentPublicationService
    W->>A: publishAfterAppeal(postId,rejectedAt)
    A->>R: findByIdForUpdate(postId)
    A->>G: evaluateCleanAfterAppeal(context)
    G-->>A: PUBLISH or WAIT_GROUP or unresolved conflict
    A->>E: publishFromGroup(now) or retain PENDING group queue
    A-->>W: PublicationOutcome
    opt Actual publication
    W->>PUB: onPublished(outcome)
    end
```

[![Sequence — accepted-appeal-sequence](diagrams/accepted-appeal-sequence.svg)](diagrams/accepted-appeal-sequence.svg)

<!-- sequence-steps:authored:start -->

1. AUT004 chỉverifiedM09 chấp nhận AIreject, khônggroupreject/remove. Caller giữcase/currentpermission củaM09.

2. Phải REJECTED, violationCategorynonnull, rejectedAt đúnglần khiếunại. Nếuđãsửa/gửilại giữstate hiện tại, không overwrite.

3. Coi score<0.5, không provider; Ownerbypassgroupqueue, otherauthor theo preApproval. GroupPolicy không đọc featureflag; transition/stateintersection cònGAP006/008.

4. Không mởtoànPrivatechoM09 reviewer chỉvìcócase, khôngtựxảqueueOwnerđổirole.

5. Nếupublish markneedsEmbedding, nếuwait setisAwaitingGroupReview vàinitializereviewVersion/holdernull; khôngAIrescan.

6. M09calleráp requiredsanction/points/notification theoownflow, khôngGroupkếtluậnthayappeal.

7. Cùngrequiredtransaction, khôngđợivector; currentprivacy/anonymous/newfollowerguards.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-019 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Queue nhóm hiện không có bài nào chờ | E1.1 | FR-M11-13.01, BR-M11-20, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E2.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E3 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E3.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E4 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E4.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E5 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M11-13.01, FR-M11-17.03, FR-M10-12.08, FR-M11-13.08, FR-M11-13.09, BR-M11-17, BR-M11-20, BR-M11-33, BR-M11-39, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-008 — Minh MODERATOR không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-007 — Hòa ADMIN không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-13.01, FR-M11-13.08, FR-M11-13.09, BR-M11-17, BR-M11-20, BR-M11-33, BR-M11-39, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 [] | Emptyqueue hợp lệ, không tựclaim/publish. |
| E2 | 503 | OFFnonADMINchặnqueue. |
| E3 | 404 | Deleted/HIDDENkhôngqueue. |
| E4 | 409 | LOCKEDchặnqueuefunction. |
| E5 | 200 | ADMINđúngGroupModquaOFF/Owner đọcqueue, khôngclaimngầm. |
| E6 | 403 | KhôngđủGroupRolekểcảsystemstaff, nodata. |
| E7 | 403 | KhôngđủGroupRolekểcảsystemstaff, nodata. |
| E8 | 403 | KhôngđủGroupRolekểcảsystemstaff, nodata. |
| E9 | 403 | KhôngđủGroupRolekểcảsystemstaff, nodata. |
| E10 | 200 | ADMINđúngGroupModquaOFF/Owner đọcqueue, khôngclaimngầm. |

### SC-M11-019 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/không Khóa, UC021 pha xem không cần giữ và không cấm nhìn bài mình. Trả P19/P20 đang chờ nhóm duyệt riêng N11, thông tin nội dung/tác giả thật cho Group Mod; không P21 queue Mod hệ thống/P22 nhóm khác/vụ báo cáo. Chỉ xem chưa nhận hoặc kết luận. Dữ liệu kết quả theo bước: queueN11={P19 Chi,P20 Bình}; holder không đổi; P21/P22 không thuộc tập |
| E1.1 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod và UC021 pha xem, trả hàng chờ rỗng đúng nhóm; không lấy bài từ queue khác để bù. Dữ liệu kết quả theo bước: N11 groupQueue=[]; không có holder/trạng thái mới |
| E2.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E3.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E4.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E5.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/không Khóa, UC021 pha xem không cần giữ và không cấm nhìn bài mình. Trả P19/P20 đang chờ nhóm duyệt riêng N11, thông tin nội dung/tác giả thật cho Group Mod; không P21 queue Mod hệ thống/P22 nhóm khác/vụ báo cáo. Chỉ xem chưa nhận hoặc kết luận. Dữ liệu kết quả theo bước: queueN11={P19 Chi,P20 Hòa}; holder không đổi; P21/P22 không thuộc tập |
| E6.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E7.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E8.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E9.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E10.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner và UC021 pha xem, trả P19/P20 đúng queue nhóm với tác giả thật. P21 của An nằm queue Mod hệ thống nên không có ở đây. Chưa nhận/kết luận bài. Dữ liệu kết quả theo bước: queueN11={P19 Chi Member,P20 Bình Group Mod}; P21 không thuộc queue nhóm |

### SC-M11-020 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | P19 đang được Dũng giữ, chưa đủ 30 phút không thao tác | E1.1 | FR-M11-13.02, FR-M11-13.03, FR-M11-13.04, BR-M11-20 |
| E2 | system | M1 | Bình muốn nhận chính P20 của mình | E2.1 | FR-M11-13.13, BR-M11-39 |
| E3 | system | M2 | P19 không còn ở hàng chờ nhóm N11 | E3.1 | FR-M11-13.01, FR-M11-13.02, BR-M11-20, BR-M11-33 |
| E4 | system | M2 | Holder cũ đã tự nhả đủ 30 phút trước yêu cầu nhận của Bình | E4.1 | FR-M11-13.02, FR-M11-13.03, FR-M11-13.04, FR-M11-13.13, BR-M11-20, BR-M11-39, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E5 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E5.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E6 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E6.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E7 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E7.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E8 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-13.02, FR-M11-17.03, FR-M10-12.08, FR-M11-13.03, FR-M11-13.04, FR-M11-13.08, FR-M11-13.09, FR-M11-13.13, BR-M11-20, BR-M11-33, BR-M11-39, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E11 | system | M1 | ACT-008 — Minh MODERATOR không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E12 | system | M1 | ACT-007 — Hòa ADMIN không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E13 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M11-13.02, FR-M11-13.03, FR-M11-13.04, FR-M11-13.08, FR-M11-13.09, FR-M11-13.13, BR-M11-20, BR-M11-33, BR-M11-39, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 409 | Otherunexpiredholder khôngsteal. |
| E2 | 403 | GroupModkhôngselfclaim. |
| E3 | 409/404 | Khôngcòngroupqueueđúnggroup, noholdmutation. |
| E4 | 200 claimed | Leasecũhết30min, clear/refence rồiclaimactorhiện tại. |
| E5 | 503 | OFFnonADMIN. |
| E6 | 404 | Deleted/HIDDEN. |
| E7 | 409 | LOCKEDcấmclaim. |
| E8 | 200 claimed | ADMINđúngGroupModquaOFF/Owner,cùngholder/selfguards. |
| E9 | 403 | KhôngGroupreviewrole, khôngclaim. |
| E10 | 403 | KhôngGroupreviewrole, khôngclaim. |
| E11 | 403 | KhôngGroupreviewrole, khôngclaim. |
| E12 | 403 | KhôngGroupreviewrole, khôngclaim. |
| E13 | 200 claimed | ADMINđúngGroupModquaOFF/Owner,cùngholder/selfguards. |

### SC-M11-020 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha nhận: kiểm bài đúng queue, không tự nhận bài mình, chưa người khác giữ; ghi Bình là holder P19 và mốc thao tác cuối=T. Trả đã nhận giữ; người khác không kết luận được. Không biến nhận bài thành chấp nhận. Nếu không thao tác đủ 30 phút sẽ tự nhả; chỉ lượt người giữ mở xem/chấp nhận/từ chối cập nhật mốc theo nguồn. Dữ liệu kết quả theo bước: P19 vẫn Chờ duyệt; holder=U-B; lastActionAt=10:00+07; không thao tác thêm thì 10:30 tự nhả |
| E1.1 | REJECTED | Hệ thống không cho nhận đè P19, giữ holder Dũng và mốc thao tác cuối của người giữ. Dữ liệu kết quả theo bước: P19 holder Dũng; lastAction09:50; T10:00; không chuyển cho Bình |
| E2.2 | REJECTED | Hệ thống từ chối Group Mod tự nhận bài mình; Owner hoặc Group Mod khác có thể nhận theo quyền. Không ẩn P20 khỏi việc xem queue chỉ vì cấm nhận. Dữ liệu kết quả theo bước: P20 vẫn Chờ duyệt, holder trống; Bình không được nhận |
| E3.1 | REJECTED | Hệ thống kiểm bài/queue và không nhận một bài không còn chờ đúng nhóm; không đưa bài quay lại queue. Dữ liệu kết quả theo bước: P19 đã Đã đăng hoặc thuộc queue Mod hệ thống/nhóm khác; không holder mới |
| E4.1 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 kiểm P19 đúng queue, tác giả khác Bình và holder đã trống do AUT003 lúc09:40+30 phút=10:10. Tại T2=10:11, ghi Bình giữ P19, lastAction=T2, trả đã nhận; không chiếm người đang giữ. Dữ liệu kết quả theo bước: Dũng lastAction09:40→nhả10:10; Bình nhận10:11; P19 Chờ duyệt/holder Bình |
| E5.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E6.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E7.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E8.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha nhận: kiểm bài đúng queue, không tự nhận bài mình, chưa người khác giữ; ghi Hòa là holder P19 và mốc thao tác cuối=T. Trả đã nhận giữ; người khác không kết luận được. Không biến nhận bài thành chấp nhận. Nếu không thao tác đủ 30 phút sẽ tự nhả; chỉ lượt người giữ mở xem/chấp nhận/từ chối cập nhật mốc theo nguồn. Dữ liệu kết quả theo bước: P19 vẫn Chờ duyệt; holder=U-H; lastActionAt=10:00+07; không thao tác thêm thì 10:30 tự nhả |
| E9.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E10.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E11.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E12.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E13.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha nhận: kiểm bài đúng queue, không tự nhận bài mình, chưa người khác giữ; ghi An là holder P19 và mốc thao tác cuối=T. Trả đã nhận giữ; người khác không kết luận được. Không biến nhận bài thành chấp nhận. Nếu không thao tác đủ 30 phút sẽ tự nhả; chỉ lượt người giữ mở xem/chấp nhận/từ chối cập nhật mốc theo nguồn. Dữ liệu kết quả theo bước: P19 vẫn Chờ duyệt; holder=U-A; lastActionAt=10:00+07; không thao tác thêm thì 10:30 tự nhả |

### SC-M11-021 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Bình chọn Từ chối bài kèm lý do | E1.1 | FR-M11-13.06, FR-M11-13.03, FR-M11-13.07, FR-M11-13.10, FR-M11-13.11, BR-M11-20, BR-M11-21, BR-M11-38, BR-M11-39, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M1 | Bình chọn Từ chối thiếu lý do rồi bổ sung | E2.1 | FR-M11-13.10, BR-M11-38, FR-M11-13.06, FR-M11-13.03, FR-M11-13.07, FR-M11-13.11, BR-M11-20, BR-M11-21, BR-M11-39, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E3 | system | M2 | Bình khác holder Dũng hoặc bài đã tự nhả trước lúc xử lý | E3.1 | FR-M11-13.03, FR-M11-13.04, BR-M11-20 |
| E4 | system | M2 | Bình đã bị giáng Group Mod trước khi gửi quyết định | E4.1 | FR-M11-13.08, BR-M11-06, BR-M11-20 |
| E5 | system | M1 | Bình Group Mod cố chấp nhận hoặc từ chối P20 của mình | E5.1 | FR-M11-13.13, BR-M11-39 |
| E6 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E6.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E7 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E7.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E8 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E8.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E9 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-13.05, FR-M11-17.03, FR-M10-12.08, FR-M11-13.03, FR-M11-13.08, FR-M11-13.09, FR-M11-13.13, FR-M11-12.12, FR-M11-12.13, BR-M11-17, BR-M11-18, BR-M11-20, BR-M11-33, BR-M11-39, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M13-03.01, FR-M14-04.09, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E11 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E12 | system | M1 | ACT-008 — Minh MODERATOR không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E13 | system | M1 | ACT-007 — Hòa ADMIN không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M11-13.08, FR-M11-13.09, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E14 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M11-13.05, FR-M11-13.03, FR-M11-13.08, FR-M11-13.09, FR-M11-13.13, FR-M11-12.12, FR-M11-12.13, BR-M11-17, BR-M11-18, BR-M11-20, BR-M11-33, BR-M11-39, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M13-03.01, FR-M14-04.09, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 REJECTED | Nonblankreason, grouprejectkhôngappeal, authornotice. |
| E2 | 400 → bổ sung →200 | No mutationkhiemptyreason, gửi lạicheckholder/version/lease. |
| E3 | 409 | Wrongholder/expiredcấmconclude, khôngimplicitclaim. |
| E4 | 403 | Rolelost/selfGroupMod khôngdecide, noqueueescape. |
| E5 | 403 | Rolelost/selfGroupMod khôngdecide, noqueueescape. |
| E6 | 503 | OFFnonADMIN. |
| E7 | 404 | Deleted/HIDDEN. |
| E8 | 409 | LOCKEDcấmdecide. |
| E9 | 200 PUBLISHED | ADMINđúngGroupModquaOFF/Ownercũngphảiholder/version hợp lệ; publicationeffects once. |
| E10 | 403 | KhôngGroupreviewrole, systemstaffnonmemberkhôngoverrideholder. |
| E11 | 403 | KhôngGroupreviewrole, systemstaffnonmemberkhôngoverrideholder. |
| E12 | 403 | KhôngGroupreviewrole, systemstaffnonmemberkhôngoverrideholder. |
| E13 | 403 | KhôngGroupreviewrole, systemstaffnonmemberkhôngoverrideholder. |
| E14 | 200 PUBLISHED | ADMINđúngGroupModquaOFF/Ownercũngphảiholder/version hợp lệ; publicationeffects once. |

### SC-M11-021 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha kết luận: kiểm Bình còn Group Mod, P19 đang chờ đúng nhóm và Bình đúng holder, không tự duyệt. Chuyển P19→Đã đăng/ra khỏi tập chờ nhóm, cập nhật mốc thao tác cuối theo nguồn. Trả đã chấp nhận, cung cấp sự kiện bài được đăng M03/M07 và mốc embedding M13; Public theo phạm vi/ẩn danh của bài, không mặc định ra Newest. Dữ liệu kết quả theo bước: P19 Chờ duyệt→Đã đăng; tác giả Chi; anonymous=true; group N11; không đổi quyết định kiểm duyệt hệ thống |
| E1.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 kiểm đúng Group Mod/holder/không tự duyệt, P19 còn chờ; kiểm lý do có nội dung rồi lưu “Lạc đề”, chuyển P19→Bị từ chối, ra khỏi tập chờ. Cung cấp sự kiện bài bị từ chối M03/M07 và trả kết quả từ chối có lý do. Đây là quyết định cấp nhóm không khiếu nại, tác giả sửa/gửi lại qua SC018 được, cổng chạy lại. Dữ liệu kết quả theo bước: P19 Bị từ chối; reason=Lạc đề; actor/holder Bình; author Chi; nguồn nhóm; không phảiAI |
| E2.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 kiểm đúng Group Mod/holder/không tự duyệt, P19 còn chờ; kiểm lý do có nội dung rồi lưu “Lạc đề”, chuyển P19→Bị từ chối, ra khỏi tập chờ. Cung cấp sự kiện bài bị từ chối M03/M07 và trả kết quả từ chối có lý do. Đây là quyết định cấp nhóm không khiếu nại, tác giả sửa/gửi lại qua SC018 được, cổng chạy lại. Dữ liệu kết quả theo bước: P19 Bị từ chối; reason=Lạc đề; actor/holder Bình; author Chi; nguồn nhóm; không phảiAI |
| E3.1 | REJECTED | Hệ thống từ chối kết luận vì người thao tác không đúng người giữ hiện tại. Không nhận đè hoặc tự gia hạn từ lần mở của người khác. Dữ liệu kết quả theo bước: P19 holder Dũng hoặc trống; Bình không là holder; quyết định không được ghi |
| E4.1 | REJECTED | Hệ thống kiểm quyền hiện tại và từ chối dù hồ sơ cũ vẫn ghi Bình giữ; không tự nhả ngay chỉ vì mất vai trò (GAP006), quy tắc30 phút vẫn theo nguồn. Dữ liệu kết quả theo bước: Bình hiện Member; P19 Chờ duyệt; không quyết định hợp lệ mới |
| E5.2 | REJECTED | Hệ thống từ chối Group Mod tự chấp nhận/từ chối bài mình; không ghi kết luận. Dữ liệu kết quả theo bước: P20 vẫn chờ; phải Owner/Group Mod khác xử lý đúng quyền giữ |
| E6.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E7.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E8.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E9.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha kết luận: kiểm Hòa còn Group Mod, P19 đang chờ đúng nhóm và Hòa đúng holder, không tự duyệt. Chuyển P19→Đã đăng/ra khỏi tập chờ nhóm, cập nhật mốc thao tác cuối theo nguồn. Trả đã chấp nhận, cung cấp sự kiện bài được đăng M03/M07 và mốc embedding M13; Public theo phạm vi/ẩn danh của bài, không mặc định ra Newest. Dữ liệu kết quả theo bước: P19 Chờ duyệt→Đã đăng; tác giả Chi; anonymous=true; group N11; không đổi quyết định kiểm duyệt hệ thống |
| E10.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E11.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E12.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E13.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E14.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. UC021 pha kết luận: kiểm An còn Owner, P19 đang chờ đúng nhóm và An đúng holder, không tự duyệt. Chuyển P19→Đã đăng/ra khỏi tập chờ nhóm, cập nhật mốc thao tác cuối theo nguồn. Trả đã chấp nhận, cung cấp sự kiện bài được đăng M03/M07 và mốc embedding M13; Public theo phạm vi/ẩn danh của bài, không mặc định ra Newest. Dữ liệu kết quả theo bước: P19 Chờ duyệt→Đã đăng; tác giả Chi; anonymous=true; group N11; không đổi quyết định kiểm duyệt hệ thống |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-003 | Người giữ không thao tác trên bài đủ 30 phút từ mốc cuối | P19: Bình nhận09:40, mở xem09:50→nhả10:20 nếu không thêm thao tác. Dũng chỉ mở10:00 không gia hạn cho Bình. Nhả holder về trống/queue nhóm, không chấp nhận/từ chối/xóa; người đủ quyền nhận lại qua SC020. Không tự nút nhả tay hoặc nhả ngay lúc mất role (GAP006). | FR-M11-13.02, FR-M11-13.03, FR-M11-13.04, BR-M11-20 |
| AUT-M11-004 | M09 đã chấp nhận khiếu nại bài nhóm bị AI tự từ chối | Không BF chỉ SYSTEM: chưa sửa/gửi lại thì không quét lại, coi điểm<0.5: không Owner+duyệt trước Bật→chờ nhóm; duyệt trước Tắt hoặc Owner→Đã đăng và phát sự kiện/mốc embedding. Nếu đã sửa/gửi lại trước kết luận, giữ trạng thái hiện tại, không gọi lại cổng để ghi đè. Không áp quyết định nhóm từ chối/gỡ. Hoàn/đảo cảnh cáo do M09, quyền đọc khi xét Private và trạng thái chuyển tiếp GAP006/008. | FR-M11-13.12, FR-M11-13.14, BR-M11-21, BR-M11-38, FR-M09-08.18, BR-M03-46, FR-M13-03.01 |
| AUT-M11-005 | Sự kiện nhóm hoặc bài vừa hoàn tất đúng nguồn | Mời→người được mời +link; yêu cầu mới→Owner/các Group Mod; chấp nhận yêu cầu→người gửi; bổ nhiệm→người được bổ nhiệm; kick→người bị kick; kế nhiệm chỉ định/tự động→Owner mới; gỡ→tác giả. Bài đăng/từ chối dùng sự kiện M03/M07, Đã đăng giao mốc embedding M13; không hứa tạo embedding xong khi cờ/lỗi của M13. Không báo khi vào ngay Public, từ chối yêu cầu, giáng. Không email hoặc lời mời chấp nhận riêng; thông báo Private vẫn lọc quyền, preview mời chỉ tên/mô tả/link. Thứ tự/lỗi phát GAP007. Thông báo bài mới cho người theo dõi tác giả theo M07 chỉ ở lần công khai đầu đủ điều kiện, không gửi cho bài ẩn danh hoặc người không có quyền xem. | FR-M11-05.02, FR-M11-06.04, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-08.03, FR-M11-08.06, FR-M11-09.06, FR-M11-10.07, FR-M11-11.07, FR-M11-14.06, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, BR-M07-01, FR-M13-03.01, FR-M07-02.22, BR-M07-23 |
| RULE-M11-004 | Gửi bài/cổng nhóm/duyệt bài | Một bài M03 thuộc tối đa một nhóm. Ẩn danh chỉ trong nhóm: bật thì chọn từng bài, tắt chỉ chặn lựa chọn cho bài mới và giữ bài cũ. Không Owner, AI bật: điểm ≥0.9 tự từ chối; 0.5≤điểm<0.9 chờ nhóm; điểm<0.5 theo công tắc duyệt trước. AI tắt chủ đích hoặc Admin không Owner không quét, theo duyệt trước. Lỗi sau một lần thử lại bắt buộc chờ nhóm. Owner bỏ qua queue nhóm: vẫn quét; điểm ≥0.9 từ chối; điểm trung bình hoặc lỗi vào queue Mod hệ thống; sạch hoặc AI tắt đăng ngay. Owner là ADMIN không quét, đăng ngay. Sau M09 chấp nhận AI từ chối không quét lại; đã gửi lại thì không ghi đè. Group Mod không tự nhận/duyệt, vẫn được thấy bài mình trong queue. Từ chối bài cần lý do, tác giả sửa/gửi lại đi cổng thêm lần nữa, không khiếu nại cấp nhóm. Public được phân phối Trending/Following theo M14, không Newest; ẩn danh không vào Following nhờ theo dõi tác giả. Private không ra feed chính kể cả với thành viên, vẫn có trang nhóm/tab Group. | FR-M11-12.01, FR-M11-12.02, FR-M11-12.03, FR-M11-12.04, FR-M11-12.05, FR-M11-12.06, FR-M11-12.07, FR-M11-12.08, FR-M11-12.09, FR-M11-12.10, FR-M11-12.11, FR-M11-12.12, FR-M11-12.13, FR-M11-12.14, FR-M11-12.15, FR-M11-12.16, FR-M11-12.17, FR-M11-12.18, FR-M11-12.19, FR-M11-12.20, BR-M11-01, BR-M11-16, BR-M11-17, BR-M11-18, BR-M11-19, BR-M11-40, FR-M11-02.05, FR-M11-02.06, FR-M11-02.15, FR-M11-13.01, FR-M11-13.02, FR-M11-13.03, FR-M11-13.04, FR-M11-13.05, FR-M11-13.06, FR-M11-13.07, FR-M11-13.08, FR-M11-13.09, FR-M11-13.10, FR-M11-13.11, FR-M11-13.12, FR-M11-13.13, FR-M11-13.14, BR-M11-20, BR-M11-21, BR-M11-22, BR-M11-38, BR-M11-39, FR-M03-04.05, FR-M13-02.11, FR-M14-04.07, FR-M14-04.09, FR-M14-04.13, FR-M14-05.01, FR-M05-05.11 |
| RULE-M11-005 | Rời/kick/gỡ/xóa và hệ quả nội dung/điểm | Rời/kick giữ nội dung, tác giả, lựa chọn ẩn danh và điểm. Public còn cho sửa/xóa nội dung mình theo M03/M04; Private không cho sau rời. Kick không tự chặn, được quay lại theo cổng. Owner tự rời còn người khác phải chọn/xác nhận kế nhiệm, chuyển quyền trước rồi đưa người cũ ra. Owner cuối được cảnh báo và chỉ xóa khi xác nhận, khác kế nhiệm tự động. Gỡ là dấu xóa mềm, bài giữ trạng thái đăng, chỉ tập tác giả/Owner/Group Mod/Mod/Admin theo lớp quyền còn xem; không trừ điểm, có thông báo, không tự hiện lại/khiếu nại cấp nhóm. Xóa nhóm làm mọi nội dung không hiện với ai nhưng giữ dữ liệu/điểm, không tự khôi phục hoặc xóa cứng. Không suy chính sách điểm của việc tác giả tự xóa từ chính sách gỡ nhóm. | FR-M11-09.05, FR-M11-09.07, FR-M11-10.01, FR-M11-10.02, FR-M11-10.08, FR-M11-10.09, BR-M11-24, FR-M12-02.15, FR-M11-15.01, FR-M11-15.02, FR-M11-15.03, FR-M11-15.05, BR-M11-23, FR-M12-02.14, FR-M11-10.03, FR-M11-10.04, FR-M11-10.05, FR-M11-10.06, FR-M11-10.07, FR-M11-14.01, FR-M11-14.02, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, FR-M11-14.08, BR-M11-25, BR-M11-26, BR-M11-30, FR-M12-02.16, FR-M15-02.27 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Queuelistfilter/selfview | Onlysamegroupqueue, ownvisible,noclaim/renew |
| IMP-02 | Concurrentclaim/expiredboundary | Oneholder,exact30minexpired,nojoblagbypass |
| IMP-03 | Openactivity | Onlycurrentholderdetailrenew, list/otherreadnochange |
| IMP-04 | Wrongholder/self/rolelost | 403/409beforeterminalwrite |
| IMP-05 | Staletab/resubmit/sameactorreclaim | review/holdversionfencesoldcommand |
| IMP-06 | Approvepublication | PUBLISHED+marker+requirednoticesatomic,noduplicates |
| IMP-07 | Rejectreason/appeal | 400blank,groupREJECTEDnoappeal,AIcategorynull |
| IMP-08 | Expiryjobtouchrace | Recheckcurrenttimeunderlock,no prematureclear |
| IMP-09 | AcceptedAIappealresubmitted | Nooverwrite,clean-gatenoAI |
| IMP-10 | Feature/Private/anonymous | ADMINflagonly,followereffectsfiltered |
| IMP-11 | Notificationfail/SSEdisconnect | RollbackDBrequired,transportaftercommit |
| IMP-12 | Holdermembershipdeparture | HistoricalFKpreserved,currentrolechecked;GAP006explicit |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-006/008 giữ các giao nhau role/Owner/Group/case khi chờ;007 giữ transaction/publicationfanout nguồn chưa chốt hoàn toàn. DR-GROUP-QUEUE-VERSION và DR-GROUP-MEMBERSHIP-LIFECYCLE cần review migration/consumer integration trước code. SourceisAwaitingGroupReview/holder/time đã có; không giả version metadata nằm trong405cột. Các hành vi version/OPENPOST là đề xuất kỹ thuật, không tự sửaSC. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-006 | NOTE-M11-06; FR-M11-02.05, FR-M11-02.15, FR-M11-13.14, BR-M11-20, BR-M11-39, BR-M11-40, BR-M03-46 | SC018/020/021, AUT003/004: nhóm/Owner/role thay đổi giữa lúc AI/duyệt/khiếu nại chờ, Group Mod có bài chờ rồi thànhOwner, mất role holder chưa đủ hợp đồng. Kiểm quyền hiện tại, không tự nhả sớm/chuyển queue/xả bài; giữ ngoại lệ đã gửi lại không ghi đè. | SC-M11-018, SC-M11-020, SC-M11-021, AUT003/004 | yes | open | - |

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-007 | NOTE-M11-07; FR-M11-10.04, FR-M11-02.14, FR-M11-15.01, BR-M11-37 | SC002/003/017 và các nhánh phát sự kiện: giao dịch/thất bại/thứ tự phát, chấp nhận hàng loạt/đồng thời chưa chốt. Giữ thứ tự chuyển Owner trước khi đưa người cũ ra theo nguồn, không bịa atomicity/rollback/retry/outbox/thông báo lỗi. | SC-M11-002, SC-M11-003, SC-M11-017 | yes | open | - |

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-008 | NOTE-M11-08; BR-M11-33, BR-M11-40, FR-M03-06.01, FR-M03-07.02, FR-M09-06.04, FR-M09-06.05 | SC005/AUT004: giao tiếp Private trong ngữ cảnh xét khiếu nại M09 chưa có mô tả tương ứng đủ rõ ở M11. Giữ quyền ngữ cảnh owner M09/M03/M08, không biến cấm mở trang thường thành cấm xét hợp lệ hoặc tự cho xem toàn Private. | SC-M11-005, AUT004 | yes | open | - |

Không tự sửa FR/US/SC/ARCH hoặc đóng GAP vì đã đề xuất kỹ thuật. Mọi dependency owner TV2 chỉ là contract caller cần, chưa khẳng định owner đã triển khai.

## 12. QA tài liệu và source snapshot

Trạng thái: đã render và tự review kỹ thuật; user review pending. Chưa gen code, chưa có runtime pass.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `docs/specs/scenarios/M11/SC-M11.md` | 9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b |
| `docs/specs/us/US-M11.md` | 3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76 |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/fr/FR-M09.md` | 8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea |
| `docs/specs/fr/FR-M13.md` | 54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 6 Mermaid/6 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 4 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 50 link local hợp lệ, không source hash drift.
- 37 E / 40 terminal / 3 AUT; 12 ca IMP dự kiến. Chưa chạy runtime.
