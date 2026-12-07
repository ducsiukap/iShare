# Vô hiệu hóa tài khoản của chính mình — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026, revision2. Owner `user` / Thành viên1. Một `design.md` cuối cùng và SVG liền kề, theo phạm vi bạn đã yêu cầu; không tạo ba bản analysis/detail/report. Chữ ký mới dưới đây là **đề xuất để triển khai**, không phải source đã chạy.

<!-- user-flow:deactivate-account revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Một hành trình SC-M01-022/UC-M01-009: chủ tài khoản ACTIVE chọn Vô hiệu hóa trực tiếp tại /settings hoặc từ gate từ chối chính sách mới, hệ thống chuyển DEACTIVATED, thu hồi mọi phiên, bắt đầu14×24giờ, áp cách hiển thị lifecycle và xử lý kế nhiệm nhóm. Hai entry point dùng chung command; E1–E4 là nhánh trong hành trình, không tách thành bốn chức năng khác. Không có password/OTP/dialog xác nhận hoặc endpoint xóa trực tiếp.

Nguồn đã đối chiếu: FR-M01 v1.10, FR-M11 v1.3, FR-M07 v1.5 đã chốt; US-M01 skill2.3 chờ duyệt và SC-M01 skill1.5 đang soạn giữ nguyên trạng thái. FR-M02 chỉ là ngữ cảnh hồ sơ. ARCH-001 v0.11, ADR-001/002/003 và PLAN-002 quyết định module code: workflow phối hợp user/group/notification bằng service trực tiếp; không repository xuyên owner, không broker/outbox/@Async. Chưa phê duyệt nguồn hoặc tự đóng quyết định DR-GROUP. Không triển khai application code trong lượt này.

- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java)
- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [DB-M01.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-M01.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java)
- [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java)
- [ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java)
- [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts)
- [api.ts](../../../../../../../source/frontend/src/shared/api.ts)
- [design.md](../login-and-access/design.md)
- [design.md](../logout/design.md)
- [SCR-M01-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop--dark.dc.html)
- [SCR-M01-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop.dc.html)
- [SCR-M01-07--google--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--google--desktop.dc.html)
- [SCR-M01-07--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--mod--desktop.dc.html)
- [SCR-M01-07--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation--desktop.dc.html)
- [SCR-M01-07--validation-new--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation-new--desktop.dc.html)
- [SCR-M01-07--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--warned--desktop.dc.html)
- [SCR-M01-10--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-10--default--desktop--dark.dc.html)
- [SCR-M01-10--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-10--default--desktop.dc.html)

- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java)
- [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)

## 2. SC → boundary → control → operation → owner

| SC / boundary | Control, in/out/sub | Operation / owner / kết quả |
|---|---|---|
| M1, SettingsPage SCR-M01-07 | Cảnh báo mọi phiên kết thúc và14ngày, out | Nội dung tĩnh từ handoff; trạng thái/role hiện hành dùng bootstrap login, không thêm GET chỉ để hiện nút |
| M1, SettingsPage | Vô hiệu hóa tài khoản, sub | DeactivateAccountAction.onDeactivate():Promise<void> → UserApi.deactivateSelf():Promise<DeactivatedView> |
| M1, PolicyUpdateGate SCR-M01-10 | Vô hiệu hóa khi không đồng ý, sub | Cùng action, gọi command authenticated nhưng bypass **consent-only** gate; không ghi consent mới |
| M2, user owner | Principal verified, in ẩn | AccountService.deactivateSelf(actor):DeactivationContext; lock User→Session, kiểm ACTIVE/role/maintenance rồi User.deactivate(now) |
| M2 + FR-M11-11 | Owner membership, in ẩn | GroupAccountLifecycleService.onDeactivated(userId,now):SuccessionPlan; group owner khóa và cập nhật nhóm/membership |
| M2 + FR-M11-11.07 | Owner mới, out | NotificationService.ownerTransferred(plan,now):List<NotificationReceipt>, cùng transaction |
| M2 thành công | Guest UI, out | Commit rồi cleanup đúng epoch và route guest; deadline lấy server, không tính bằng đồng hồ FE |
| E1–E4 | Error InlineAlert, out | 403 nhắm người khác/BANNED,401 guest/sid hết hiệu lực,503 maintenance non-ADMIN; không ghi |

Liên kết Đăng xuất/Đọc chính sách/Đồng ý tại gate thuộc các flow tương ứng, không được gọi như bước bắt buộc của deactivate. Đổi mật khẩu/mức cảnh cáo/từ chức tại SettingsPage giữ ownership của flow khác. System role MODERATOR/ADMIN không tạo quyền deactivate người khác, không tự chuyển về USER khi deactivate; source không quy định bắt từ chức trước hoặc bảo vệ riêng root cho command này.

## 3. Client, UI state và source thực tế

Đã đọc9artboard được dẫn:7variant Settings gồm Google/Mod/warned/validation/dark và2variant gate sáng/tối. Nút settings dùng Button danger; gate dùng nút phụ/ghost. Nhãn “Vô hiệu hóa tài khoản”; không chèn modal hoặc ô xác nhận mới. Dùng Text/SectionCard/InlineAlert/Button từ UI-KIT; trạng thái pending/network/error là thiết kế kỹ thuật. Các validation password trong artboard thuộc change-password, không biến thành field của deactivate.

| Concrete owner / state | Init / nguồn | Update / consumer |
|---|---|---|
| SettingsPage | Page hiện có nhưng placeholder; bootstrap SessionUser/AccessView | Compose DeactivateAccountAction(entry=SETTINGS) ở mục vô hiệu hóa; không tự đổi User.status FE |
| PolicyUpdateGate (proposed component) | Gate từ flow accept-policy-update, không route /policy riêng mới | Compose cùng action(entry=POLICY_REFUSAL); cho thoát khi consent pending |
| DeactivateAccountAction.pending:boolean | false | Single-flight disable nút trong request; finally chỉ update component/request còn sống |
| requestEpoch:number, requestId:number, entry:DeactivateEntry | Snapshot auth generation lúc click, local counter, prop từ parent | Bỏ response lỗi/success cũ khi auth đã đổi; entry chỉ cho UI, không gửi làm quyền |
| view:DeactivatedView|null, error:CommandError|null | null | 200 mới giữ receipt tạm cho thông báo; no optimistic guest khi chưa biết commit |
| AuthStore/private-cache/history/SSE | Hợp đồng logout, cả access/refresh localStorage theo ADR Q14 | clearIfEpoch trả cleared/failed/superseded; cleanup cache/memory có try/catch riêng, không clear tài khoản khác |

Không cần input userId/sid/status/device/password. Access token lấy từ snapshot auth qua SharedApi, không user-editable hidden field. Backend xác minh chữ ký và kiểm row session; role/status trong JWT không đủ làm authority. SharedApi hiện còn ProblemDetail/stringcode/cookie-memory cũ: phải chuyển sang envelope numeric và localStorage contract trước nối page. SecurityConfig chỉ bootstrap, chưa có JWT/account/session gate; không báo các endpoint/port này đã hoạt động.

```mermaid
classDiagram
    direction TB
    namespace View {
      class SettingsPage {
        +deactivateAction DeactivateAccountAction
      }
      class PolicyUpdateGate {
        +deactivateAction DeactivateAccountAction
      }
      class DeactivateAccountAction {
        +deactivateButton Button
        +errorAlert InlineAlert
        -entry DeactivateEntry
        -pending boolean
        -requestEpoch number
        -requestId number
        -view DeactivatedView
        -error CommandError
        +onDeactivate() Promise~void~
      }
    }
    namespace API {
      class UserApi {
        +deactivateSelf() Promise~DeactivatedView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace State {
      class DeactivatedView {
        +status DEACTIVATED
        +reactivationEndsAt string
      }
      class AuthStore {
        +clearIfEpoch(epoch) LocalCleanupState
      }
      class GuestRouter {
        +replaceGuestIfCurrent(epoch) void
      }
    }
    SettingsPage --> DeactivateAccountAction
    PolicyUpdateGate --> DeactivateAccountAction
    DeactivateAccountAction --> UserApi
    UserApi --> SharedApi
    DeactivateAccountAction --> DeactivatedView
    DeactivateAccountAction --> AuthStore
    DeactivateAccountAction --> GuestRouter
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

## 4. Server: lớp tĩnh, entity và truy xuất dữ liệu

### Hợp đồng owner và transaction

Tất cả method nghiệp vụ trong bảng là đề xuất mới. `AccountWorkflowServiceImpl` là coordinator ngoài write transaction, inject TransactionTemplate; callback phối hợp owner service MANDATORY cùng tx. Chỉ trả DeactivatedView sau commit thành công. Không dùng @Transactional tự gọi method trong cùng instance hoặc REQUIRES_NEW cho notification để giả atomicity.

| Package / declaring → implementing class | Chữ ký đề xuất | Trách nhiệm |
|---|---|---|
| workflow.controller.AccountWorkflowController | deactivateSelf(CurrentUser):ApiResponse<DeactivatedView> | Verified actor từ security; strict transport shape, không đọc repo |
| workflow.service.AccountWorkflowService → Impl | deactivateSelf(actor:CurrentUser):DeactivatedView | TransactionTemplate callback, map immutable result, SSE/push sau commit |
| user.service.interfaces.AccountService → impl.AccountServiceImpl | deactivateSelf(actor:CurrentUser):DeactivationContext | Lock User rồi sid, kiểm authority hiện hành, lấy Clock sau lock, mutate User |
| user.service.interfaces.SessionService → impl.SessionServiceImpl | requireUsable(actor:CurrentUser,now:Instant):void; revokeAll(userId:long):List<Long> | Query/verify owner+sid+access expiry dưới User lock, xóa tất cả session và trả snapshot sid |
| administration owner SystemConfigurationService | currentAdmissionPolicy():AdmissionPolicy | Maintenance snapshot/current setting qua service owner, không AdministrationRepository trong workflow/user |
| group.service.interfaces.GroupAccountLifecycleService → impl | onDeactivated(userId:long,now:Instant):SuccessionPlan | Không gate Group-on/locked như user action; kế nhiệm là system operation bắt buộc |
| notification.service.interfaces.NotificationService → impl | ownerTransferred(plan:SuccessionPlan,now:Instant):List<NotificationReceipt> | Chỉ tạo notice cho transfer thực sự, không mail/notice cho actor deactivate |
| user/common session-aware adapter SessionStreamCloser | closeSessions(userId:long,sids:List<Long>):void | Chỉ đóng sid đã revoke, kể cả stream mở muộn cũng phải kiểm sid DB |
| notification owner NotificationPushService | pushCommitted(receipts:List<NotificationReceipt>):void | Scalar payload qua SSE sau commit, lỗi transport không rollback DB |

`CurrentUser(userId:long,sid:long,...)` là principal đã verified, không request DTO tự bind. `DeactivationContext(userId:long,deactivatedAt:Instant)` không mang entity qua HTTP. `SuccessionPlan(transfers:List<OwnershipTransfer>,softDeletedGroupIds:List<Long>)`; `OwnershipTransfer(groupRef:Group,recipientRef:User,previousOwnerId:long,newOwnerId:long)` là context managed **chỉ tồn tại trong callback tx**, reference phục vụ FK theo ADR Q07, không cho notification tự query Group/User repository. Receipt scalar gồm notificationId,recipientId,eventType,groupId,occurredAt. `DeactivationCommitted(view,userId,oldSids,receipts)` immutable, không chứa User/Group managed, rời callback sau commit.

### Query / lock / persistence

| Repository / chữ ký đề xuất | Predicate và kết quả |
|---|---|
| UserRepository.findByIdForUpdate(id):Optional<User> | Lock row User từ principal; không load User trước rồi dùng persistence context stale để recheck |
| LoginSessionRepository.findByIdAndUserId(sid,userId):Optional<LoginSession> | Sau User lock, kiểm tồn tại/ownership/accessExpiresAt; actor không được chọn sid bằng body |
| LoginSessionRepository.findAllByUserIdOrderById(userId):List<LoginSession>; deleteAll(rows):void | Snapshot tất cả id, delete managed rows; giữ inverse collection nhất quán, không bulk DELETE rồi dùng collection stale |
| GroupMemberRepository.findOwnedGroupIds(userId):List<Long> | Query `user.id=userId AND role=OWNER`, groupId tăng dần; chỉ group owner gọi |
| GroupRepository.findByIdForUpdate(groupId):Optional<Group> | Khóa mỗi Group trước membership; recheck isDeleted và current OWNER, không sửa creator thành successor |
| GroupMemberRepository.findAllByGroupIdOrderById(groupId):List<GroupMember> | Read managed members dưới Group lock; mọi join/leave/promote/transfer phải dùng cùng Group lock, không chỉ luồng deactivate |
| NotificationRepository.save(notification):Notification | Owner notification INSERT, receipt map scalar từ entity đã có id; lỗi propagate rollback toàn callback |

Lock thứ tự của flow: actor User → actor session → Group theo id tăng → membership theo id. Không khóa thêm User ứng viên sau Group. Eligibility status nếu cần phải qua user owner và còn DR-GROUP, không tự thêm join SQL đọc account data trong group repository. Các command ban/transfer/purge/leave phải phối hợp cùng protocol; user lock đơn lẻ không chứng minh toàn đồ thị không deadlock. Các FK recipient và ORM helper có thể phát sinh thêm SQL: phải kiểm PostgreSQL với cả deactivate đồng thời, không hứa không lazy query. Một lỗi DB deadlock/lock timeout trước commit phải rollback toàn bộ; nếu thêm bounded retry, chỉ retry callback đã xác nhận rollback, không retry request mất response.

### Entity transition / constructor / mapping

- `User.deactivate(now)` **chưa có trong source**: require ACTIVE, gán status=DEACTIVATED và deactivatedAt=now; giữ email/username/password/googleLink/role/verification/profile/consent. Đọc Clock.instant() sau chờ User/sid lock; deadline=`now.plus(Duration.ofDays(14))`, đúng336giờ, không cộng14ngày lịch theo timezone. ORM hydrate User implicit; không gọi new User cho entity SELECT.
- `GroupMember.demoteOwnerToMember()` và `.promoteToOwner()` là method cần thêm. GroupRole source là OWNER/GROUP_MOD/MEMBER. Giữ joinedAt; modAppointedAt chỉ có nghĩa khi GROUP_MOD, đề xuất clear khi rời vai trò và cập nhật lại khi được bổ nhiệm lần sau theo FR-M11-11.06. Không tạo membership mới, không xóa Owner cũ.
- `Group.softDelete()` cần thêm, chỉ gán isDeleted=true trong case Owner là thành viên duy nhất; source không có GroupStatus/ownerId/deletedAt. Giữ creator và modState NORMAL/LOCKED/HIDDEN, không nhầm creator_id với owner hiện hành trong GroupMember.
- Group bình thường: chọn GROUP_MOD có modAppointedAt nhỏ nhất của lần bổ nhiệm gần nhất; không có GROUP_MOD thì MEMBER có joinedAt nhỏ nhất. Giữ Owner cũ làm MEMBER, kể cả khi reactivate. Chạy cả Group flag off/LOCKED theo FR-M11-11/BR26. Không tự xóa mềm nhóm nhiều thành viên khi không tìm được ứng viên hợp lệ. Equal seniority/missing eligibility rules vẫn DR-GROUP; ID tie-break là đề xuất ở §11.
- Cho mỗi transfer thực sự, notification owner `new Notification(GROUP_OWNER_TRANSFERRED,false,now,now,null,recipient,null,null,null,group,null,null,null,null,null,null,null)` (17 đối số đúng source), rồi repository.save và map receipt. Không `NotificationEmail`: nguồn chỉ đòi in-app cho Owner mới. Group single-member soft-delete không có successor nên không notice này. Association helper source có thể initialize collection, không tuyên bố mọi getter không gây query.
- Workflow map `new DeactivatedView(DEACTIVATED,ctx.deactivatedAt.plus(Duration.ofDays(14)))`, callback trả DeactivationCommitted với scalar ids/receipts; commit flush dirty User/Group/GroupMember và DELETE sessions/INSERT notifications cùng nhau. Không có write bắt buộc nào sau callback. Controller construct `new ApiResponse<>(200,message,view)` sau coordinator trả về.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class AccountWorkflowController {
        +deactivateSelf(actor) ApiResponse~DeactivatedView~
      }
      class AccountWorkflowService {
        <<interface>>
        +deactivateSelf(actor) DeactivatedView
      }
      class AccountWorkflowServiceImpl {
        -transactionTemplate TransactionTemplate
        +deactivateSelf(actor) DeactivatedView
      }
    }
    namespace UserOwner {
      class AccountService {
        <<interface>>
        +deactivateSelf(actor) DeactivationContext
      }
      class AccountServiceImpl {
        +deactivateSelf(actor) DeactivationContext
      }
      class UserRepository {
        +findByIdForUpdate(id) Optional~User~
      }
      class User {
        +id Long
        +status AccountStatus
        +deactivatedAt Instant
        +role UserRole
        +deactivate(now) void
      }
      class SessionService {
        +requireUsable(actor,now) void
        +revokeAll(userId) List~Long~
      }
      class LoginSessionRepository {
        +findByIdAndUserId(sid,userId) Optional~LoginSession~
        +findAllByUserIdOrderById(userId) List~LoginSession~
        +deleteAll(rows) void
      }
      class LoginSession {
        +id Long
        +accessExpiresAt Instant
        +refreshExpiresAt Instant
      }
    }
    namespace GroupOwner {
      class GroupAccountLifecycleService {
        +onDeactivated(userId,now) SuccessionPlan
      }
      class GroupRepository {
        +findByIdForUpdate(groupId) Optional~Group~
      }
      class GroupMemberRepository {
        +findOwnedGroupIds(userId) List~Long~
        +findAllByGroupIdOrderById(groupId) List~GroupMember~
      }
      class Group {
        +id Long
        +isDeleted boolean
        +modState GroupModState
        +softDelete() void
      }
      class GroupMember {
        +id Long
        +role GroupRole
        +joinedAt Instant
        +modAppointedAt Instant
        +demoteOwnerToMember() void
        +promoteToOwner() void
      }
    }
    namespace OwnerPorts {
      class SystemConfigurationService {
        +currentAdmissionPolicy() AdmissionPolicy
      }
      class NotificationService {
        +ownerTransferred(plan,now) List~NotificationReceipt~
      }
      class NotificationRepository {
        +save(notification) Notification
      }
      class Notification {
        +id Long
        +eventType NotificationEventType
        +isRead boolean
        +occurredAt Instant
      }
      class SessionStreamCloser {
        +closeSessions(userId,sids) void
      }
      class NotificationPushService {
        +pushCommitted(receipts) void
      }
    }
    AccountWorkflowController --> AccountWorkflowService
    AccountWorkflowServiceImpl ..|> AccountWorkflowService
    AccountWorkflowServiceImpl --> AccountService
    AccountServiceImpl ..|> AccountService
    AccountServiceImpl --> UserRepository
    AccountServiceImpl --> SessionService
    AccountServiceImpl --> SystemConfigurationService
    UserRepository --> User
    SessionService --> LoginSessionRepository
    LoginSessionRepository --> LoginSession
    AccountWorkflowServiceImpl --> SessionService
    AccountWorkflowServiceImpl --> GroupAccountLifecycleService
    GroupAccountLifecycleService --> GroupRepository
    GroupAccountLifecycleService --> GroupMemberRepository
    GroupRepository --> Group
    GroupMemberRepository --> GroupMember
    AccountWorkflowServiceImpl --> NotificationService
    NotificationService --> NotificationRepository
    NotificationRepository --> Notification
    AccountWorkflowServiceImpl --> SessionStreamCloser
    AccountWorkflowServiceImpl --> NotificationPushService
    User "1" -- "0..*" LoginSession
    User "1" -- "0..*" GroupMember
    Group "1" -- "0..*" GroupMember
    Group "0..1" -- "0..*" Notification
    User "1" -- "0..*" Notification : recipient
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / DTO / gate / lỗi

```typescript
type DeactivatedView = { status:'DEACTIVATED'; reactivationEndsAt:string } // UTC ISO instant
type ApiResponse<T> = { code:number; message:string; data:T }
type LocalCleanupState = 'cleared'|'failed'|'superseded'
type DeactivateEntry = 'SETTINGS'|'POLICY_REFUSAL' // UI prop only
type DeactivationFailureData = { reason?:'SELF_ONLY'|'ACCOUNT_NOT_ACTIVE'|'MAINTENANCE' }
```

`POST /api/v1/me/deactivate`, Authorization Bearer access JWT, **no body/query target**. Dùng BE origin cấu hình, không mặc định Vite proxy/cookie. DTO/path/reason enum đề xuất mới, numeric envelope dùng theo ApiResponse/ApiExceptionHandler source hiện có. JSON luôn có data kể cả null; business errors map reason vào data; validation dùng data.errors:[{field,message}], không data.fields/businessCode string/ProblemDetail. Không phân nhánh bằng câu message.

| Trigger | HTTP / body | Ghi / FE |
|---|---|---|
| ACTIVE của chính mình, sid còn usable |200 data=DeactivatedView | Sau commit thu hồi tất cả sid, guest UI; không phát TokenPair |
| E1 attempt target khác |403 data.reason=SELF_ONLY | Không gọi workflow, không đọc/mutate target hay actor |
| E2 BANNED/non-ACTIVE dưới lock |403 ACCOUNT_NOT_ACTIVE | Không mutate/revoke. BANNED có session restricted vẫn không deactivate |
| E3 Guest/invalid JWT/expired sid/row mất/không cùng owner |401 data=null | Không deactivate. API helper chỉ refresh-once nếu đúng auth rejection trước command execution theo contract login |
| E4 maintenance + USER/MODERATOR |503 MAINTENANCE | Không ghi. ADMIN vẫn kiểm ownership/ACTIVE/session; không bypass mọi guard |
| Replay bằng sid đã thu hồi |401 | Không reset deactivatedAt/deadline; không giả idempotent200 bằng credential không còn quyền |
| DB/group/required notice/commit failure |500 hoặc lỗi hạ tầng chuẩn | Rollback toàn bộ, không SSE/push/HTTPsuccess; FE không claim trạng thái đã đổi |
| Network timeout/response lost |Unknown client outcome | Backend có thể đã commit; không tự retry mutation hay nói rollback |

**Chặn E1 ở transport:** `/me` không cung cấp target selection. Không khai báo request body rồi để Jackson silently ignore userId/targetId: request giả có thể gây deactivate actor dù họ nhắm người khác. Adapter đề xuất allowlist không query/body; nếu nhận userId/targetId/sid ở query/body/header do client tự cấp thì403 SELF_ONLY, trước workflow; payload lạ khác400. Chưa đăng ký URL deactivate theo userId hay endpoint administrative tương đương. Nếu nhận nhầm body JSON, parse giới hạn bằng hạ tầng sẵn, không log raw authorization/payload. Defense internal: actor userId dùng duy nhất làm identity; không có target argument để nhầm qua service.

**Consent-only escape:** gate phiên hiện hành cho phép deactivate và logout khi pending policy, không ép accept current policy. Deactivate giữ các row PolicyConsent cũ và không ghi consent mới; status thể hiện rút đồng ý. Không tự xóa lịch sử consent như purge. ACTIVE chưa đủ verification không được tự coi setup completed; command tự kiểm những điều kiện FR/US yêu cầu, không tự thêm setup prerequisite.

**Refresh-once:** chỉ khi401 từ auth boundary trước command invocation, access đã hết hạn và refresh snapshot còn, SharedApi refresh một lần theo login rồi reissue command cùng user/epoch. Khi401 do sid đã revoke hoặc refresh fail thì guest cleanup theo auth flow. Không retry tự động sau network/5xx/DB uncertainty, không coi403/503 là token expiry. Cần request epoch guard để refresh từ account cũ không gửi command bằng account mới.

## 6. Transaction / lifecycle / continuation

1. HTTP verified principal và strict no-target shape; callback khóa User theo principal, SessionService kiểm lại sid/current expiry. Source gate chưa có implementation, cần thêm đúng policy bypass cho command khi consent pending; không dựa FE ẩn nút.
2. Sau chờ lock lấy Clock now, đọc maintenance qua owner/current role từ User; ACTIVE mới mutate bằng User.deactivate(now). Với request đã đến hạn trước callback, reject401; không dùng thời gian FE hoặc trước khi chờ lock.
3. Group owner xử lý từng owned group có lock protocol, re-read current OWNER; nếu đã bị transfer bởi operation khác trước lock thì skip, không chuyển lại. Lập plan từ các chuyển đổi thực tế, chỉ ghi một notice cho mỗi Owner mới. Session owner snapshot/delete mọi row session cùng tx. Callback lỗi bất cứ đâu rollback User/sessions/memberships/group/notification; không gọi SMTP/SSE/provider trong callback.
4. Commit xong close **oldSids snapshot**, push receipt cho Owner mới; từng effect best-effort riêng không làm HTTP500 giả rollback. Không dùng closeUserSessions(userId) sau commit mà không giới hạn sid: một reactivation/login mới chen giữa commit và effect có thể bị đá nhầm. Adapter session-aware chưa có sẵn trong core SSE chỉ biết userId; cần code theo dependency login/logout.
5. FE200 clearIfEpoch(epoch), xóa memory/private cache/search history và đóng client stream thuộc epoch đó; cleanup bước này fail không bỏ qua bước khác. 'superseded' không clear/route auth mới. 'failed' giữ memory guest, chặn private rendering, thông báo cần đăng nhập lại nếu storage cũ còn; không nói remote revoke thất bại. SSE đến trước HTTP có thể đã clear epoch cũ: response200 bỏ cleanup trùng là an toàn.
6. Lifecycle read contract: post owner loại author DEACTIVATED ở list/search/trending/direct detail với viewer thường, detail trả404 + “Nội dung không tồn tại”. MODERATOR/ADMIN được ngoại lệ danh tính thật/bài ẩn do lifecycle theo FR13.05; không tự vượt nháp/private/group/moderation restrictions khác. Comment giữ nội dung, tác giả thay “Tài khoản tạm thời vô hiệu hoá” + default avatar; chat nhận cùng presentation từ user owner. Reader dùng projection UserPresentationService qua service owner/batch, không sửa text/hash/displayName/avatar thật hoặc post.isHidden. Tác động follow/bookmark không được tự thêm DELETE vì suy đoán cleanup.
7. Cache/search/read replica không được trả nguyên danh tính/bài lifecycle chỉ dựa index cũ sau commit; owner phải tái áp authoritative presentation trên mỗi response hoặc invalidation có version tương đương. Không tuyên bố status ở DB tự làm mọi trang đã tải biến mất; mở lại/request tiếp phải theo policy, dữ liệu đã gửi trước commit không thu hồi hồi tố.
8. Username/email/ảnh/profile/password/consent giữ trong14×24giờ để reactivate. Tại now>=deactivatedAt+336h, reactivate phải reject ngay dù purge job chưa chạy; không purge hoặc giải phóng email trong request deactivate. Handoff sang [reactivate](../reactivate-account/design.md) và [account lifecycle job](../account-lifecycle-job/design.md), không gọi chúng là bước trong transaction này. Reactivate không trả lại quyền Owner đã chuyển hoặc khôi phục nhóm một người đã soft-delete.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor A as Chủ tài khoản
    participant V as DeactivateAccountAction
    participant U as UserApi
    participant H as SharedApi
    participant S as Server
    participant T as AuthStore
    participant R as GuestRouter
    A->>V: Bấm Vô hiệu hóa tại settings hoặc policy gate
    V->>V: capture epoch, single-flight pending
    V->>U: deactivateSelf()
    U->>H: apiFetch authenticated no-body command
    H->>S: POST /api/v1/me/deactivate
    alt Commit thành công
    S-->>H: 200 ApiResponse DeactivatedView
    H-->>U: DeactivatedView
    U-->>V: status and server deadline
    V->>T: clearIfEpoch(requestEpoch)
    V->>R: replaceGuestIfCurrent(requestEpoch)
    else Auth, domain, persistence or network failure
    S-->>H: 401,403,503,500 or response missing
    H-->>U: numeric error or transport uncertainty
    U-->>V: CommandError
    end
    V->>V: release pending for current request
```

[![Sequence client — deactivate ở hai entry point](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor chọn một nút trong hai entry point, không thêm bước password/xác nhận ngoài SC.

2. Action chụp epoch/requestId và disable nút, không optimistic clear auth hoặc thêm targetId.

3. Feature API không nhận input account; command chỉ áp verified principal của credential snapshot.

4. SharedApi dùng BE origin và auth snapshot hiện tại, không dùng stale Bearer của account khác.

5. Boundary HTTP gửi Bearer, không body/query userId hoặc password; Server chịu trách nhiệm kiểm quyền thật.

6. Backend chỉ serialize success sau User/session/group/notification cùng commit; không TokenPair.

7. HTTP helper kiểm numeric code/status/shape, không suy ra nghiệp vụ bằng message.

8. Action nhận receipt để thông báo kết quả, không tự cộng14ngày theo timezone FE.

9. Cleanup auth/cache/history/stream theo logout contract, không xóa generation mới; failed storage không phủ nhận remote commit.

10. Route guest nếu vẫn đúng epoch hoặc epoch đó đã guest, giữ auth mới nếu superseded; có lối reactivate theo UI.

11. Các source E đều no-write; network không response là unknown commit, khác với một rejection rõ ràng.

12. Chỉ refresh-once cho auth rejection trước command execution, không auto retry network/5xx/403/503.

13. Action render error nếu epoch/requestId còn đúng; không clear auth như remote success chỉ vì timeout.

14. Finally khôi phục focus/aria-live nếu component còn mount; không ghi credentials vào log/store khác.

<!-- sequence-steps:authored:end -->

## 8. Sequence server

Các owner trong callback dùng cùng transaction. Persistence hydrate implicit; constructor chỉ xuất hiện khi tạo Notification mới. Tx callback là code điều phối trong AccountWorkflowServiceImpl, TransactionTemplate là ranh giới begin/commit/rollback.

```mermaid
sequenceDiagram
    autonumber
    participant C as AccountWorkflowController
    participant W as AccountWorkflowServiceImpl
    participant T as TransactionTemplate
    participant A as AccountServiceImpl
    participant UR as UserRepository
    participant U as User
    participant S as SessionService
    participant SR as LoginSessionRepository
    participant CFG as SystemConfigurationService
    participant G as GroupAccountLifecycleService
    participant GR as GroupRepository
    participant MR as GroupMemberRepository
    participant GE as Group
    participant GM as OldOwner : GroupMember
    participant GN as Successor : GroupMember
    participant N as NotificationService
    participant NE as Notification
    participant NR as NotificationRepository
    participant SC as SessionStreamCloser
    participant P as NotificationPushService
    C->>W: deactivateSelf(actor)
    W->>T: execute callback
    T->>A: deactivateSelf(actor)
    A->>UR: findByIdForUpdate(actor.userId)
    UR-->>A: Optional managed User
    break User not found
    A-->>T: invalid principal 401
    T-->>W: rollback and propagate invalid principal
    end
    A->>S: requireUsable(actor,Clock.instant())
    S->>SR: findByIdAndUserId(sid,userId)
    SR-->>S: Optional LoginSession
    S-->>A: usable or auth rejection
    A->>CFG: currentAdmissionPolicy()
    CFG-->>A: AdmissionPolicy
    break Missing user, invalid sid, nonACTIVE or maintenance denied
    A-->>T: typed exception 401,403,503
    T-->>W: rollback and propagate
    end
    A->>U: deactivate(now)
    A-->>T: DeactivationContext(userId,now)
    T->>G: onDeactivated(userId,now)
    G->>MR: findOwnedGroupIds(userId)
    MR-->>G: ordered groupIds
    loop Each group id ascending
    G->>GR: findByIdForUpdate(groupId)
    GR-->>G: managed Group
    G->>MR: findAllByGroupIdOrderById(groupId)
    MR-->>G: managed membership rows
    alt Actor still Owner and sole member
    G->>GE: softDelete()
    else Actor still Owner with normal successor
    G->>GM: demoteOwnerToMember()
    G->>GN: promoteToOwner()
    end
    end
    G-->>T: SuccessionPlan actual transfers and soft deletes
    T->>S: revokeAll(userId)
    S->>SR: findAllByUserIdOrderById and deleteAll
    S-->>T: oldSids
    T->>N: ownerTransferred(plan,now)
    loop Each actual transfer
    N->>NE: new Notification(GROUP_OWNER_TRANSFERRED,recipient,group,now)
    N->>NR: save(notification)
    NR-->>N: persisted Notification identity
    end
    N-->>T: List NotificationReceipt
    T->>T: construct DeactivatedView and immutable committed result
    alt Required write, flush or commit fails
    T-->>W: rollback all and propagate
    else Commit succeeds
    T-->>W: DeactivationCommitted after commit
    W->>SC: closeSessions(userId,oldSids)
    W->>P: pushCommitted(receipts)
    W-->>C: DeactivatedView
    end
```

[![Sequence server — deactivate, succession, notification và session atomic](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller đã verify principal và chặn request target khác; coordinator nhận actor, không target input.

2. Mở transaction chung, callback trong workflow điều phối bằng service owner trực tiếp.

3. User owner MANDATORY join tx; không có tx riêng commit sớm.

4. Khóa User trước session/group, lấy state/role mới từ managed row, không giả new User khi SELECT.

5. Repository trả Optional managed User đã lock; nếu rỗng phải vào guard tiếp theo, không gọi method entity null.

6. User không tồn tại thì AccountService throw401 ngay trước truy cập entity, kiểm session hoặc cấu hình.

7. TransactionTemplate rollback và propagate401, bỏ các bước phía dưới thay vì dùng managed User rỗng.

8. Sau chờ khóa, kiểm sid và hạn session thực tế, không tin JWT claim role/status cũ.

9. Session repository chỉ owner gọi, sid phải thuộc user verified và còn accessExpiresAt.

10. Nếu missing/expired trả401; không chuyển DEACTIVATED hoặc revoke một phiên không thuộc actor.

11. Auth failure phải thoát callback trước mutation, không làm mới credential trong write tx.

12. Đọc maintenance qua administration owner, không SQL xuyên module; consent-only gate không cản deactivate.

13. Kết hợp current role từ User với policy hiện hành để xét E4, ADMIN không bypass ownership/state.

14. E2/E3/E4 hoặc state đổi bị từ chối trước User.deactivate; E1 đã reject ở HTTP boundary.

15. Không có state/session/group ghi; advice chuyển exception thành numeric envelope, không gọi advice như service.

16. Lấy Clock sau guard/lock, gán status và deactivatedAt; không xóa PII hoặc consent.

17. Trả scalar context trong callback để các owner dùng đúng mốc14×24giờ.

18. Group owner chạy system succession dù cờ Group tắt hoặc nhóm LOCKED, không dùng user-action feature gate.

19. Tìm group ids actor hiện giữ OWNER, sort tăng dần; không query group repo từ workflow.

20. Plan rỗng hợp lệ khi account không sở hữu nhóm, không sinh notice.

21. Group lock serialize với join/leave/promote/transfer của cùng nhóm.

22. Nhóm đã deleted hoặc ownership không còn phù hợp phải recheck/skip, không re-transfer.

23. Đọc members dưới Group lock để xác định OWNER hiện tại và ứng viên đúng thâm niên.

24. Entity hydrate implicit, giữ joinedAt/modAppointedAt source; chỉ dùng user/group reference cho FK, không đọc foreign password.

25. Gán Group.isDeleted=true, không physical delete hoặc đổi creator/modState; không có successor notice.

26. Trên lifeline membership cũ, giữ row/joinedAt và không trả Owner lại khi reactivate.

27. Trên membership successor chọn theo GROUP_MOD bổ nhiệm sớm nhất, fallback MEMBER tham gia sớm nhất; DR-GROUP giữ riêng edge case.

28. Managed refs chỉ nội bộ callback, chỉ các thay đổi thật được đưa vào plan, không giao entity ra HTTP.

29. Session owner snapshot mọi sid rồi xóa trong cùng transaction; không chỉ session hiện tại.

30. Xóa các managed session rows, giữ inverse collection nhất quán để tránh ORM stale state.

31. Snapshot để effect sau commit không đóng phiên reactivation mới chen vào sau đó.

32. Notification owner cùng tx tạo notice cho từng Owner mới, không gửi email cho actor deactivate.

33. Dùng đủ17tham số tại §4: isRead=false, actor/appeal/target khác null; chỉ recipient/group FK gắn.

34. INSERT bắt buộc; lỗi unique/FK/flush propagate để rollback cả status/sessions/group.

35. Owner map notificationId/recipientId/groupId/type/time sang scalar receipt, không serialize entity.

36. Empty transfers trả list rỗng, không notice lặp cho nhóm đã soft-delete/đã chuyển Owner.

37. Map status DEACTIVATED và deadline now+Duration.ofDays14, scalar oldSids/receipts, chưa gửi success.

38. Rollback User, session deletes, Group/GroupMember và notices; không gọi SSE hay trả view thành công.

39. Commit dirty managed entities/DELETE/INSERT thành công mới đưa result ra coordinator.

40. Chỉ đóng sid snapshot đã revoke, session-aware adapter mới; effect lỗi best-effort không chuyển success thành500.

41. Push notice Owner mới sau commit, payload scalar và authorize recipient, không phát entity/PII.

42. HTTP200 với deadline nguồn BE, không phát session mới, không đợi SMTP/cron/purge.

<!-- sequence-steps:authored:end -->

## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **4 nhánh E, 5 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M01-022 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-002 | Chủ tài khoản yêu cầu vô hiệu hóa A01 của mình. | A01 ACTIVE; P01 và L01 đang có phiên; thời điểm 06/11/2026 09:00 +07 | M2 | FR-M01-10.01, FR-M01-10.03, BR-M01-20, BR-M01-45 |
| M2 | SYSTEM | Hệ thống kiểm quyền/trạng thái, chuyển DEACTIVATED, kết thúc mọi phiên, ẩn bài; bình luận giữ nội dung với tên thay thế và avatar mặc định. Đặt cửa sổ kích hoạt lại đủ 14×24 giờ; rút đồng ý bằng chính hành vi vô hiệu hóa. | A01 DEACTIVATED; P01/L01 mất phiên; hết hạn 20/11/2026 09:00; bài P101 bị ẩn; bình luận C101 giữ "Dùng Vi-ét", tác giả "Tài khoản tạm thời vô hiệu hoá" | END:SUCCESS | FR-M01-10.01, FR-M01-10.02, FR-M01-10.03, FR-M01-10.07, FR-M01-13.01, FR-M01-13.02, FR-M01-13.03, FR-M01-13.07, BR-M01-20, BR-M01-21, BR-M01-23, BR-M01-45 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Yêu cầu vô hiệu hóa tài khoản của người khác, kể cả Mod/Admin | 403 | E1.1 | E1.1 REJECTED: Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: actor A01; target=A02 | FR-M01-10.04 |
| E2 | Tài khoản đích BANNED | 403 | E2.1 | E2.1 REJECTED: Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: A01 BANNED | FR-M01-10.05 |
| E3 | Người gửi chưa đăng nhập | 401 | E3.1 | E3.1 REJECTED: Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: Không có phiên | FR-M01-10.06 |
| E4 | Bảo trì bật với người không ADMIN | 503 | E4.1 | E4.1 REJECTED: Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: maintenance=true; role=USER/MOD | FR-M01-05.20, BR-M01-37 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M2 | SUCCESS | Hệ thống kiểm quyền/trạng thái, chuyển DEACTIVATED, kết thúc mọi phiên, ẩn bài; bình luận giữ nội dung với tên thay thế và avatar mặc định. Đặt cửa sổ kích hoạt lại đủ 14×24 giờ; rút đồng ý bằng chính hành vi vô hiệu hóa. Dữ liệu kết quả theo bước: A01 DEACTIVATED; P01/L01 mất phiên; hết hạn 20/11/2026 09:00; bài P101 bị ẩn; bình luận C101 giữ "Dùng Vi-ét", tác giả "Tài khoản tạm thời vô hiệu hoá" |
| E1.1 | REJECTED | Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: actor A01; target=A02 |
| E2.1 | REJECTED | Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: A01 BANNED |
| E3.1 | REJECTED | Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: Không có phiên |
| E4.1 | REJECTED | Hệ thống từ chối vô hiệu hóa; không chuyển trạng thái hoặc kết thúc các phiên như một lần vô hiệu hóa thành công. Dữ liệu kết quả theo bước: maintenance=true; role=USER/MOD |


## 10. Tiêu chí nghiệm thu khi gen code

Các ca IMP là kiểm thử dự kiến, chưa có runtime pass. Nguồn4E/5terminal giữ trong §9; bổ sung kiểm kỹ thuật dựa ARCH/ADR và entity thực tế.

| ID | Trigger | Expected |
|---|---|---|
| IMP-01 | M1→M2, USER/Google/Mod/Admin ACTIVE | 200, deadline336h đúng Clock; role/verification/PII giữ, mọi sid mất hiệu lực |
| IMP-02 | E1 tampered target/query/body | 403 SELF_ONLY trước workflow, cả target lẫn actor không mutate; không silently ignore |
| IMP-03 | E2 BANNED / E3 guest / E4 maintenance | 403/401/503, không session deletion hoặc group transfer; ADMIN maintenance vẫn own ACTIVE guard |
| IMP-04 | Policy pending/refusal | Cùng deactivate command được phép, không buộc accept và không insert/delete consent |
| IMP-05 | All device + refresh race | Access signed JWT còn hạn vẫn401 sau revoke, refresh không tạo lại sid; recheck User lock |
| IMP-06 | Group Mod seniority | Lần bổ nhiệm gần nhất sớm nhất được Owner, old Owner MEMBER; không dùng joinedAt thay modAppointedAt |
| IMP-07 | No Group Mod / sole member | Member joinedAt sớm nhất, hoặc sole Owner soft-delete; không đổi creator hoặc physical DELETE |
| IMP-08 | Group off/LOCKED | System succession vẫn chạy, không bypass các user action khác |
| IMP-09 | Multi-group / concurrent transfer or leave | Group id lock order/recheck, mỗi change thực tế đúng1notice; DR-GROUP test edge phải chờ quyết định |
| IMP-10 | Required group/notice/session/commit fail | Rollback toàn bộ; không push/close/clear FE giả thành công |
| IMP-11 | Notification mapping | GROUP_OWNER_TRANSFERRED recipient=successor/group=target,17params, đúng1notice,0NotificationEmail |
| IMP-12 | Read lifecycle | Ẩn post list/search/direct cho viewer thường,404detail; comment text giữ/default avatar/tên thay, ngoại lệ Mod/Admin đúng FR |
| IMP-13 | Reactivate content | Không ghi đè hide/draft/private flags, không trả Owner cũ hoặc revive nhóm đã deleted |
| IMP-14 | Deadline và purge lag | 14×24h đúng Instant, reactivate reject tại deadline dù cron chậm; không purgePII ở command |
| IMP-15 | After-commit SSE race | Chỉ oldSids bị đóng, reactivation session mới sống; push/SSE fail không500 giả rollback |
| IMP-16 | Response loss / stale epoch / storage failure | Không auto retry unknown; không clear login mới; guest memory khi storage error và thông báo đúng remote commit |
| IMP-17 | DB fetch plan / deadlock | Kiểm SQL lazy inverse/FK, concurrent actors nhiều nhóm và ban/purge; rollback và recovery đúng, không hứa lockorder tự loại mọideadlock |
| IMP-18 | Expiry waiting lock / refresh-once | Clock sau lock; expired sid401 trước mutation; chỉ refresh auth reject trước invocation, không retry403/503/5xx/network |

## 11. Quyết định còn mở, dependency và đánh đổi

**DR-GROUP:** FR-M11-11/BR26 đã chốt thứ tự kế nhiệm bình thường. Nguồn chưa nói rõ eligibility của ứng viên account không ACTIVE và tie-break khi cùng thâm niên. Đề xuất ID membership tăng để ổn định khi thời gian bằng nhau; đây là lựa chọn kỹ thuật cần review, không tự lọc toàn bộ ứng viên rồi soft-delete nhóm còn người. Cũng không tự thêm điều kiện từ chối deactivate chỉ vì chưa có policy ứng viên. Nếu runtime gặp case chưa chốt, không báo đã có business outcome đầy đủ: cần quyết định owner trước nghiệm thu nhánh này. Không đánh dấu toàn flow hoàn tất chỉ vì đã vẽ normal path.

Dependencies triển khai: auth/session/gate và shared FE auth/api theo login/logout; session-aware stream adapter; group membership-lock protocol và nghiệp vụ kế nhiệm; notification FK mapping; reader UserPresentationService/batch của post/comment/discovery/chat. Những implementation chưa có là phần việc phải code theo tài liệu, không là nguồn FR mới hoặc lý do bỏ effect bắt buộc. Không tự thêm interaction cleanup hay xóa follow/bookmark vào tx khi chưa có requirement.

| Quyết định | Phương án chọn và đánh đổi | Phương án khác |
|---|---|---|
| Lifecycle visibility | Read-time status giữ hide/moderation gốc, reactivate đúng; mọi reader/cache phải áp policy và có batch để tránhN+1 | Bulk post.isHidden đơn giản lúc đọc nhưng mất nguyên nhân cũ và dễ unhide nhầm, không chọn |
| Transaction nhiều owner | Đồng bộ User/session/group/notice bảo đảm atomic; nhiều owned groups làm tx dài và giữ lock nhiều, cần đo trên PostgreSQL | Eventual/background succession giảm latency nhưng có cửa sổ Owner mất quyền/chưa transfer, trái “ngay” và ADR direct-call; không tự thêm queue |
| Session/SSE | Snapshot oldSids và close sau commit tránh đá login/reactivate mới, có cửa sổ stream cũ còn mở; mọi protected command vẫn kiểm DB | Close toàn user trước commit hoặc sau commit không sid-filter dễ logout sai hoặc logout dù rollback |
| API self-only | No target input thu nhỏ quyền; strict reject target injection cần validation transport rõ | Endpoint /users/{id}/deactivate thêm target surface nhưng không có requirement quyền quản trị này |

Cấu hình Spring Security/CORS/CSRF hiện tại chỉ bootstrap: cần JWT boundary/JSON rejection theo contract, CORS explicit FE origin và kiểm request kiểu Bearer; không sửa thành permitAll mọi API hoặc tắt bảo vệ toàn hệ thống để nút chạy. Đây là phụ thuộc kỹ thuật cần thực hiện/test ở lần code.

Không tăng số flow vì hai entry point hay4E. Chỉ luồng này được sửa; reset-password được ghi nhận user đã review nhưng không suy ra hai GAP của reset đã được trả lời.

## 12. QA và bàn giao

Revision2 ngày07/12/2026,2class+2sequence; source4E/5terminal. Trạng thái reviewed_with_open_decisions, chờ user review; DR-GROUP mở cho edge case.18ca IMP chờ code/runtime. Kết quả render/numbering/link/preview ghi sau kiểm thực tế. Không promote vào docs/specs hoặc sửa FR/US/SC/ADR.

### Snapshot nguồn revision2

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/us/US-M01.md` | e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9 |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `source/backend/src/main/java/vn/ishare/user/entity/User.java` | cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |
| `source/backend/src/main/java/vn/ishare/notification/entity/Notification.java` | 8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc |

### Kết quả kiểm chứng revision2 — 07/12/2026

| Kiểm tra | Kết quả |
|---|---|
| Render/--check | Verified4Mermaid sources and4referencedSVGs, pass |
| Authored walkthrough | Checked2sequences,14client +42server messages khớp numbering; --require-authored pass |
| Local links | 46tham chiếu,0link hỏng |
| Source coverage | SC-M01-022 đủ4E/5terminal; bổ sung FR-M11-11.01–07/BR26,18ca IMP dự kiến |
| Preview | Đã xem contact sheet trên nền tối:4SVG nền trắng, không cắt khung; sơ đồ server nhiều lifeline, mở SVG gốc để zoom |
| Semantic review | UserRole/GroupRole/GroupModState đúng source; strict self-only input, User missing guard, owner repos, constructor notice, rollback, after-commit oldSids đã đối chiếu |
| Giới hạn | Chưa gen code ứng dụng, chạy backend/PostgreSQL/SMTP/SSE hoặc18ca runtime; DR-GROUP vẫn mở, chờ user review bản này |

Checklist ghi đã soạn/tự review revision2 và đường dẫn; giữ chưa tích hoàn tất vì quyết định edge case DR-GROUP chưa được trả lời. Không đóng gap của reset-password chỉ từ lời xác nhận đã review tài liệu.
