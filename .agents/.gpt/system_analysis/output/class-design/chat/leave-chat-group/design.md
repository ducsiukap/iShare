# Rời nhóm chat — thiết kế phục vụ gen code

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
- [Chat Join Request.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatJoinRequest.java)
- [Chat Member Proposal.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatMemberProposal.java)
- [Conversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Conversation.java)
- [ConversationMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ConversationMember.java)
- [Message.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Message.java)
- [Chat Request Status.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ChatRequestStatus.java)
- [ChatRole.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ChatRole.java)
- [ConversationMemberStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ConversationMemberStatus.java)
- [ConversationType.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ConversationType.java)
- [Chat Invite Page.tsx](../../../../../../../source/frontend/src/features/chat/pages/ChatInvitePage.tsx)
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
| Identity/group và cảnh báo | out | Header current membership, không quyền từ FE |
| Rời nhóm/Xác nhận/Hủy | sub | leave hoặc no write |
| 409 transfer required | out/sub | Mở transfer dialog, transfer và leave là command riêng |
| Former readOnly/cutoff | out | Giữ inbox/history cũ, không delete Group/link |

### SC-M16-015 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-012 | Chọn rời nhóm chat G-ABC. | D15 A Admin, B/C Member, B tự rời 21:00, trước tổng 3. | M2 | FR-M16-14.01, FR-M16-14.02, FR-M16-14.03, FR-M16-14.04, FR-M16-14.05, BR-M16-03, BR-M16-05, BR-M16-07, BR-M16-18, BR-M16-27, BR-M16-28, FR-M07-09.08 |
| M2 | SYSTEM | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm caller current. B là Member nên cho rời, ghi Đã rời/cutoff 21:00, giữ nhóm trong hộp thư B và quyền đọc tin trước cutoff. Nhóm còn 2 tiếp tục hoạt động, dữ liệu tin giữ lâu dài. Cung cấp M07 thay đổi tư cách để bỏ mute riêng nhóm, trả kết quả rời. B vào lại theo luồng thêm/link và công tắc hiện tại. | B Đã rời cutoff 21:00, tổng 3→2, chỉ lịch sử trước cutoff cho B. A/C vẫn hoạt động, B không còn gửi/quản lý, mute riêng bị bỏ. | END:SUCCESS | FR-M16-14.01, FR-M16-14.02, FR-M16-14.03, FR-M16-14.04, FR-M16-14.05, BR-M16-03, BR-M16-05, BR-M16-07, BR-M16-18, BR-M16-27, BR-M16-28, FR-M07-09.08, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28 |

## 3. Client: com position/state

Current Member confirm rời, cancel không write. ChatAdmin còn người khác nhận 409 reason CHAT_ADMIN_TRANSFER_REQUIRED → mở dialog chọn người nhận quyền, transfer là command riêng rồi người dùng yêu cầu leave lại; không gộp body successor Id làm implicittransfer. Last Admin được rời ngay. Ackđổi view thành readOnly, giữ inbox/history cũ, không xóa dữliệu local để giả xóa server.

```mermaid
classDiagram
    direction TB
    namespace View {
      class LeaveChatGroupDialog {
        +conversationId Long
        -confirmOpen boolean
        -model DepartureView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +leave(input) Promise~void~
      }
    }
    namespace API {
      class ChatApi {
        +leave(input) Promise~DepartureView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class DepartureView {
        +conversationId Long
        +userId Long
        +membershipStatus REMOVED_or_LEFT
        +leftAt Instant
      }
    }
    LeaveChatGroupDialog --> ChatApi
    ChatApi --> SharedApi
    LeaveChatGroupDialog --> DepartureView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboards đã đọc

- [SCR-M16-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--default--desktop--dark.dc.html): 16 controls; “”, “Tên nhóm chat”, “Thêm thành viên”, “Lấy link mời”, “Rời nhóm”.
- [SCR-M16-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--default--desktop.dc.html): 16 controls; “”, “Tên nhóm chat”, “Thêm thành viên”, “Lấy link mời”, “Rời nhóm”.
- [SCR-M16-04--invite-link--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--invite-link--desktop.dc.html): 15 controls; “”, “”, “Link mời”, “Sao chép”, “Xong”.
- [SCR-M16-04--leave-admin--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--leave-admin--desktop.dc.html): 15 controls; “”, “”, “Chọn người nhận quyền”, “Hủy”, “Chuyển quyền và rời nhóm”.
- [SCR-M16-04--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--owner--desktop.dc.html): 22 controls; “Xóa”, “Thêm thành viên”, “Lấy link mời”, “Chuyển quyền Admin nhóm chat”, “Rời nhóm”.
- [SCR-M16-04--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--pending--desktop.dc.html): 24 controls; “Xóa”, “Thêm thành viên”, “Lấy link mời”, “Chuyển quyền Admin nhóm chat”, “Rời nhóm”.
- [SCR-M16-04--transfer--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--transfer--desktop.dc.html): 15 controls; “”, “”, “Chọn người nhận quyền”, “Hủy”, “Chuyển quyền”.
- [SCR-M16-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-04--validation--desktop.dc.html): 16 controls; “”, “Tên nhóm chat”, “Thêm thành viên”, “Lấy link mời”, “Rời nhóm”.

## 4. Class server: interface/impl, repository, entity

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class ConversationController {
        +leave(path,body,principal) DepartureView
      }
    }
    namespace Service {
      class ConversationService {
        <<interface>>
        +leave(actor,input) DepartureView
      }
      class ConversationServiceImpl {
        +leave(actor,input) DepartureView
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
        +depart(status,now) void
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
        +leave(principal,input) DepartureView
      }
      class MuteService {
        +clearForDeparture(uid,cid) void
        +batchMuted(uid,cids) MutedMap
      }
    }
    ConversationServiceImpl ..|> ConversationService
    ConversationServiceImpl --> ConversationRepository
    ConversationServiceImpl --> ConversationMemberRepository
    ConversationController --> ChatWorkflowService
    ChatWorkflowService --> ConversationService
    ChatWorkflowService --> ChatAccessService
    ConversationRepository --> Conversation
    ConversationMemberRepository --> ConversationMember
    Conversation "1" <-- "0..*" ConversationMember
    namespace DTO {
      class DepartureView {
        +conversationId Long
        +userId Long
        +membershipStatus REMOVED_or_LEFT
        +leftAt Instant
      }
      class ChatViewMapper {
        +map(outcome,viewer) DepartureView
      }
    }
    ChatWorkflowService --> ChatViewMapper
    ChatWorkflowService --> MuteService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, DTO và query mapping

POST 200 DepartureView(status LEFT,server leftAt). Current GROUPmember; ChatAdmin currentCount>1→409 data.reason=CHAT_ADMIN_TRANSFER_REQUIRED, **no writes**; currentCount=1 allowed →0, không auto-delete Group/link/messages hoặc auto-promote first join. LEFT khác REMOVED. Required clearForDeparture ownuid/cid, globalmute giữ nguyên. Group<3 vẫn hoạt động; former read cutoff<leftAt. Nhóm 0 link và rejoin admin role chưa chốt GAP006, không tự xử lý như Group M11.

## 6. Thực thi, transaction, failure và trade-off

User actor lock→Conversation lock→current member/count→admin transfer guard trước write→member.depart(LEFT,now)→Mute owner required cleanup→commit. Marker giữgốc, receipt former/rejoin giữ GAP003/005. Không implicit Unreadreset/seen-all. Trade-off giữ membership bền cho former view thay DELETE giúp phân tách quyền đọc/gửi nhưng mọi projection phải scope cutoff; chỉ disable composer FE không bảo mật. Failure mute rollback leave, không event cựu trước thời commit.

Required transaction, khóa, envelope, current access, safe projection và side effects phải tuân [contract chung](../CONTRACTS.md), không copy framework/error schema từ report cũ.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as LeaveChatGroupDialog
    participant A as ChatApi
    participant H as SharedApi
    participant S as Server
    U->>P: open boundary
    P->>P: initialize generation and viewerEpoch
    alt Rời nhóm chat
    U->>P: leave(input)
    P->>A: leave(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/conversations/{id}/leave
    S-->>H: DepartureView or numeric rejection
    break rejected or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    H-->>A: validated envelope data
    A-->>P: DepartureView
    end
    P->>P: render result and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở đúng route/dialog của luồng; tạo state theo target hiện tại, chưa submit mutation.

2. Chụp cid/target/epoch, hủy hoặc bỏ response cũ khi đổi route/account; draft không bị reset bởi query stale.

3. Control “Rời nhóm chat” nhận No Body; điều kiện visible/pending trong mục 2/3, không tin quyền FE thay backend.

4. Single-flight mutation theo target, read/loadmore giữ cursor đúng generation; không tự retry write unknown.

5. Chọn HTTP/body theo mục 5, credential từ shared auth, không body actor Id.

6. Chỉ một Server ở HTTP boundary; controllers/services/repositories ở sequence server.

7. Success write sau commit; numeric status/data.errors/data.reason theo contract, không ProblemDetail.

8. 401 cần signin,403 clear quyền mất,404 không lộ cuộc riêng,409 refetch,503 cờ/lỗi kỹ thuật theo response; không mọi endpoint đều có mọi mã.

9. Giữ draft và thông báo lỗi tại control; không success giả, không gửi lại mutation tự động khi cờ bật.

10. Map typed projection, không JPA entity/private content đã thu hồi.

11. Apply đúng viewerEpoch/generation/target; invalidate keys và continuation cụ thể mục 6.

12. Escape plain text, aria-live pending/error, trả focus control mở dialog; các mutation khác là yêu cầu độc lập.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as ConversationController
    participant W as ChatWorkflowService
    participant A as ChatAccessService
    participant S as ConversationService
    participant R as ConversationRepository
    participant MB as ConversationMember
    participant MR as ConversationMemberRepository
    participant MT as MuteService
    participant MP as ChatViewMapper
    C->>W: leave(principal,input)
    W->>A: requireActor(principal,action)
    break access rejected
    A-->>W: numeric 401 403 or 503
    W-->>C: typed access rejection
    end
    W->>S: leave(actor,input)
    S->>A: lockUsersOrdered(actorIds)
    S->>R: findByIdForUpdate(cid)
    S->>MR: currentCount(cid)
    break ChatAdmin with others
    S-->>W: 409 transfer required
    end
    S->>MB: depart(LEFT,now)
    S-->>W: DepartureOutcome
    W->>MT: clearForDeparture(uid,cid)
    W->>MP: map(outcome,viewer)
    MP-->>W: DepartureView
    W-->>C: committed DepartureView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller parse đúng HTTP/path/body; workflow là transaction entry, actor không lấy từ body.

2. Kiểm current session/account/cờ theo contract; lệnh sau preview/loadmore vẫn kiểm lại.

3. Dừng trước domain write; FE giữ/clear đúng dữ liệu theo status, không tạo success giả.

4. HTTP code số khớp envelope; không ProblemDetail.

5. Gọi domain service cùng required transaction hoặc read snapshot; các preplan/lock ở mục 6 được thực hiện trước row writes.

6. User trước Conversation.

7. Current role/count snapshotserialized.

8. Count mọi active membership, không account ACTIVE only.

9. Không mutation, FE handoff transfer dialog.

10. Giữrow/marker, cutoff strict.

11. Membership chưa commit.

12. Required Notification cleanup cùng transaction.

13. Mapper dựng DTO từ kết quả owner và safe fields; không trả JPA entity hoặc nội dung recalled.

14. Projection đúng field schema mục 5, conditional fields theo membership.

15. Write chỉ ack sau commit; query không giả ghi mốc hoặc tạo quan hệ khi chỉ preview.

<!-- sequence-steps:authored:end -->

## 9. Trace mọi nhánh E và terminal

### SC-M16-015 — guard → HTTP → writes/UI

| E | Guard nguồn | HTTP đề xuất | Hiệu ứng/continuation nguồn phải giữ |
|---|---|---|---|
| E1 | Tài khoản người yêu cầu đang BANNED khi thao tác. | 403 | E1.1: UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. → END:REJECTED |
| E2 | Cờ Chat Tắt, người yêu cầu không ADMIN hệ thống, kể cả Admin nhóm chat. | 503 | E2.1: UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. → END:REJECTED |
| E3 | ACT-013 — A Admin nhóm chat muốn rời khi còn B/C và chưa chuyển quyền. | 409 | E3.1: Chọn rời G-ABC. A còn Admin, nhóm 3 người. → E3.2<br/>E3.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Từ chối rời vì còn thành viên khác và chưa chuyển quyền. Trả kết quả chưa rời. A có thể chủ động yêu cầu chức năng chuyển quyền SC-M16-014, sau thành Member thì yêu cầu rời theo đường chính ở lần sau. A còn Admin/current, tổng 3 và công tắc giữ nguyên. Không tự chuyển quyền trong thao tác rời. → END:REJECTED |
| E4 | ACT-013 — A là Admin và thành viên cuối cùng. | 200 | E4.1: Chọn rời nhóm chỉ còn mình. D15-last tổng 1, A Admin cuối, cutoff 21:00. → E4.2<br/>E4.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Cho rời không cần chuyển quyền, ghi Đã rời/cutoff, giữ hộp thư và lịch sử trước cutoff. Cung cấp M07 thay đổi tư cách, trả kết quả. Nhóm không còn người gửi được tin. Vòng đời link/nhóm 0 người giữ GAP-SC-M16-006. Tổng 1→0, A thành cựu, không tự xóa tin hoặc bổ nhiệm Admin mới. → END:SUCCESS |
| E5 | ACT-001 — Guest yêu cầu chức năng từ đầu khi cờ Bật. | 401 | E5.1: Chọn rời nhóm chat G-ABC. Không có phiên đăng nhập, dữ liệu đích như đường chính. → E5.2<br/>E5.2: Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. → END:REJECTED |
| E6 | ACT-007 — ADMIN hệ thống ACTIVE, đã đủ membership/vai trò nhóm/sở hữu/giới hạn như đường chính, cờ Tắt. | 200 | E6.1: Chọn rời nhóm chat G-ABC. D15 A Admin, B/C Member, B tự rời 21:00, trước tổng 3. Đường V này tài khoản khởi tạo là ADMIN hệ thống, có đủ tư cách cuộc/nhóm theo đường chính, cờ Tắt. → E6.2<br/>E6.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm caller current. B là Member nên cho rời, ghi Đã rời/cutoff 21:00, giữ nhóm trong hộp thư B và quyền đọc tin trước cutoff. Nhóm còn 2 tiếp tục hoạt động, dữ liệu tin giữ lâu dài. Cung cấp M07 thay đổi tư cách để bỏ mute riêng nhóm, trả kết quả rời. B vào lại theo luồng thêm/link và công tắc hiện tại. B Đã rời cutoff 21:00, tổng 3→2, chỉ lịch sử trước cutoff cho B. A/C vẫn hoạt động, B không còn gửi/quản lý, mute riêng bị bỏ. → END:SUCCESS |
| E7 | ACT-002 — Người dùng ngoài cuộc, chưa từng là thành viên nhóm. | 404 | E7.1: Chọn rời nhóm chat G-ABC. Cờ Bật, phiên hợp lệ nhưng thiếu vai trò thành viên hiện tại. → E7.2<br/>E7.2: UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. → END:REJECTED |
| E8 | ACT-014 — Cựu đã rời hoặc bị xóa yêu cầu thao tác cần tư cách current. | 404 | E8.1: Chọn rời nhóm chat G-ABC. Có cutoff rời, chưa gia nhập lại, cờ Bật. → E8.2<br/>E8.2: Từ chối thao tác cần current membership. Cựu chỉ đọc lịch sử trước cutoff theo SC-M16-003/E13, vào lại qua SC-M16-007 hoặc SC-M16-009. Nhóm/hộp thư/lịch sử trước cutoff của cựu được giữ, không có thay đổi từ thao tác trái quyền. → END:REJECTED |

### Terminal nguồn SC-M16-015

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm caller current. B là Member nên cho rời, ghi Đã rời/cutoff 21:00, giữ nhóm trong hộp thư B và quyền đọc tin trước cutoff. Nhóm còn 2 tiếp tục hoạt động, dữ liệu tin giữ lâu dài. Cung cấp M07 thay đổi tư cách để bỏ mute riêng nhóm, trả kết quả rời. B vào lại theo luồng thêm/link và công tắc hiện tại. Dữ liệu kết quả theo bước: B Đã rời cutoff 21:00, tổng 3→2, chỉ lịch sử trước cutoff cho B. A/C vẫn hoạt động, B không còn gửi/quản lý, mute riêng bị bỏ. |
| E1.1 | REJECTED | UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Dữ liệu kết quả theo bước: Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. |
| E2.1 | REJECTED | UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Dữ liệu kết quả theo bước: Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. |
| E3.2 | REJECTED | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Từ chối rời vì còn thành viên khác và chưa chuyển quyền. Trả kết quả chưa rời. A có thể chủ động yêu cầu chức năng chuyển quyền SC-M16-014, sau thành Member thì yêu cầu rời theo đường chính ở lần sau. Dữ liệu kết quả theo bước: A còn Admin/current, tổng 3 và công tắc giữ nguyên. Không tự chuyển quyền trong thao tác rời. |
| E4.2 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Cho rời không cần chuyển quyền, ghi Đã rời/cutoff, giữ hộp thư và lịch sử trước cutoff. Cung cấp M07 thay đổi tư cách, trả kết quả. Nhóm không còn người gửi được tin. Vòng đời link/nhóm 0 người giữ GAP-SC-M16-006. Dữ liệu kết quả theo bước: Tổng 1→0, A thành cựu, không tự xóa tin hoặc bổ nhiệm Admin mới. |
| E5.2 | REJECTED | Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Dữ liệu kết quả theo bước: Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. |
| E6.2 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm caller current. B là Member nên cho rời, ghi Đã rời/cutoff 21:00, giữ nhóm trong hộp thư B và quyền đọc tin trước cutoff. Nhóm còn 2 tiếp tục hoạt động, dữ liệu tin giữ lâu dài. Cung cấp M07 thay đổi tư cách để bỏ mute riêng nhóm, trả kết quả rời. B vào lại theo luồng thêm/link và công tắc hiện tại. Dữ liệu kết quả theo bước: B Đã rời cutoff 21:00, tổng 3→2, chỉ lịch sử trước cutoff cho B. A/C vẫn hoạt động, B không còn gửi/quản lý, mute riêng bị bỏ. |
| E7.2 | REJECTED | UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Dữ liệu kết quả theo bước: Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. |
| E8.2 | REJECTED | Từ chối thao tác cần current membership. Cựu chỉ đọc lịch sử trước cutoff theo SC-M16-003/E13, vào lại qua SC-M16-007 hoặc SC-M16-009. Dữ liệu kết quả theo bước: Nhóm/hộp thư/lịch sử trước cutoff của cựu được giữ, không có thay đổi từ thao tác trái quyền. |

User/receipt identities đi qua ChatAccessService.batchIdentities một lần cho tập ID trên trang; không N+1 User HTTP hoặc JOIN bảng users. Mapper escape plain text trên FE; nội dung recalled không nằm trong data/ARIA/title/event gốc.

### Failure path kỹ thuật cần nghiệm thu

Với mutation, nếu flush/required owner write lỗi sau entity transition thì toàn transaction rollback, callback SSE không chạy; HTTP500 hoặc503 theo ApiExceptionHandler, numeric envelope cùng status. Client nhận ApiError, giữ draft/selection, không cập nhật committed model hoặc tự retry POST. Mất kết nối khi server có thể đã commit là outcome UNKNOWN, khác DB rollback đã xác nhận: refetch DB trước thao tác tiếp; GAP001 không cho khẳng định exactly-once/replay. Với read, owner/query failure là lỗi kỹ thuật, không giả items[] hoặc canRequest=true.

## 10. Kiểm thử nghiệm thu dự kiến

Chưa chạy runtime. Dùng Postgre SQL thật kiểm khóa/unique/rollback, browser kiểm visibility/focus/epoch, fake SSE không gửi dữ liệu riêng tư thật.

| IMP | Trigger | Expected |
|---|---|---|
| IMP-01 | Admin 3 members leave | 409 no write rồi transfer+leave riêng |
| IMP-02 | Admin last member | 1→0, không delete group/link |
| IMP-03 | Member leave 3→2 | Allowed, formerhistorypreserved |
| IMP-04 | Marker/mute | Giữ marker, bỏper-mute, global unchanged |
| IMP-05 | Guest hoặc current account BANNED | 401/403 trước write; system ADMIN không vượt account gate |
| IMP-06 | Chat tắt, system ADMIN vs ChatAdmin thường | Chỉ system ADMIN qua cờ; membership/role vẫn kiểm |
| IMP-07 | Outsider hoặc former gọi command current | 404, không leak private content hoặc thay dữ liệu |
| IMP-08 | DB flush thất bại sau write đầu | Rollback mọi required writes, không SSE/popup trước commit |
| IMP-09 | HTTP/SSE/route response khác epoch | Không apply vào viewer/target mới; không tự replay mutation |

## 11. Điểm mở và quyết định review

| GAP nguồn | Nội dung giữ nguyên, chưa coi đã phê duyệt |
|---|---|
| GAP-SC-M16-001 | Chưa chốt lỗi giao/ghi, gửi lại/reconnect/replay, tin cùng thời điểm, nhiều thiết bị/sự kiện đảo, mất quyền/BANNED/cờ đổi khi stream đang mở; tạo nhóm nhiều người không hợp lệ chưa có cam kết nguyên tử. Không tự tạo retry/offline queue/transaction/khóa/message ID tie-break hoặc cho stale stream vượt quyền; giữ tức thời/không lùi/duy nhất mỗi cặp/100/ownership theo nghiệp vụ. Giữ hợp đồng thành công và nhánh từ chối đã chốt; xác định bảo đảm kỹ thuật/giao dịch và lỗi về phân tích/kỹ thuật, không tự thêm UI hoặc triển khai. |
| GAP-SC-M16-003 | Cựu chỉ đọc tới cutoff nhưng nguồn chưa quy định rõ cập nhật mốc khi họ đọc lại và cách hiển thị receipt khi tin mới nhất toàn cuộc nằm sau cutoff; danh sách người xem sau khi rời cũng chưa rõ. Không ghi mốc cựu tới tin toàn cuộc chưa được thấy, không lộ tin/avatar/hoạt động sau cutoff hoặc tự đổi định nghĩa tin mới nhất sang tin cuối cựu được thấy cho receipt. UC003 gọi UC006 cho current; cựu giữ lịch sử và unread trong phạm vi thấy được. Quy tắc mốc/receipt cho cựu cần làm rõ với M07, không tuyên bố đã chốt thuật toán. |
| GAP-SC-M16-005 | Chưa mô tả đầy đủ receipt/hiển thị avatar của tài khoản DEACTIVATED/DELETED trong danh sách đã xem, hoặc mốc khi cựu vào lại. M07 rõ bỏ mute riêng khi rời nhưng không nói reset mốc. Không khôi phục danh tính đã xóa, tự reset mốc/read-all hoặc thay số cuộc bằng số tin. Tin thu hồi vẫn là tin cuối/readstate có thật. Dùng M01/M 02 cho danh tính được cung cấp, một mốc không lùi; quy tắc hiển thị giao nhau cần review, không tự thiết kế. |
| GAP-SC-M16-006 | Nguồn chỉ đòi đích chuyển quyền là Member, không nêu thêm điều kiện trạng thái; chuyển cho Member đã không khôi phục được, nhóm 0 thành viên còn link, và chạy AUT đồng thời chuyển quyền cần làm rõ. Không tự cấm mọi Member BANNED/DEACTIVATED, xóa nhóm/link, bổ nhiệm người vào đầu tiên hoặc kế nhiệm Owner kiểu M11. Giữ tối đa 1 Admin, không tự chuyển, Member cũ còn dữ liệu; admission theo luồng thường và cổng hiện tại, giao nhau vòng đời cần nguồn quyết định. |

Các phương án kỹ thuật trong mục 5/6 chỉ là đề xuất để review phần bị ảnh hưởng; không tự bổ sung business state/exception vào nguồn hoặc tuyên bố đóng GAP. Phần đường chính/guard đã rõ vẫn có đủ method/DTO/query/call order ở trên.

## 12. QA và snapshot nguồn

Đã render/check 4 Mermaid/SVG, kiểm 2 sequence có diễn giải authored 1..N và xem preview nền tối ngày 07/12/2026. Audit 60 liên kết, SHA-256 source và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa application compile/PostgreSQL/browser runtime; user review pending. Giữ điểm mở mục11, chưa tích hoàn tất.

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
