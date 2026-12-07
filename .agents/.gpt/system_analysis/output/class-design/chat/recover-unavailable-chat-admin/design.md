# Xử lý Admin nhóm chat không thể khôi phục — thiết kế phục vụ gen code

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
| User DELETED/ban-appeal deadline/result | in | recover current Chat Admin only |
| ChatAdminRecoveryJob theo ARCH | in | Own adminCandidates → owner eligibility |
| Approval OFF +release | out/sub | UC019/020 dùng chung policy flow |

## 3. Client: com position/state

Không client. AUT-M16-001 là system/lifecycle trigger, không cần người dùng bấm hoặc system ADMIN principal để bypass Chat flag. ARCH có ChatAdminRecoveryJob; job chỉ query bảng Chat rồi hỏi eligibility qua User/Administration owner service.

Client N/A: lifecycle/job entry theo ARCH, không tạo màn hình hay public endpoint.

## 4. Class server: interface/impl, repository, entity

```mermaid
classDiagram
    direction TB
    namespace Service {
      class ChatAdminRecoveryService {
        <<interface>>
        +recover(context,cid) RecoveryOutcome
      }
      class ChatAdminRecoveryServiceImpl {
        +recover(context,cid) RecoveryOutcome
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
        +setApproval(on) void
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
        +changeRole(role) void
      }
      class ChatJoinRequest {
        +id Long
        +status ChatRequestStatus
        +createdAt Instant
        +conversation Conversation
        +requester User
        +ChatJoinRequest(status,createdAt,conversation,requester)
      }
      class ChatMemberProposal {
        +id Long
        +status ChatRequestStatus
        +createdAt Instant
        +conversation Conversation
        +proposedUser User
        +proposer User
        +ChatMemberProposal(status,createdAt,conversation,proposedUser,proposer)
      }
    }
    namespace OwnerContracts {
      class ChatAdminRecoveryJob {
        +tick(now) void
      }
      class ChatAdminQueryService {
        +adminCandidates(cursor,limit) AdminIdPage
      }
      class ChatApprovalReleaseService {
        +releaseApproval(context) ReleaseSummary
      }
    }
    ChatAdminRecoveryServiceImpl ..|> ChatAdminRecoveryService
    ChatAdminRecoveryServiceImpl --> ConversationRepository
    ChatAdminRecoveryServiceImpl --> ConversationMemberRepository
    ChatAdminRecoveryServiceImpl --> ChatPendingRepository
    ChatAdminRecoveryJob --> ChatAdminQueryService
    ChatAdminRecoveryServiceImpl --> ChatApprovalReleaseService
    ConversationRepository --> Conversation
    ConversationMemberRepository --> ConversationMember
    Conversation "1" <-- "0..*" ConversationMember
    namespace WorkflowAndOwnerPorts {
      class ChatAdminRecoveryWorkflow {
        +recover(userId,cycle) RecoveryOutcome
      }
      class UserLifecycleService {
        +lockUser(userId) UserRef
      }
      class UserStateQueryService {
        +currentState(userId) UserState
      }
      class SanctionEligibilityService {
        +recoveryStatus(userId,cycle,now) RecoveryEligibility
      }
    }
    ChatAdminRecoveryJob --> ChatAdminRecoveryWorkflow
    ChatAdminRecoveryWorkflow --> UserLifecycleService
    ChatAdminRecoveryWorkflow --> UserStateQueryService
    ChatAdminRecoveryWorkflow --> SanctionEligibilityService
    ChatAdminRecoveryWorkflow --> ChatAdminRecoveryService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, DTO và query mapping

Không public HTTP. ChatAdminRecoveryWorkflow.recover(userId,cycle) là entry tầng workflow; ChatAdminRecoveryService.recover(context,cid) là owner write của Chat. RecoveryOutcome gồm conversationsChanged,approvalReleased,admitted,rejected. RecoveryContext trusted internal gồm adminUserId,cycle,eligibility,plannedUserIds; không nhận DTO public permanent=true.

Chat tầng5 chỉ phụ thuộc common/user theo ARCH. **Chat domain không gọi Administration hoặc User facade có dependency ngược lên Administration.** Workflow gọi UserLifecycleService/UserStateQueryService và SanctionEligibilityService của owner Administration, kết hợp eligibility rồi truyền context cho Chat. Đây là các owner ports đề xuất cần implement; User module không cần import Administration/Chat workflow.

Eligibility: account DELETED hoặc permanent ban đủ90×24h không appeal đúng hạn, hoặc appeal của ban đó đã rejected theo owner. DEACTIVATED trong cửa sổ14ngày, ban tạm, permanent ban còn hạn hoặc appeal pending vẫn recoverable. Các trạng thái đó không tự mất quyền ChatAdmin. Clock/cycle do owner kiểm, không lấy User.updatedAt hoặc client clock làm deadline.

Job theo ARCH chỉ page own ChatAdmin memberships; mỗi candidate hỏi workflow, không query User/ban/appeal tables. Khi eligibility thật dưới User lock, Chat khóa group/recheck current admin rồi demote, OFF nếu đangON và release chung. Membership của User không ACTIVE còn ở nhóm vẫn tính cap100; không xóa tin hoặc auto-promote. Nếu đãOFF không giả admission từ một lần toggle chưa xảy ra. Shared FIFO và các giao nhau GAP004/006 giữ nguyên.

## 6. Thực thi, transaction, failure và trade-off

Một required transaction mỗi conversation: workflow preplan User IDs → User locks/owner eligibility → Chat Conversation lock/currentAdmin recheck → domain role/approval/admission writes → commit. Preflight pending set thay đổi thì rollback/replan trước write, không lấy User write lock muộn. Failure rollback group, job lần sau recheck; group đã commit ở vòng trước không bị mô tả là rollback cùng mọi group khác.

ChatAdminRecoveryJob đã được ARCH nêu, đề xuất cadence cấu hình1phút +direct owner lifecycle callback để giảm trễ. Polling/downtime không chứng minh deadline được xử lý đúng giây; context/cycle phải được kiểm lại. Workflow dependencies không tạo Chat→Administration hoặc User→Administration cycle. Trade-off job scan own memberships giữ boundary và bắt time-based deadline nhưng có độ trễ; callback trực tiếp nhanh hơn nhưng không tự bắt hết trường hợp hết90ngày. Hai entry dùng cùng workflow và Chat owner write; không tạo cron quét bảng User mới.

## 7. Sequence client

N/A — system/lifecycle entry.

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant J as ChatAdminRecoveryJob
    participant Q as ChatAdminQueryService
    participant W as ChatAdminRecoveryWorkflow
    participant U as UserLifecycleService
    participant US as UserStateQueryService
    participant A as SanctionEligibilityService
    participant S as ChatAdminRecoveryService
    participant R as ConversationRepository
    participant MR as ConversationMemberRepository
    participant MB as ConversationMember
    participant CV as Conversation
    participant RL as ChatApprovalReleaseService
    J->>Q: adminCandidates(cursor,200)
    J->>W: recover(userId,cycle)
    W->>U: lockUser(userId)
    W->>US: currentState(userId)
    W->>A: recoveryStatus(userId,cycle,now)
    break recoverable or stale cycle
    W-->>J: no change
    end
    W->>S: recover(context,cid)
    S->>R: findByIdForUpdate(cid)
    S->>MR: findMembership(cid,userId)
    S->>MB: changeRole(MEMBER)
    opt approval was on
    S->>CV: setApproval(false)
    S->>RL: releaseApproval(context)
    end
    S-->>W: RecoveryOutcome
    W-->>J: committed RecoveryOutcome
```

[![Sequence — server-admin-recovery](diagrams/server-admin-recovery.svg)](diagrams/server-admin-recovery.svg)

<!-- sequence-steps:authored:start -->

1. Job đọc own ChatAdmin membership IDs theo batch, loop EOF. Không quét User/ban/appeal SQL.

2. Job và User/Appeal lifecycle gọi cùng workflow tầng điều phối; Chat domain không import Administration.

3. User owner khóa account trước Conversation; preplan các target User trong queue theo shared protocol trước khi gọi Chat domain.

4. User owner trả account state hiện tại trong transaction, không User SQL từ Chat.

5. Administration owner kiểm ban/khiếu nại đúng cycle/90×24h; workflow kết hợp với account DELETED. Không tạo dependency User→Administration hoặc Chat→Administration.

6. DEACTIVATED còn hạn, ban tạm, còn90ngày hoặc appeal pending giữ ChatAdmin/cài đặt.

7. Trusted RecoveryContext nội bộ gồm eligibility/cycle/adminId và preplanned lock context; không public client permanent=true.

8. Domain Chat khóa Conversation rồi recheck current admin đúng userId, candidate cũ không được demote người mới.

9. Load own managed membership, đã transfer thì no-op; status/role check trong cùng transaction.

10. Bỏ ChatAdmin, giữ membership/messages; không tự bổ nhiệm người khác.

11. Không chịu Chat feature flag, cùng required transaction.

12. Shared FIFO/admission với User locks đã preplan, không một thuật toán khác.

13. Actual group changes; required failure rollback role/approval/admission/requests.

14. Commit từng conversation sau required owner writes, không giả toàn bộ admin groups là một tx nếu loop nhiềugroup.

<!-- sequence-steps:authored:end -->

## 9. Trace mọi nhánh E và terminal

### AUT handoff



User/receipt identities đi qua Chat Access Service.batch Identities một lần cho tập ID trên trang; không N+1 User HTTP hoặc JOIN bảng users. Mapper escape plain text trên FE; nội dung recalled không nằm trong data/ARIA/title/event gốc.

### Failure path kỹ thuật cần nghiệm thu

Với mutation, nếu flush/required owner write lỗi sau entity transition thì toàn transaction rollback, callback SSE không chạy; HTTP500 hoặc503 theo ApiExceptionHandler, numeric envelope cùng status. Client nhận ApiError, giữ draft/selection, không cập nhật committed model hoặc tự retry POST. Mất kết nối khi server có thể đã commit là outcome UNKNOWN, khác DB rollback đã xác nhận: refetch DB trước thao tác tiếp; GAP001 không cho khẳng định exactly-once/replay. Với read, owner/query failure là lỗi kỹ thuật, không giả items[] hoặc canRequest=true.

## 10. Kiểm thử nghiệm thu dự kiến

Chưa chạy runtime. Dùng Postgre SQL thật kiểm khóa/unique/rollback, browser kiểm visibility/focus/epoch, fake SSE không gửi dữ liệu riêng tư thật.

| IMP | Trigger | Expected |
|---|---|---|
| IMP-01 | DELETED/per mb an appeal rejected | Demote, OFF, release FIFO |
| IMP-02 | Perban còn hạn hoặc appeal pending | No-op, giữ role/approval |
| IMP-03 | Flag Chat OFF | Recovery vẫn chạy |
| IMP-04 | Transfer trước job lock | Không demote new Admin từ snapshot cũ |
| IMP-05 | 98/5 queue | 2 admitted 3 rejected, không auto-successor |
| IMP-06 | DB failure | Rollback group atomic |
| IMP-07 | Cadence/downtime | Recheck cycle, không tuyên bố đúng giây |

## 11. Điểm mở và quyết định review

| GAP nguồn | Nội dung giữ nguyên, chưa coi đã phê duyệt |
|---|---|
| GAP-SC-M16-001 | Chưa chốt lỗi giao/ghi, gửi lại/reconnect/replay, tin cùng thời điểm, nhiều thiết bị/sự kiện đảo, mất quyền/BANNED/cờ đổi khi stream đang mở; tạo nhóm nhiều người không hợp lệ chưa có cam kết nguyên tử. Không tự tạo retry/offline queue/transaction/khóa/message ID tie-break hoặc cho stale stream vượt quyền; giữ tức thời/không lùi/duy nhất mỗi cặp/100/ownership theo nghiệp vụ. Giữ hợp đồng thành công và nhánh từ chối đã chốt; xác định bảo đảm kỹ thuật/giao dịch và lỗi về phân tích/kỹ thuật, không tự thêm UI hoặc triển khai. |
| GAP-SC-M16-004 | Chưa chốt pending trùng giữa đề nghị và join, thêm trực tiếp khi còn pending, tài khoản đổi ban/vô hiệu hóa/Deleted lúc chờ, tie thời điểm FIFO, tạo đề nghị Member khi nhóm đã 100; duyệt tay đủ 100 khác bulk tắt duyệt. Không mở rộng một join pending thành mọi pending hoặc tự skip/tie-break/sửa trạng thái/nhả chỗ của tài khoản không ACTIVE. FR-M16-16.05 vẫn từ chối xin qua link khi 100; bulk dư rõ Đã từ chối. Giữ limit kiểm lúc vào, không duplicate membership, FIFO/các trạng thái đã rõ. Xử lý giao nhau/hàng chờ biên cần chốt, không tự tạo rút pending/cooldown. |
| GAP-SC-M16-006 | Nguồn chỉ đòi đích chuyển quyền là Member, không nêu thêm điều kiện trạng thái; chuyển cho Member đã không khôi phục được, nhóm 0 thành viên còn link, và chạy AUT đồng thời chuyển quyền cần làm rõ. Không tự cấm mọi Member BANNED/DEACTIVATED, xóa nhóm/link, bổ nhiệm người vào đầu tiên hoặc kế nhiệm Owner kiểu M11. Giữ tối đa 1 Admin, không tự chuyển, Member cũ còn dữ liệu; admission theo luồng thường và cổng hiện tại, giao nhau vòng đời cần nguồn quyết định. |

Các phương án kỹ thuật trong mục 5/6 chỉ là đề xuất để review phần bị ảnh hưởng; không tự bổ sung business state/exception vào nguồn hoặc tuyên bố đóng GAP. Phần đường chính/guard đã rõ vẫn có đủ method/DTO/query/call order ở trên.

## 12. QA và snapshot nguồn

Đã render/check 2 Mermaid/SVG, kiểm 1 sequence có diễn giải authored 1..N và xem preview nền tối ngày 07/12/2026. Audit 47 liên kết, SHA-256 source và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa application compile/PostgreSQL/browser runtime; user review pending. Giữ điểm mở mục11, chưa tích hoàn tất.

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
