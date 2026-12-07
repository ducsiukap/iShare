# Xin gia nhập qua link mời — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chat / Thành viên 2. Một design.md cuối cùng; chưa application code/runtime, chờ user review.

## 1. Phạm vi và nguồn

Luồng mới/completion theo check list. Đọc [CONTRACTS.md](../CONTRACTS.md) cùng tài liệu này trước khi gen code. FR-M16 v 1.0 Đã chốt, US Chờ duyệt, SC v 1.5 Đang soạn; method/DTO/schema mới là đề xuất.

- [FR-M16.md](../../../../../../../docs/specs/fr/FR-M16.md)
- [US-M16.md](../../../../../../../docs/specs/us/US-M16.md)
- [SC-M16.md](../../../../../../../docs/specs/scenarios/M16/SC-M16.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [routes.tsx](../../../../../../../source/frontend/src/features/chat/routes.tsx)
- [sse.ts](../../../../../../../source/frontend/src/shared/sse.ts)
- [Sse Service.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [Api Exception Handler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [design.md](../../notification/chat-popup-and-badge/design.md)
- [design.md](../../notification/mute-conversation/design.md)
- [ChatJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatJoinRequest.java)
- [ChatMemberProposal.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatMemberProposal.java)
- [Conversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Conversation.java)
- [ConversationMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ConversationMember.java)
- [Message.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Message.java)
- [ChatRequestStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ChatRequestStatus.java)
- [ChatRole.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ChatRole.java)
- [ConversationMemberStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ConversationMemberStatus.java)
- [ConversationType.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ConversationType.java)
- [ChatInvitePage.tsx](../../../../../../../source/frontend/src/features/chat/pages/ChatInvitePage.tsx)
- [Conversation Page.tsx](../../../../../../../source/frontend/src/features/chat/pages/ConversationPage.tsx)
- [Messages Page.tsx](../../../../../../../source/frontend/src/features/chat/pages/MessagesPage.tsx)
- [analysis-design.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/analysis-design.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/detail.md)
- [report.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/report.md)
- [analysis-design.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/analysis-design.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/detail.md)
- [report.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/report.md)
- [CONTRACTS.md](../CONTRACTS.md)

## 2. Boundary/control → operation/owner

| Control/trigger | in/out/sub | Operation và kết quả |
|---|---|---|
| code từ route | in hidden | GET previewInvite, không grant membership |
| Tên nhóm/relationship/canRequest | out | InvitePreview, không số người/messages |
| Xin gia nhập | sub | requestJoin, không body actorId |
| Đăng nhập rồi quay lại | sub | Guest next route, không auto-submit |
| Pending/full/member/error | out | Current response, JOINED mới được đọc history |

### SC-M16-009 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Mở link mời L-G-ABC để xin gia nhập. | D9 D ACTIVE chưa là thành viên, nhóm tổng 3, duyệt Tắt, không có yêu cầu Chờ duyệt của D. | M2 | FR-M16-16.01, FR-M16-16.02, FR-M16-16.03, FR-M16-16.04, FR-M16-16.05, FR-M16-16.06, FR-M16-16.07, FR-M16-16.08, BR-M16-06, BR-M16-28, BR-M16-29 |
| M2 | SYSTEM | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm người mở link có phiên hợp lệ và cờ Chat, trả tên Ôn thi Lý cùng lựa chọn Xin gia nhập, chưa hiển thị tin của nhóm. | D chỉ thấy tên Ôn thi Lý và lựa chọn Xin gia nhập, chưa thấy lịch sử. | M3 | FR-M16-16.01, FR-M16-16.02, FR-M16-16.03, FR-M16-16.04, FR-M16-16.05, FR-M16-16.06, FR-M16-16.07, FR-M16-16.08, BR-M16-06, BR-M16-28, BR-M16-29, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-05, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28 |
| M3 | ACT-002 | Chọn Xin gia nhập nhóm. | D9 link G-ABC, người xin D. | M4 | FR-M16-16.03 |
| M4 | SYSTEM | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm nhóm chưa 100, D chưa có yêu cầu gia nhập Chờ duyệt tới nhóm. Công tắc Tắt. UC-M16-019 kiểm người đích chưa là thành viên, đủ điều kiện tài khoản và số thành viên thực tế trước khi vào, gồm cả tài khoản không ACTIVE đang còn tư cách. Ghi Member, người mới/vào lại đọc được toàn lịch sử, không áp cutoff cũ. Người chờ chưa chiếm chỗ. Khi vào lại cung cấp M07 thay đổi tư cách để bắt đầu Đang nhận riêng nhóm, giữ cài đặt tắt toàn Chat. Trả kết quả gia nhập, không thông báo được mời. | D Member, tổng 3→4, toàn lịch sử được phép xem, không tự tạo tin hay đọc lịch sử thay D. | END:SUCCESS | FR-M16-16.03, FR-M16-16.05, FR-M16-16.06, FR-M16-16.08, FR-M16-02.02, FR-M16-08.05, FR-M16-08.07, FR-M16-08.08, FR-M16-08.09, FR-M16-08.13, FR-M16-10.01, FR-M16-10.03, FR-M16-10.07, BR-M16-03, BR-M16-25, BR-M16-27, BR-M16-28, BR-M16-29, FR-M07-09.08, BR-M07-08, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-05, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28 |

## 3. Client: com position/state

SCR-M16-05 hiển thị tên và Xin gia nhập, không message, không số thành viên. Guest về `/login?next=/chat-invite/{code}` rồi quay lại, không tự submit sau login. Pending disable submit; full/member/not-found states theo current response. JOINED navigate conversation rồi tự load history khi mở; PENDING chỉ giữ trạng thái chờ, không hiển thị tin. Trạng thái từng request không lấy từ local cache cũ thay backend.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ChatInvitePage {
        +code string
        -preview InvitePreview nullable
        -model JoinView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +previewInvite(input) Promise~void~
        +requestJoin(input) Promise~void~
      }
    }
    namespace API {
      class ChatApi {
        +previewInvite(input) Promise~InvitePreview~
        +requestJoin(input) Promise~JoinView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class JoinView {
        +conversationId Long
        +outcome JOINED_or_PENDING
        +requestId Long nullable
      }
    }
    ChatInvitePage --> ChatApi
    ChatApi --> SharedApi
    ChatInvitePage --> JoinView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboards đã đọc

- [SCR-M16-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--default--desktop--dark.dc.html): 6 controls; “Viết bài”, “3”, “2”, “P”, “Xin gia nhập”.
- [SCR-M16-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--default--desktop.dc.html): 6 controls; “Viết bài”, “3”, “2”, “P”, “Xin gia nhập”.
- [SCR-M16-05--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--error--desktop.dc.html): 6 controls; “Viết bài”, “3”, “2”, “P”, “Thử lại”.
- [SCR-M16-05--full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--full--desktop.dc.html): 6 controls; “Viết bài”, “3”, “2”, “P”, “Xin gia nhập”.
- [SCR-M16-05--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--guest--desktop.dc.html): 5 controls; “Tìm kiếm”, “Đăng nhập”, “Đăng ký”, “Đăng nhập”, “Đăng ký”.
- [SCR-M16-05--member--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--member--desktop.dc.html): 6 controls; “Viết bài”, “3”, “2”, “P”, “Mở cuộc trò chuyện”.
- [SCR-M16-05--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--not-found--desktop.dc.html): 6 controls; “Viết bài”, “3”, “2”, “P”, “Về Tin nhắn”.
- [SCR-M16-05--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-05--pending--desktop.dc.html): 6 controls; “Viết bài”, “3”, “2”, “P”, “Xin gia nhập”.

## 4. Class server: interface/impl, repository, entity

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class ChatInviteController {
        +previewInvite(path,body,principal) InvitePreview
        +requestJoin(path,body,principal) JoinView
      }
    }
    namespace Service {
      class GroupChatAdminService {
        <<interface>>
        +previewInvite(actor,input) InvitePreview
        +requestJoin(actor,input) JoinView
      }
      class GroupChatAdminServiceImpl {
        +previewInvite(actor,input) InvitePreview
        +requestJoin(actor,input) JoinView
      }
    }
    namespace Repository {
      class ConversationRepository {
        +findByIdForUpdate(id) Conversation
        +findByInviteCode(code) Conversation nullable
        +save(conversation) Conversation
        +findDirectPair(low,high) Conversation nullable
      }
      class ConversationMemberRepository {
        +currentCount(cid) long
        +findMembership(cid,uid) ConversationMember nullable
        +save(member) ConversationMember
        +currentMembers(cid) MemberRows
      }
      class ChatPendingRepository {
        +pendingUnion(cid) PendingRows
        +findScoped(kind,cid,id) PendingRow
        +saveJoin(request) ChatJoinRequest
        +saveProposal(proposal) ChatMemberProposal
        +hasPendingJoin(cid,uid) boolean
      }
    }
    namespace Entities {
      class Conversation {
        +id Long
        +type ConversationType
        +name String nullable
        +isApprovalOn Boolean nullable
        +inviteLink String nullable
        +Conversation(type,name,isApprovalOn,inviteLink)
      }
      class ConversationMember {
        +id Long
        +role ChatRole nullable
        +status ConversationMemberStatus
        +leftAt Instant nullable
        +user User
        +conversation Conversation
        +lastReadMessage Message nullable
        +ConversationMember(role,status,leftAt,user,conversation,lastReadMessage)
      }
      class ChatJoinRequest {
        +id Long
        +status ChatRequestStatus
        +createdAt Instant
        +conversation Conversation
        +requester User
        +ChatJoinRequest(status,createdAt,conversation,requester)
      }
    }
    namespace OwnerContracts {
      class ChatAccessService {
        +requireActor(principal,action) ActorContext
        +lockUsersOrdered(ids) LockedUsers
        +batchIdentities(ids) UserIdentityMap
        +requireEligibleTargets(ids) UserRefMap
      }
      class ChatWorkflowService {
        +previewInvite(principal,input) InvitePreview
        +requestJoin(principal,input) JoinView
      }
      class ChatAdmissionService {
        +admit(context,userId) MembershipOutcome
      }
    }
    GroupChatAdminServiceImpl ..|> GroupChatAdminService
    GroupChatAdminServiceImpl --> ConversationRepository
    GroupChatAdminServiceImpl --> ConversationMemberRepository
    GroupChatAdminServiceImpl --> ChatPendingRepository
    ChatInviteController --> ChatWorkflowService
    ChatWorkflowService --> GroupChatAdminService
    ChatWorkflowService --> ChatAccessService
    ConversationRepository --> Conversation
    ConversationMemberRepository --> ConversationMember
    Conversation "1" <-- "0..*" ConversationMember
    namespace DTO {
      class JoinView {
        +conversationId Long
        +outcome JOINED_or_PENDING
        +requestId Long nullable
      }
      class ChatViewMapper {
        +mapInvitePreview(outcome,viewer) InvitePreview
        +map(outcome,viewer) JoinView
      }
    }
    ChatWorkflowService --> ChatViewMapper
    GroupChatAdminServiceImpl --> ChatAdmissionService
    namespace AdditionalDTO {
      class InvitePreview {
        +name string
        +relationship NONE_MEMBER_or_PENDING
        +canRequest boolean
      }
    }
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, DTO và query mapping

GET 200 InvitePreview `{name,relationship:NONE|MEMBER|PENDING,canRequest:boolean}`; không memberCount/messages/invite admin metadata. Unknown code 404. POST 200 JoinView, owner từ principal. Approval false →JOINED via common admission; true→ChatJoinRequest(PENDING,now,conversation,actor). **Cap 100 từ chối cả tạo pending join** theo FR16.05, pending không giữ slot. Một pending join/cùng user/cid →409; REJECTED trước đó có thể xin ngay, tạo row mới không cooldown. Preview không grant POST, phải resolve/recheck code/group/account/flag mỗi request. Cross-kind pending/during-state-change là GAP004; zero-member group/link GAP006.

Xem cùng [shared admission/FIFO sequence](../change-chat-approval-policy/design.md#8-sequence-server-và-diễn-giải-từng-message): chỉ một implementation UC019/020, không viết admission riêng cho mỗi caller.

## 6. Thực thi, transaction, failure và trade-off

GET read-only snapshot, chỉ name/state. POST preplan actor then Conversation lock, count/current member/has Pending Join/current approval. Join success full history gồm trước lần vào, current row update hoặc constructor; không read-all/reset marker. Required transaction admission+request state; không phát Notice được mời. Trade-off separate preview và command bảo mật message nhưng cần recheck sau preview; không dùng “canRequest” để bypass target eligibility/cap. Invalid code generic 404, không serialize Group entities.

Required transaction, khóa, envelope, current access, safe projection và side effects phải tuân [contract chung](../CONTRACTS.md), không copy framework/error schema từ report cũ.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as ChatInvitePage
    participant A as ChatApi
    participant H as SharedApi
    participant S as Server
    U->>P: open boundary
    P->>P: initialize generation and viewerEpoch
    alt Mở link mời
    U->>P: previewInvite(input)
    P->>A: previewInvite(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/chat-invites/{code}
    S-->>H: InvitePreview or numeric rejection
    break rejected or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    H-->>A: validated envelope data
    A-->>P: InvitePreview
    else Xin gia nhập
    U->>P: requestJoin(input)
    P->>A: requestJoin(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/chat-invites/{code}/requests
    S-->>H: JoinView or numeric rejection
    break rejected or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    H-->>A: validated envelope data
    A-->>P: JoinView
    end
    P->>P: render result and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở đúng route/dialog của luồng; tạo state theo target hiện tại, chưa submit mutation.

2. Chụp cid/target/epoch, hủy hoặc bỏ response cũ khi đổi route/account; draft không bị reset bởi query stale.

3. Control “Mở link mời” nhận Invite Query; điều kiện visible/pending trong mục 2/3, không tin quyền FE thay backend.

4. Single-flight mutation theo target, read/loadmore giữ cursor đúng generation; không tự retry write unknown.

5. Chọn HTTP/body theo mục 5, credential từ shared auth, không body actor Id.

6. Chỉ một Server ở HTTP boundary; controllers/services/repositories ở sequence server.

7. Success write sau commit; numeric status/data.errors/data.reason theo contract, không ProblemDetail.

8. 401 cần signin,403 clear quyền mất,404 không lộ cuộc riêng,409 refetch,503 cờ/lỗi kỹ thuật theo response; không mọi endpoint đều có mọi mã.

9. Giữ draft và thông báo lỗi tại control; không success giả, không gửi lại mutation tự động khi cờ bật.

10. Map typed projection, không JPA entity/private content đã thu hồi.

11. Apply đúng viewerEpoch/generation/target; invalidate keys và continuation cụ thể mục 6.

12. Control “Xin gia nhập” nhận No Body; điều kiện visible/pending trong mục 2/3, không tin quyền FE thay backend.

13. Single-flight mutation theo target, read/loadmore giữ cursor đúng generation; không tự retry write unknown.

14. Chọn HTTP/body theo mục 5, credential từ shared auth, không body actor Id.

15. Chỉ một Server ở HTTP boundary; controllers/services/repositories ở sequence server.

16. Success write sau commit; numeric status/data.errors/data.reason theo contract, không ProblemDetail.

17. 401 cần signin,403 clear quyền mất,404 không lộ cuộc riêng,409 refetch,503 cờ/lỗi kỹ thuật theo response; không mọi endpoint đều có mọi mã.

18. Giữ draft và thông báo lỗi tại control; không success giả, không gửi lại mutation tự động khi cờ bật.

19. Map typed projection, không JPA entity/private content đã thu hồi.

20. Apply đúng viewerEpoch/generation/target; invalidate keys và continuation cụ thể mục 6.

21. Escape plain text, aria-live pending/error, trả focus control mở dialog; các mutation khác là yêu cầu độc lập.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as ChatInviteController
    participant W as ChatWorkflowService
    participant A as ChatAccessService
    participant S as GroupChatAdminService
    participant R as ConversationRepository
    participant JR as ChatJoinRequest
    participant MR as ConversationMemberRepository
    participant QR as ChatPendingRepository
    participant AD as ChatAdmissionService
    participant MP as ChatViewMapper
    C->>W: previewInvite(principal,input)
    W->>A: requireActor(principal,action)
    break access rejected
    A-->>W: numeric 401 403 or 503
    W-->>C: typed access rejection
    end
    W->>S: previewInvite(actor,input)
    S->>R: findByInviteCode(code)
    S->>MR: findMembership(cid,uid)
    S-->>W: InvitePreview fields
    W->>MP: mapInvitePreview(outcome,viewer)
    MP-->>W: InvitePreview
    W-->>C: committed InvitePreview
```

[![Sequence — server-previewInvite](diagrams/server-previewInvite.svg)](diagrams/server-previewInvite.svg)

<!-- sequence-steps:authored:start -->

1. Controller parse đúng HTTP/path/body; workflow là transaction entry, actor không lấy từ body.

2. Kiểm current session/account/cờ theo contract; lệnh sau preview/loadmore vẫn kiểm lại.

3. Dừng trước domain write; FE giữ/clear đúng dữ liệu theo status, không tạo success giả.

4. HTTP code số khớp envelope; không ProblemDetail.

5. Gọi domain service cùng required transaction hoặc read snapshot; các preplan/lock ở mục 6 được thực hiện trước row writes.

6. Resolve GROUP trong own table, unknown 404.

7. Chỉ tính relationship của actor, không trả members/messages.

8. GET không tự join hoặc ghi pending.

9. Mapper dựng DTO từ kết quả owner và safe fields; không trả JPA entity hoặc nội dung recalled.

10. Projection đúng field schema mục 5, conditional fields theo membership.

11. Write chỉ ack sau commit; query không giả ghi mốc hoặc tạo quan hệ khi chỉ preview.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as ChatInviteController
    participant W as ChatWorkflowService
    participant A as ChatAccessService
    participant S as GroupChatAdminService
    participant R as ConversationRepository
    participant JR as ChatJoinRequest
    participant MR as ConversationMemberRepository
    participant QR as ChatPendingRepository
    participant AD as ChatAdmissionService
    participant MP as ChatViewMapper
    C->>W: requestJoin(principal,input)
    W->>A: requireActor(principal,action)
    break access rejected
    A-->>W: numeric 401 403 or 503
    W-->>C: typed access rejection
    end
    W->>S: requestJoin(actor,input)
    S->>A: lockUsersOrdered(actorIds)
    S->>R: findByIdForUpdate(cid)
    S->>MR: currentCount(cid)
    S->>QR: hasPendingJoin(cid,uid)
    alt approval on
    S->>JR: ChatJoinRequest(PENDING,now,conversation,actor)
    S->>QR: saveJoin(request)
    else approval off
    S->>AD: admit(context,uid)
    end
    S-->>W: JoinView source outcome
    W->>MP: map(outcome,viewer)
    MP-->>W: JoinView
    W-->>C: committed JoinView
```

[![Sequence — server-requestJoin](diagrams/server-requestJoin.svg)](diagrams/server-requestJoin.svg)

<!-- sequence-steps:authored:start -->

1. Controller parse đúng HTTP/path/body; workflow là transaction entry, actor không lấy từ body.

2. Kiểm current session/account/cờ theo contract; lệnh sau preview/loadmore vẫn kiểm lại.

3. Dừng trước domain write; FE giữ/clear đúng dữ liệu theo status, không tạo success giả.

4. HTTP code số khớp envelope; không ProblemDetail.

5. Gọi domain service cùng required transaction hoặc read snapshot; các preplan/lock ở mục 6 được thực hiện trước row writes.

6. Account current trước conversation.

7. Resolve code→id rồi khóa/recheck same code/group.

8. 100 thì reject cả approval on pending join.

9. Chặn own pending join, không suy mọi kind là trùng.

10. Ghi PendingRow, không slot.

11. Partial unique pending join hỗ trợ race.

12. Full history, không reset marker hoặc old mute.

13. JOINED/PENDING rõ, không nội dung riêng tư trước membership.

14. Mapper dựng DTO từ kết quả owner và safe fields; không trả JPA entity hoặc nội dung recalled.

15. Projection đúng field schema mục 5, conditional fields theo membership.

16. Write chỉ ack sau commit; query không giả ghi mốc hoặc tạo quan hệ khi chỉ preview.

<!-- sequence-steps:authored:end -->

## 9. Trace mọi nhánh E và terminal

### SC-M16-009 — guard → HTTP → writes/UI

| E | Guard nguồn | HTTP đề xuất | Hiệu ứng/continuation nguồn phải giữ |
|---|---|---|---|
| E1 | D chọn xin khi duyệt Bật, tổng 3, không có pending trùng. | 200 | E1.1: Kiểm các điều kiện rồi tạo J-D Chờ duyệt, trả kết quả đã ghi nhận yêu cầu. D chưa là thành viên, chưa đọc lịch sử, chưa chiếm chỗ 100. Quyết định Admin là chức năng SC-M16-010. J-D Chờ duyệt, tổng 3 giữ 3. Đây là thành công ghi nhận yêu cầu xin, không tuyên bố D đã vào. → END:SUCCESS |
| E2 | Nhóm đã 100 tại lúc xin, gồm cả khi duyệt Bật. | 409 | E2.1: Từ chối xin gia nhập theo giới hạn nguồn trước khi tạo yêu cầu mới. D9-full tổng 100, không có J-D mới hay Member D. → END:REJECTED |
| E3 | D đã có J-D Chờ duyệt tới cùng nhóm. | 409 | E3.1: Từ chối gửi thêm yêu cầu gia nhập đang chờ. J-D Chờ duyệt giữ nguyên, không thêm yêu cầu mới. → END:REJECTED |
| E4 | J-D cũ Đã từ chối, D xin lại ngay, duyệt vẫn Bật và còn chỗ. | 200 | E4.1: Ghi yêu cầu mới J-D2 Chờ duyệt, trả kết quả ghi nhận, không áp cooldown hoặc trần số lần. J-D cũ Đã từ chối, J-D2 Chờ duyệt mới, D chưa là thành viên. → END:SUCCESS |
| E5 | D là cựu xin lại khi duyệt Tắt, còn chỗ và đủ điều kiện. | 200 | E5.1: UC-M16-019 kiểm người đích chưa là thành viên, đủ điều kiện tài khoản và số thành viên thực tế trước khi vào, gồm cả tài khoản không ACTIVE đang còn tư cách. Ghi Member, người mới/vào lại đọc được toàn lịch sử, không áp cutoff cũ. Người chờ chưa chiếm chỗ. Khi vào lại cung cấp M07 thay đổi tư cách để bắt đầu Đang nhận riêng nhóm, giữ cài đặt tắt toàn Chat. Kết nạp lại theo công tắc hiện tại và trả tư cách Member. D9-rejoin D current mới, toàn lịch sử được phép, không có danh sách chặn. Mốc vào lại còn GAP-SC-M16-005. → END:SUCCESS |
| E6 | Tài khoản người yêu cầu đang BANNED khi thao tác. | 403 | E6.1: UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. → END:REJECTED |
| E7 | Cờ Chat Tắt, người yêu cầu không ADMIN hệ thống, kể cả Admin nhóm chat. | 503 | E7.1: UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. → END:REJECTED |
| E8 | Đã qua bước xem ban đầu, nhưng cờ Chat Tắt với người không ADMIN tại lúc gửi yêu cầu hoặc quyết định. | 503 | E8.1: UC-M16-018 kiểm tại thao tác gửi và từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Trả kết quả, không làm bù thao tác này khi cờ bật lại. Giữ dữ liệu đã có trước M3, không thực hiện yêu cầu xin hoặc quyết định duyệt bị chặn. → END:REJECTED |
| E9 | Đã qua bước xem ban đầu, nhưng người gọi BANNED hoặc không còn quyền thao tác tại lúc gửi. | 401/403 | E9.1: UC-M16-018 từ chối thao tác gửi theo trạng thái hoặc tư cách hiện tại, trả kết quả chưa thực hiện yêu cầu này. Danh sách hoặc preview đã xem không cấp quyền gửi tiếp sau khi mất quyền. Chính sách giao stream cũ giữ GAP-SC-M16-001. → END:REJECTED |
| E10 | ACT-001 — Guest yêu cầu chức năng từ đầu khi cờ Bật. | 401 | E10.1: Mở link mời L-G-ABC để xin gia nhập. Không có phiên đăng nhập, dữ liệu đích như đường chính. → E10.2<br/>E10.2: Yêu cầu đăng nhập trước khi xin gia nhập, chưa cấp quyền đọc tin hoặc ghi yêu cầu gia nhập. Đăng nhập thuộc M01, sau có phiên actor có thể mở lại link và thực hiện đủ M1–M4, không hứa tự chuyển hướng. Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. → END:REJECTED |
| E11 | ACT-007 — ADMIN hệ thống ACTIVE, đã đủ membership/vai trò nhóm/sở hữu/giới hạn như đường chính, cờ Tắt. | 200 | E11.1: Mở link mời L-G-ABC để xin gia nhập. D9 D ACTIVE chưa là thành viên, nhóm tổng 3, duyệt Tắt, không có yêu cầu Chờ duyệt của D. Đường V này tài khoản khởi tạo là ADMIN hệ thống, có đủ tư cách cuộc/nhóm theo đường chính, cờ Tắt. → E11.2<br/>E11.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm người mở link có phiên hợp lệ và cờ Chat, trả tên Ôn thi Lý cùng lựa chọn Xin gia nhập, chưa hiển thị tin của nhóm. D chỉ thấy tên Ôn thi Lý và lựa chọn Xin gia nhập, chưa thấy lịch sử. → E11.3<br/>E11.3: Chọn Xin gia nhập nhóm. D9 link G-ABC, người xin D. → E11.4<br/>E11.4: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm nhóm chưa 100, D chưa có yêu cầu gia nhập Chờ duyệt tới nhóm. Công tắc Tắt. UC-M16-019 kiểm người đích chưa là thành viên, đủ điều kiện tài khoản và số thành viên thực tế trước khi vào, gồm cả tài khoản không ACTIVE đang còn tư cách. Ghi Member, người mới/vào lại đọc được toàn lịch sử, không áp cutoff cũ. Người chờ chưa chiếm chỗ. Khi vào lại cung cấp M07 thay đổi tư cách để bắt đầu Đang nhận riêng nhóm, giữ cài đặt tắt toàn Chat. Trả kết quả gia nhập, không thông báo được mời. D Member, tổng 3→4, toàn lịch sử được phép xem, không tự tạo tin hay đọc lịch sử thay D. → END:SUCCESS |

### Terminal nguồn SC-M16-009

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm nhóm chưa 100, D chưa có yêu cầu gia nhập Chờ duyệt tới nhóm. Công tắc Tắt. UC-M16-019 kiểm người đích chưa là thành viên, đủ điều kiện tài khoản và số thành viên thực tế trước khi vào, gồm cả tài khoản không ACTIVE đang còn tư cách. Ghi Member, người mới/vào lại đọc được toàn lịch sử, không áp cutoff cũ. Người chờ chưa chiếm chỗ. Khi vào lại cung cấp M07 thay đổi tư cách để bắt đầu Đang nhận riêng nhóm, giữ cài đặt tắt toàn Chat. Trả kết quả gia nhập, không thông báo được mời. Dữ liệu kết quả theo bước: D Member, tổng 3→4, toàn lịch sử được phép xem, không tự tạo tin hay đọc lịch sử thay D. |
| E1.1 | SUCCESS | Kiểm các điều kiện rồi tạo J-D Chờ duyệt, trả kết quả đã ghi nhận yêu cầu. D chưa là thành viên, chưa đọc lịch sử, chưa chiếm chỗ 100. Quyết định Admin là chức năng SC-M16-010. Dữ liệu kết quả theo bước: J-D Chờ duyệt, tổng 3 giữ 3. Đây là thành công ghi nhận yêu cầu xin, không tuyên bố D đã vào. |
| E2.1 | REJECTED | Từ chối xin gia nhập theo giới hạn nguồn trước khi tạo yêu cầu mới. Dữ liệu kết quả theo bước: D9-full tổng 100, không có J-D mới hay Member D. |
| E3.1 | REJECTED | Từ chối gửi thêm yêu cầu gia nhập đang chờ. Dữ liệu kết quả theo bước: J-D Chờ duyệt giữ nguyên, không thêm yêu cầu mới. |
| E4.1 | SUCCESS | Ghi yêu cầu mới J-D2 Chờ duyệt, trả kết quả ghi nhận, không áp cooldown hoặc trần số lần. Dữ liệu kết quả theo bước: J-D cũ Đã từ chối, J-D2 Chờ duyệt mới, D chưa là thành viên. |
| E5.1 | SUCCESS | UC-M16-019 kiểm người đích chưa là thành viên, đủ điều kiện tài khoản và số thành viên thực tế trước khi vào, gồm cả tài khoản không ACTIVE đang còn tư cách. Ghi Member, người mới/vào lại đọc được toàn lịch sử, không áp cutoff cũ. Người chờ chưa chiếm chỗ. Khi vào lại cung cấp M07 thay đổi tư cách để bắt đầu Đang nhận riêng nhóm, giữ cài đặt tắt toàn Chat. Kết nạp lại theo công tắc hiện tại và trả tư cách Member. Dữ liệu kết quả theo bước: D9-rejoin D current mới, toàn lịch sử được phép, không có danh sách chặn. Mốc vào lại còn GAP-SC-M16-005. |
| E6.1 | REJECTED | UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Dữ liệu kết quả theo bước: Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. |
| E7.1 | REJECTED | UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Dữ liệu kết quả theo bước: Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. |
| E8.1 | REJECTED | UC-M16-018 kiểm tại thao tác gửi và từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Trả kết quả, không làm bù thao tác này khi cờ bật lại. Dữ liệu kết quả theo bước: Giữ dữ liệu đã có trước M3, không thực hiện yêu cầu xin hoặc quyết định duyệt bị chặn. |
| E9.1 | REJECTED | UC-M16-018 từ chối thao tác gửi theo trạng thái hoặc tư cách hiện tại, trả kết quả chưa thực hiện yêu cầu này. Dữ liệu kết quả theo bước: Danh sách hoặc preview đã xem không cấp quyền gửi tiếp sau khi mất quyền. Chính sách giao stream cũ giữ GAP-SC-M16-001. |
| E10.2 | REJECTED | Yêu cầu đăng nhập trước khi xin gia nhập, chưa cấp quyền đọc tin hoặc ghi yêu cầu gia nhập. Đăng nhập thuộc M01, sau có phiên actor có thể mở lại link và thực hiện đủ M1–M4, không hứa tự chuyển hướng. Dữ liệu kết quả theo bước: Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. |
| E11.4 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm nhóm chưa 100, D chưa có yêu cầu gia nhập Chờ duyệt tới nhóm. Công tắc Tắt. UC-M16-019 kiểm người đích chưa là thành viên, đủ điều kiện tài khoản và số thành viên thực tế trước khi vào, gồm cả tài khoản không ACTIVE đang còn tư cách. Ghi Member, người mới/vào lại đọc được toàn lịch sử, không áp cutoff cũ. Người chờ chưa chiếm chỗ. Khi vào lại cung cấp M07 thay đổi tư cách để bắt đầu Đang nhận riêng nhóm, giữ cài đặt tắt toàn Chat. Trả kết quả gia nhập, không thông báo được mời. Dữ liệu kết quả theo bước: D Member, tổng 3→4, toàn lịch sử được phép xem, không tự tạo tin hay đọc lịch sử thay D. |

User/receipt identities đi qua ChatAccessService.batchIdentities một lần cho tập ID trên trang; không N+1 User HTTP hoặc JOIN bảng users. Mapper escape plain text trên FE; nội dung recalled không nằm trong data/ARIA/title/event gốc.

### Failure path kỹ thuật cần nghiệm thu

Với mutation, nếu flush/required owner write lỗi sau entity transition thì toàn transaction rollback, callback SSE không chạy; HTTP500 hoặc503 theo ApiExceptionHandler, numeric envelope cùng status. Client nhận ApiError, giữ draft/selection, không cập nhật committed model hoặc tự retry POST. Mất kết nối khi server có thể đã commit là outcome UNKNOWN, khác DB rollback đã xác nhận: refetch DB trước thao tác tiếp; GAP001 không cho khẳng định exactly-once/replay. Với read, owner/query failure là lỗi kỹ thuật, không giả items[] hoặc canRequest=true.

## 10. Kiểm thử nghiệm thu dự kiến

Chưa chạy runtime. Dùng Postgre SQL thật kiểm khóa/unique/rollback, browser kiểm visibility/focus/epoch, fake SSE không gửi dữ liệu riêng tư thật.

| IMP | Trigger | Expected |
|---|---|---|
| IMP-01 | Cap 100 khi approval on | 409, không pending mới |
| IMP-02 | Pending join/rejected join | Pending 409, rejected cho xin ngay |
| IMP-03 | Guest quay lại login | Preview lại, không tự join |
| IMP-04 | Flag/role đổi sau preview | Recheck tại POST |
| IMP-05 | Former join | Full history, giữ rule mốc chưa chốt |
| IMP-06 | Guest hoặc current account BANNED | 401/403 trước write; system ADMIN không vượt account gate |
| IMP-07 | Chat tắt, system ADMIN vs Chat Admin thường | Chỉ system ADMIN qua cờ; membership/role vẫn kiểm |
| IMP-08 | Outsider hoặc former gọi command current | 404, không leak private content hoặc thay dữ liệu |
| IMP-09 | DB flush thất bại sau write đầu | Rollback mọi required writes, không SSE/popup trước commit |
| IMP-10 | HTTP/SSE/route response khác epoch | Không apply vào viewer/target mới; không tự replay mutation |

## 11. Điểm mở và quyết định review

| GAP nguồn | Nội dung giữ nguyên, chưa coi đã phê duyệt |
|---|---|
| GAP-SC-M16-001 | Chưa chốt lỗi giao/ghi, gửi lại/reconnect/replay, tin cùng thời điểm, nhiều thiết bị/sự kiện đảo, mất quyền/BANNED/cờ đổi khi stream đang mở; tạo nhóm nhiều người không hợp lệ chưa có cam kết nguyên tử. Không tự tạo retry/offline queue/transaction/khóa/message ID tie-break hoặc cho stale stream vượt quyền; giữ tức thời/không lùi/duy nhất mỗi cặp/100/ownership theo nghiệp vụ. Giữ hợp đồng thành công và nhánh từ chối đã chốt; xác định bảo đảm kỹ thuật/giao dịch và lỗi về phân tích/kỹ thuật, không tự thêm UI hoặc triển khai. |
| GAP-SC-M16-004 | Chưa chốt pending trùng giữa đề nghị và join, thêm trực tiếp khi còn pending, tài khoản đổi ban/vô hiệu hóa/Deleted lúc chờ, tie thời điểm FIFO, tạo đề nghị Member khi nhóm đã 100; duyệt tay đủ 100 khác bulk tắt duyệt. Không mở rộng một join pending thành mọi pending hoặc tự skip/tie-break/sửa trạng thái/nhả chỗ của tài khoản không ACTIVE. FR-M16-16.05 vẫn từ chối xin qua link khi 100; bulk dư rõ Đã từ chối. Giữ limit kiểm lúc vào, không duplicate membership, FIFO/các trạng thái đã rõ. Xử lý giao nhau/hàng chờ biên cần chốt, không tự tạo rút pending/cooldown. |
| GAP-SC-M16-005 | Chưa mô tả đầy đủ receipt/hiển thị avatar của tài khoản DEACTIVATED/DELETED trong danh sách đã xem, hoặc mốc khi cựu vào lại. M07 rõ bỏ mute riêng khi rời nhưng không nói reset mốc. Không khôi phục danh tính đã xóa, tự reset mốc/read-all hoặc thay số cuộc bằng số tin. Tin thu hồi vẫn là tin cuối/readstate có thật. Dùng M01/M 02 cho danh tính được cung cấp, một mốc không lùi; quy tắc hiển thị giao nhau cần review, không tự thiết kế. |
| GAP-SC-M16-006 | Nguồn chỉ đòi đích chuyển quyền là Member, không nêu thêm điều kiện trạng thái; chuyển cho Member đã không khôi phục được, nhóm 0 thành viên còn link, và chạy AUT đồng thời chuyển quyền cần làm rõ. Không tự cấm mọi Member BANNED/DEACTIVATED, xóa nhóm/link, bổ nhiệm người vào đầu tiên hoặc kế nhiệm Owner kiểu M11. Giữ tối đa 1 Admin, không tự chuyển, Member cũ còn dữ liệu; admission theo luồng thường và cổng hiện tại, giao nhau vòng đời cần nguồn quyết định. |

Các phương án kỹ thuật trong mục 5/6 chỉ là đề xuất để review phần bị ảnh hưởng; không tự bổ sung business state/exception vào nguồn hoặc tuyên bố đóng GAP. Phần đường chính/guard đã rõ vẫn có đủ method/DTO/query/call order ở trên.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG, kiểm 3 sequence có diễn giải authored 1..N và xem preview nền tối ngày 07/12/2026. Audit 63 liên kết, SHA-256 source và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa application compile/PostgreSQL/browser runtime; user review pending. Giữ điểm mở mục11, chưa tích hoàn tất.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M16.md` | c8ef96e52479806637b0eac334bbe57fa9fe4f73bdacc73913467960050f0671 |
| `docs/specs/us/US-M16.md` | 5648d0c18cefb6d308c9208ffa67621d5013e58b7ada3ef292dacdb785a4596a |
| `docs/specs/scenarios/M16/SC-M16.md` | cedf00717052448ec8806e42a41f6465017dc7b46a6232de38e6b71aa089112c |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `.agent-instructions/skills/designing-class-diagrams/SKILL.md` | 7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa |
| `.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md` | 663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c |
| `.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md` | b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f |
| `.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md` | 5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8 |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md` | c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1 |
| `.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md` | 56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6 |
| `docs/specs/design/DESIGN.md` | 44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2 |
| `docs/specs/design/screen-inventory.md` | 61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539 |
| `docs/specs/design/handoff/routes.md` | aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5 |
| `docs/specs/design/handoff/UI-KIT.md` | 3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071 |
| `source/frontend/src/features/chat/routes.tsx` | b9f51c719f35d2023cc0ec0109c6fc4caea7b32d4b5b6567934146ab63caff1b |
| `source/frontend/src/shared/sse.ts` | 61776e5bd0c0196f33031e094f00e056825faa4e7a8be8854bbba68718083c14 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java` | 68c368471669b534aaa9c6a5ca458068eb37124819a72f43473e5c4740426fb9 |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `.agents/.gpt/system_analysis/output/class-design/notification/chat-popup-and-badge/design.md` | 25d927059a606a91dfc41f972d47e464230bdde934ae2ae89fad4dcb996df4bb |
| `.agents/.gpt/system_analysis/output/class-design/notification/mute-conversation/design.md` | f1a8b7ca4a28eb8be1be6b77de40e4023065d681c4d01a16b5d68178fa0492d1 |
| `source/backend/src/main/java/vn/ishare/chat/entity/ChatJoinRequest.java` | fc65130ac372fc6aaed22848ab09dc33b6f3a8a135c70adbfd608674889a2d74 |
| `source/backend/src/main/java/vn/ishare/chat/entity/ChatMemberProposal.java` | def0d74aa27cba88d43796608fde7089038497632d88b2d3825769cd2eb6fc38 |
| `source/backend/src/main/java/vn/ishare/chat/entity/Conversation.java` | 39e765eaf552ba2315b92dedee2019941ac923adc9af577b09778572ca240974 |
| `source/backend/src/main/java/vn/ishare/chat/entity/ConversationMember.java` | 73921196d229e5b9aa2334138c1517be1409e1330fdd0311056240db8e74ab57 |
| `source/backend/src/main/java/vn/ishare/chat/entity/Message.java` | ffb6c14358c1f92b9c594296a6082b4974db76bbc6eeb5197febbb348c863fdd |
| `source/backend/src/main/java/vn/ishare/chat/enums/ChatRequestStatus.java` | ecc6b72c320192c871cbc371f6afedba302bedf8b7262c5402d8fb1253cf8a25 |
| `source/backend/src/main/java/vn/ishare/chat/enums/ChatRole.java` | a9df658385d1ae4db95f850b5f6cadf85111b7f172caabcec3851ed4321c78dc |
| `source/backend/src/main/java/vn/ishare/chat/enums/ConversationMemberStatus.java` | e35aa51ace8a66882231814a0cec337aeecd774676381b595a826e2568f8536f |
| `source/backend/src/main/java/vn/ishare/chat/enums/ConversationType.java` | 376fd1df8349b2a5207f65c6657aaa6f17941a0584be9c131e92b5b62792701b |
| `source/frontend/src/features/chat/pages/ChatInvitePage.tsx` | 4a910c2a9787a029d5dc8603b9fadee209781a710af59256a1459737ae26c511 |
| `source/frontend/src/features/chat/pages/ConversationPage.tsx` | 27e31c10097af7dec77fb81413f3cdb3869d1bb76e7ec910c67d6b2a4ec7e048 |
| `source/frontend/src/features/chat/pages/MessagesPage.tsx` | ed70e261b61f2a8811f04e13585585da5ed2a0bd8dc71936f19b36e8d74c0d69 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/analysis-design.md` | 0ac7ad730b4b3de2055b8b42ab675bfde48ede2d4d57638a32857bc81633782b |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/detail.md` | f478a2c15e1de97f66582494ac61d70077350930cc00f0f4454d242f2447fd2a |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/report.md` | bf64ad3a5ef31ce8b6c096bf4eac5dcc79b6ebc7dc72e3b2cde37459374d90e1 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/analysis-design.md` | b97c734888053742bcf6b4f9b62e8363a78950da61f8feffe41540cc293867c7 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/detail.md` | a8d830a2ab03691b004cec89af2acb6f76ad3ff72974b10f8683cdc30aa71cb7 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/report.md` | 493fb3cfee6ef02c430e4127d1ebe420faf29caacd960cea3095218530989e11 |
| `.agents/.gpt/system_analysis/output/class-design/chat/CONTRACTS.md` | 9561be43fd37be0627257cd9293f033c30531c177c0991cd4a990e682c2f66f2 |
