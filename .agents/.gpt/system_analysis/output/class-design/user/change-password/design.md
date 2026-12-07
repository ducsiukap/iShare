# Đổi mật khẩu khi đã đăng nhập — thiết kế phục vụ gen code

<!-- user-flow:change-password revision:2 -->

[Vietnamese Doc] — Cập nhật riêng theo skill ngày **07/12/2026**, thay bản tổng hợp 06/12. Owner `user`, phối hợp `workflow Account` và `notification`, Thành viên1. Một `design.md` với hai class diagram và hai sequence; không tạo bộ ba tài liệu báo cáo. Đây là thiết kế dự kiến, không phải code ứng dụng đã triển khai.

## 1. Phạm vi, nguồn và kết quả

SC-M01-017/UC-M01-007: chủ tài khoản ACTIVE có password và phiên P01 gửi mật khẩu cũ, mới, nhập lại. Hệ thống thay đúng hash của chính chủ, ghi một thông báo trong ứng dụng và một email PASSWORD_CHANGED vào queue M07; giữ nguyên P01, L01 và mọi phiên thiết bị khác. Hoàn tất không chờ SMTP. Google-only không có form; account đã link Google nhưng vẫn có password tiếp tục được đổi.

Các nhánh E1–E8 giữ trong cùng hành trình; không nối với reset-password hoặc revokeAll. Không thay việc vô hiệu hóa tài khoản, warning/resign, cấu hình Google hoặc email. Không thêm CAPTCHA, confirm dialog, logout các thiết bị hoặc luật độ mạnh mật khẩu ngoài8–64. Quyền request không được lấy targetId từ FE.

Baseline: FR-M01 v1.10 và FR-M07 v1.5 đã chốt theo metadata checkout; US-M01 skill2.3 chờ duyệt, SC-M01 skill1.5 đang soạn. ARCH v0.11/ADR003 Accepted dùng cho kỹ thuật, không tự phê duyệt FR/US/SC mới. Sources đọc trong checkout:

- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [ADR-002-four-layer-backend-modules.md](../../../../../../.claude/system_analysis/output/adr/ADR-002-four-layer-backend-modules.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [SettingsPage.tsx](../../../../../../../source/frontend/src/features/user/pages/SettingsPage.tsx)
- [api.ts](../../../../../../../source/frontend/src/shared/api.ts)
- [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts)
- [User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java)
- [NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java)
- [NotificationEventType.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/enums/NotificationEventType.java)
- [EmailStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/enums/EmailStatus.java)
- [EmailEventType.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/enums/EmailEventType.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java)
- [SseService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java)
- [SseMessage.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/sse/SseMessage.java)
- [SecurityConfig.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/config/SecurityConfig.java)
- [build.gradle](../../../../../../../source/backend/build.gradle)
- [SCR-M01-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop--dark.dc.html)
- [SCR-M01-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop.dc.html)
- [SCR-M01-07--google--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--google--desktop.dc.html)
- [SCR-M01-07--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--mod--desktop.dc.html)
- [SCR-M01-07--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation--desktop.dc.html)
- [SCR-M01-07--validation-new--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation-new--desktop.dc.html)
- [SCR-M01-07--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--warned--desktop.dc.html)

### 1.1 Những điểm đã kiểm chứng từ code

SettingsPage.tsx hiện là PlaceholderPage, không phải AccountSettingsPage đã triển khai. User chỉ có mapping/association helpers, chưa có changePassword business method. user services/repositories vẫn là package skeleton cho chức năng này. Notification/NotificationEmail đã có constructor và enum PASSWORD_CHANGED; EmailStatus dùng PENDING/SENT/STOPPED. SseMessage có type/data, SseService.send(userId,message) là core vận chuyển.

shared/api.ts còn ProblemDetail và code chuỗi; auth.ts còn cơ chế cookie/memory cũ. SecurityConfig là bootstrap, chưa có JWT/session gate thật, CSRF còn bật. Vì vậy các endpoint/service/DTO dưới đây đều là đề xuất phải viết khi gen code; không copy scaffold cũ làm hợp đồng cuối. Gradle có Spring Security nhưng chưa chứng minh có shared PasswordEncoder bean đáp ứng yêu cầu Unicode.

## 2. Suy dẫn phân tích control → operation → owner

| SC/entry | Boundary/control riêng | in/out/sub | Operation/input/output và owner |
|---|---|---|---|
| Mở settings | Email readonly; Cách đăng nhập | out/out | UserSettingsService.passwordSettings(CurrentUser) → SettingsPasswordView; User sở hữu email/khả năng đăng nhập |
| M1 | Mật khẩu hiện tại | in | ChangePasswordRequest.oldPassword nguyên chuỗi; UserPasswordService kiểm current hash |
| M1 | Mật khẩu mới | in | newPassword nguyên chuỗi,8–64 và khác hiện tại; chưa được persist raw |
| M1 | Nhập lại mật khẩu mới | in | repeatPassword phải exact-equal newPassword |
| M1 | Nút Đổi mật khẩu | sub | AccountWorkflowService.changePassword(actor,input):void → commit hoặc error |
| M2 | Feedback/thông báo lỗi tại field | out | PasswordChangeView.changed hoặc FieldError[field,message], không route theo message |
| E6 | Google-only | out | hasPassword=false → không cung cấp form; forged PUT vẫn403 |
| M2 sau commit | Notification/email | out hệ thống | Owner notification construct/lưu bản ghi, workflow giữ transaction chung; SMTP job sau đó |

Đầu ra analytic là User.password đã đổi, Notification chưa đọc và NotificationEmail PENDING; LoginSession là thực thể chỉ kiểm quyền, **không ghi**. Chính vì có required writes của user+notification, workflow Account là nơi phối hợp; không để controller hoặc user service gọi notification repository.

## 3. Thiết kế client và UI trace

SCR-M01-07 tại `/settings`: đã đọc đủ7 artboard default/dark/validation/validation-new/google/warned/mod. Dùng AppHeader/NavBar/PageLayout hai cột; TextField password, Button, InlineAlert/Toast theo UI-KIT. Email và cách đăng nhập là output; ba ô password là input; nút gửi là submit. Warning/resign/deactivate là phần khác của trang và không tham gia payload này.

| State/prop owner | Type và init | Update/reset/consumer |
|---|---|---|
| SettingsPage.settings | SettingsPasswordView hoặc null, từ GET /me/settings | hasPassword quyết định mount form, hasGoogle cùng hasPassword tạo nhãn; lỗi tải không giả Google-only |
| SettingsPage.loading/loadError | boolean=true / ApiError=null | GET start/finally, nhận kết quả theo request stamp; không ẩn form vì lỗi read |
| PasswordChangeForm.values | ChangePasswordRequest với3chuỗi rỗng | input trong memory; không trim/normalize; clear sau success/unmount/đổi account |
| fieldErrors | FieldError[]=[] | whitelist oldPassword/newPassword/repeatPassword; field lạ chuyển lỗi chung, không object injection |
| pending | boolean=false | single-flight, disable submit/aria-busy; không khóa link đọc khác bằng một global pending |
| stamp | RequestStamp={userId,epoch,generation} từ AuthStore | chỉ đọc, isCurrent trước hiển thị hoặc cleanup kết quả; không merge/revoke token |
| feedbackState | idle/success/error/unknown | 200verified→success; network sau submit→unknown, không tự retry hoặc báo rollback |

FE có thể kiểm repeat/length trước request nhưng backend vẫn kiểm đủ E. Sai cũ/new trùng/length/repeat gắn đúng field theo response. Sau200 clear3ô, giữ /settings và session; không đăng xuất, không refresh TokenPair chỉ vì đổi mật khẩu. Password chỉ tồn tại ngắn trong form/request, không nằm trong query cache, localStorage, telemetry hoặc error log.

```mermaid
classDiagram
    direction TB
    namespace View {
      class SettingsPage {
        +emailText Text
        +signInMethodText Text
        +passwordForm PasswordChangeForm
        -settings SettingsPasswordView
        -loading boolean
        -loadError ApiError
        -loadStamp RequestStamp
        -loadController AbortController
        +load() Promise~void~
      }
      class PasswordChangeForm {
        +oldPasswordField TextField
        +newPasswordField TextField
        +repeatPasswordField TextField
        +submitButton Button
        +feedback InlineAlert
        -values ChangePasswordRequest
        -fieldErrors FieldError[]
        -pending boolean
        -stamp RequestStamp
        -feedbackState FeedbackState
        +onInput(field,value) void
        +onSubmit() Promise~void~
        +clearSensitiveFields() void
      }
    }
    namespace FeatureAndShared {
      class UserApi {
        +settings() Promise~SettingsPasswordView~
        +changePassword(input) Promise~PasswordChangeView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
      class AuthStore {
        +captureRequestStamp() RequestStamp
        +isCurrent(stamp) boolean
      }
    }
    namespace Models {
      class SettingsPasswordView {
        +email string
        +hasPassword boolean
        +hasGoogle boolean
      }
      class ChangePasswordRequest {
        +oldPassword string
        +newPassword string
        +repeatPassword string
      }
      class PasswordChangeView {
        +changed boolean
      }
      class FieldError {
        +field string
        +message string
      }
      class RequestStamp {
        +userId number
        +epoch string
        +generation number
      }
    }
    SettingsPage *-- PasswordChangeForm : only when hasPassword
    SettingsPage --> UserApi
    SettingsPage --> AuthStore : read stamp only
    SettingsPage --> SettingsPasswordView
    PasswordChangeForm --> UserApi
    PasswordChangeForm --> AuthStore : read stamp only
    PasswordChangeForm *-- ChangePasswordRequest
    PasswordChangeForm o-- FieldError
    PasswordChangeForm --> PasswordChangeView
    AuthStore --> RequestStamp
    UserApi --> SharedApi
```

[![Class diagram client — controls, state và API](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, package và chữ ký

Tất cả thành phần mới ghi dưới đây là **proposed**; technical identifiers không phải code đã có. Constructor injection qua interface, controller chỉ bind transport. Không dùng Outcome chung không có schema.

| Owner/package | Lớp và chữ ký chính | Trách nhiệm |
|---|---|---|
| user.controller | SettingsController.passwordSettings(CurrentUser):ApiResponse&lt;SettingsPasswordView&gt; | Bind GET/settings, không đọc hash trong controller |
| user.service.interfaces / impl | UserSettingsService/Impl.passwordSettings(actor):SettingsPasswordView | Gate, query projection, SettingsMapper whitelist |
| workflow.controller | AccountWorkflowController.changePassword(actor,ChangePasswordRequest):ApiResponse&lt;PasswordChangeView&gt; | Gọi workflow qua proxy; success construct changed=true sau commit |
| workflow.service.interfaces / impl | AccountWorkflowService/Impl.changePassword(actor,input):void | @Transactional REQUIRED; user mutation+notification+email row bắt buộc |
| user.service.interfaces / impl | UserPasswordService/Impl.changePassword(actor,input,Instant):PasswordChangedContext | REQUIRED/MANDATORY cùng tx, lock User→Session, gate/validation/hash/domain mutation |
| user.security/support | PasswordRules.validateShapeAndRepeat(input):void; shared PasswordEncoder | Raw exact, không trim; old/new hash comparison và encode |
| user.repository | UserRepository; LoginSessionRepository | Chỉ User/login_sessions cùng owner; row locks và settings projection |
| notification.service.interfaces / impl | NotificationService.passwordChanged(context):PasswordNotificationNotice | Construct Notification, repository saveAndFlush, tạo immutable notice |
| notification.service.interfaces / impl | EmailQueueService.enqueuePasswordChanged(context):void | Construct NotificationEmail(PENDING,0) và save, không SMTP |
| notification.service | NotificationService.pushPasswordChanged(notice):void | Sau commit mới SseService.send; failure safe, không session.revoked |

`CurrentUser` gồm userId/sid verified; `PasswordChangedContext(recipientRef:User, occurredAt:Instant)` là context nội bộ transaction. Recipient reference đã được user owner load/lock, chỉ dùng attach recipient FK theo ADR Q07; không gửi entity qua HTTP/SSE, notification không đọc password/email hoặc tự query UserRepository. Nếu constructor/helper hiện có initialize User collection, phải đo SQL/fetch plan khi code; không tuyên bố không có lazy query khi chưa chạy PostgreSQL.

`PasswordNotificationNotice(userId:long,notificationId:long,occurredAt:Instant)` là immutable data snapshot cho afterCommit, không giữ managed entity. `SettingsPasswordProjection(email,hasPassword,hasGoogle)` không có password hash. User.password nullable; status/role lấy từ DB, không JWT role/body.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class SettingsController {
        +passwordSettings(actor) ApiResponse~SettingsPasswordView~
      }
      class AccountWorkflowController {
        +changePassword(actor,input) ApiResponse~PasswordChangeView~
      }
    }
    namespace Workflow {
      class AccountWorkflowService {
        <<interface>>
        +changePassword(actor,input) void
      }
      class AccountWorkflowServiceImpl {
        +changePassword(actor,input) void
      }
    }
    namespace UserOwner {
      class UserSettingsService {
        <<interface>>
        +passwordSettings(actor) SettingsPasswordView
      }
      class UserSettingsServiceImpl {
        +passwordSettings(actor) SettingsPasswordView
      }
      class UserPasswordService {
        <<interface>>
        +changePassword(actor,input,now) PasswordChangedContext
      }
      class UserPasswordServiceImpl {
        +changePassword(actor,input,now) PasswordChangedContext
      }
      class UserRepository {
        +passwordSettingsById(id) SettingsPasswordProjection
        +findByIdForUpdate(id) Optional~User~
      }
      class LoginSessionRepository {
        +findByIdAndUserIdForUpdate(sid,userId) Optional~LoginSession~
      }
      class SettingsMapper {
        +toView(projection) SettingsPasswordView
      }
      class PasswordRules {
        +validateShapeAndRepeat(input) void
      }
      class User {
        +id Long
        +password String
        +status AccountStatus
        +role UserRole
        +changePassword(encodedPassword) void
      }
      class LoginSession {
        +id Long
        +accessExpiresAt Instant
        +refreshToken String
        +refreshExpiresAt Instant
      }
    }
    namespace OwnerPorts {
      class AccountGate {
        <<interface>>
        +check(userId,sid,operation) GateDecision
      }
      class PasswordEncoder {
        +matches(raw,hash) boolean
        +encode(raw) String
      }
      class NotificationService {
        +passwordChanged(context) PasswordNotificationNotice
        +pushPasswordChanged(notice) void
      }
      class EmailQueueService {
        +enqueuePasswordChanged(context) void
      }
    }
    namespace NotificationOwner {
      class NotificationRepository {
        +saveAndFlush(notification) Notification
      }
      class NotificationEmailRepository {
        +save(email) NotificationEmail
      }
      class Notification {
        +eventType NotificationEventType
        +isRead boolean
        +occurredAt Instant
        +lastUpdatedAt Instant
      }
      class NotificationEmail {
        +eventType EmailEventType
        +queuedAt Instant
        +status EmailStatus
        +retryCount int
      }
      class SseService {
        +send(userId,message) void
      }
    }
    SettingsController --> UserSettingsService
    UserSettingsServiceImpl ..|> UserSettingsService
    UserSettingsServiceImpl --> AccountGate
    UserSettingsServiceImpl --> UserRepository
    UserSettingsServiceImpl --> SettingsMapper
    AccountWorkflowController --> AccountWorkflowService
    AccountWorkflowServiceImpl ..|> AccountWorkflowService
    AccountWorkflowServiceImpl --> UserPasswordService
    AccountWorkflowServiceImpl --> NotificationService
    AccountWorkflowServiceImpl --> EmailQueueService
    UserPasswordServiceImpl ..|> UserPasswordService
    UserPasswordServiceImpl --> UserRepository
    UserPasswordServiceImpl --> LoginSessionRepository
    UserPasswordServiceImpl --> AccountGate
    UserPasswordServiceImpl --> PasswordRules
    UserPasswordServiceImpl --> PasswordEncoder
    UserRepository --> User
    LoginSessionRepository --> LoginSession
    User "1" -- "0..*" LoginSession
    NotificationService --> NotificationRepository
    NotificationService --> SseService
    EmailQueueService --> NotificationEmailRepository
    NotificationRepository --> Notification
    NotificationEmailRepository --> NotificationEmail
    User "1" -- "0..*" Notification : recipient FK
    User "1" -- "0..*" NotificationEmail : recipient FK
```

[![Class diagram server — owner services và participating entities](diagrams/server-classes.svg)](diagrams/server-classes.svg)


## 5. Hợp đồng HTTP/DTO đề xuất

```typescript
type SettingsPasswordView = { email:string; hasPassword:boolean; hasGoogle:boolean }
type ChangePasswordRequest = { oldPassword:string; newPassword:string; repeatPassword:string }
type PasswordChangeView = { changed:true }
type FieldError = { field:'oldPassword'|'newPassword'|'repeatPassword'; message:string }
type ValidationData = { errors:FieldError[] }
type ApiResponse<T> = { code:number; message:string; data:T }
```

GET `/api/v1/me/settings` authenticated →200 SettingsPasswordView; Google-only cũng200 và hasPassword=false. Đây là read model tối thiểu cho phần password, không endpoint quản lý role/notification/warning. Email chỉ trả cho chính chủ, no-store. Guest/invalidsid401; state/gate403; maintenance non-ADMIN503.

PUT `/api/v1/me/password` authenticated, Content-Type application/json; đúng3field trên, không targetId/passwordHash/role.200 `{"code":200,"message":"Đổi mật khẩu thành công","data":{"changed":true}}`.400 ValidationData cho sai cũ/repeat/length/same;401 phiên không hợp lệ;403 Google-only/non-ACTIVE/gate;503 maintenance;500 DB/commit lỗi an toàn. BANNED đã mất row phiên có thể401; khi phiên còn nhưng state chặn là403. Mọi rejection không có event thành công.

Ví dụ400: `{"code":400,"message":"Thông tin chưa hợp lệ","data":{"errors":[{"field":"oldPassword","message":"Mật khẩu hiện tại chưa đúng."}]}}`. Tên `data.errors` và item field/message khớp ApiExceptionHandler.ValidationError hiện có, không tạo một schema data.fields song song. Với lỗi nghiệp vụ old/same cũng map vào cùng kiểu ValidationData qua exception/advice. Message là văn bản hiển thị, không businessCode/i18n key. Global gate có thể trả AccessView theo login contract; FE route theo typed data/status, không so message. API code số khớp HTTP; data luôn có kể cả null; không ProblemDetail hoặc204kèmJSON.

POST/PUT dùng BE origin cấu hình riêng, Bearer từ shared auth, không cookie refresh cũ. Không expose hash trong GET, no request/response body logging cho endpoint mật khẩu. Security chain khi code phải nối JWT/principal/AccountGate và CSRF/token transport phù hợp; scaffold chưa làm việc này. Không bypass security hoặc mở public PUT để chữa403 bootstrap.

## 6. Repository, domain và guard

| Method / owner | Query hoặc dữ liệu tương đương | Lock/write/result |
|---|---|---|
| passwordSettingsById(userId) / user | SELECT email,(password IS NOT NULL) has_password,(google_link IS NOT NULL) has_google FROM users WHERE id=:userId | Read projection, không trả hash vào DTO; Mapper construct3field |
| findByIdForUpdate(userId) / user | SELECT scalar User WHERE id=:userId FOR UPDATE | Managed User; PESSIMISTIC_WRITE, không get toàn bộ sessions/notifications |
| findByIdAndUserIdForUpdate(sid,userId) / user | SELECT LoginSession WHERE id=:sid AND user_id=:userId FOR UPDATE | Chỉ đọc/khóa sid+owner; không DELETE/UPDATE expiry/token |
| AccountGate.check(...,CHANGE_PASSWORD) | User/session/config/policy qua service owner | DB role+FeatureSwitchService.isOn(MAINTENANCE_MODE), central onboarding/consent gates; reject trước mutation |
| User.changePassword(encoded) | gán User.password | Proposed domain method, kiểm hash không rỗng; managed dirty checking flush lúc commit |
| NotificationRepository.saveAndFlush / notification | INSERT notifications | Lấy id trước tạo notice; chưa commit riêng |
| NotificationEmailRepository.save / notification | INSERT notification_emails | REQUIRED cùng outer transaction, không REQUIRES_NEW hoặc swallow exception |

Guard trước khi gọi encoder: actor/sid hợp lệ, ACTIVE, password!=null, central gate cho phép, shape/password length/repeat. Sau đó kiểm old matches currentHash rồi new không matches currentHash. Chọn fail-fast theo thứ tự này; nguồn không yêu cầu trả đồng thời mọi lỗi. Trên UI vẫn có thể hiện nhiều lỗi length/repeat từ local validation như artboard; không được dựng lỗi “sai cũ” khi backend chưa so hash.

Độ dài8–64 dùng một quy ước Unicode thống nhất FE/BE. Đề xuất code-point count (Java codePointCount, FE Array.from) cho password; không áp count emoji/grapheme của bio sang password một cách ngầm định. Không NFC/casefold/trim. Encoder chung với registration/login/reset phải bảo toàn toàn bộ input hợp lệ; không tạo encoder khác chỉ cho feature này. Chưa có bean trong source nên phải cấu hình/kiểm acceptance khi triển khai; không coi hash algorithm minh họa trước đây là chứng minh hỗ trợ mọi Unicode input.

## 7. Thực thi transaction, constructor và lỗi

1. GET settings kiểm principal/gate và trả projection qua SettingsMapper. Nếu hasPassword=false, UI không tạo form; forged PUT vẫn được backend chặn, không tin quyết định UI.
2. Workflow đổi password lấy một Clock.now, mở transaction qua public bean proxy. UserPasswordService dùng cùng transaction, khóa User trước LoginSession, kiểm lại row/state/role/gate. Hợp đồng cùng lock order phải áp ở logout/reset/refresh để không đảo khóa.
3. PasswordRules kiểm shape, repeat và8–64 raw; encoder.matches(old,currentHash), rồi matches(new,currentHash). Nếu fail, throw field/domain exception trước mutation. Nếu đạt, encode(new), gọi User.changePassword(encoded), trả context nội bộ. Không save Session hoặc xóa bất cứ sid nào.
4. Notification owner construct Notification bằng constructor có thật: eventType=PASSWORD_CHANGED, isRead=false, occurredAt=lastUpdatedAt=now, recipient=managed recipientRef; appealLink/actor/post/comment/group/report/warning/ban/appeal/proposal/badge/earnedTitle đều null. SaveAndFlush trả id. Không invent constructor ngắn đã có; owner factory wrapper có thể thêm khi code nhưng phải map đủ args này.
5. Email owner construct NotificationEmail(PASSWORD_CHANGED,now,PENDING,0,null,recipientRef), save. Đây là email queue row chưa gửi, không mang newPassword, oldPassword hoặc hash. Queue fail rollback cả User.password và Notification; không dùng REQUIRES_NEW hoặc emit local event/broker/outbox.
6. Đăng ký callback afterCommit với immutable notice trước khi workflow return. Transaction manager flush/commit thật; nếu exception/commit fail thì callback không chạy và controller không trả success. Sau commit mới NotificationService.pushPasswordChanged → SseService.send(userId,new SseMessage("notification.created",notice)). Payload notice là đề xuất typed invalidation tối thiểu cho owner notification, FE tải lại DB nếu cần; không session.revoked.
7. SSE encode/enqueue/network failure không undo DB đã commit và không trả500 giả rollback. Log/metric không chứa credential; DB notification là nguồn tải lại. SMTP worker M07 quét mỗi1phút, tối đa3lần gửi lại ngoài lần đầu theo FR07; source yêu cầu gửi nhưng thao tác đổi không đợi SMTP. Offline recipient không làm command thất bại.
8. Controller sau transactional proxy return mới construct PasswordChangeView(true), ApiResponse.of(200,...). FE same-stamp clear3ô, giữ phiên/route. Mất đáp ứng sau commit là outcome unknown; không tự retry network/5xx bằng old password hoặc coi lần retry old sai là chứng minh lần đầu rollback.

### 7.1 Đánh đổi và concurrency

Chọn kiểm/băm trong transaction đang khóa một User để thiết kế dễ áp đúng current hash với reset/change concurrent. Giá phải trả là giữ khóa lúc encode; lệnh hiếm không khóa mọi user. Phương án thay thế là prepare hash ngoài tx rồi re-read/compare hash dưới lock trước mutation, giảm thời gian giữ khóa nhưng tăng dữ liệu snapshot và xử lý race. Không giữ User lock trong SMTP/SSE và không mở quy tắc revokeAll chỉ để tránh race.

Hai lệnh đổi cùng old password: lệnh thứ nhất commit, lệnh sau đọc hash mới nên old mismatch, không có notification trùng do retry cùng old. Reset/deactivate/logout khóa cùng User trước Session; thao tác chạy sau phải thấy status/sid/hash mới. Không thêm optimistic version/idempotency table ngoài schema khi source không yêu cầu. Network retry không tự chạy; nếu muốn durable idempotency trong tương lai phải thiết kế riêng.

Các API protected có thể dùng shared auth refresh-on-401 tối đa một lần chỉ khi401 do xác thực trước controller; không áp cho400 sai password. Việc middleware refresh đó thuộc session integration, không là side effect đổi mật khẩu và không cho phép replay timeout/5xx không biết đã commit.

## 8. Sequence client và server

### 8.1 Client: đọc trạng thái, nhập và nhận kết quả

```mermaid
sequenceDiagram
    autonumber
    actor A as Chủ tài khoản
    participant P as SettingsPage
    participant F as PasswordChangeForm
    participant U as UserApi
    participant H as SharedApi
    participant S as Server
    participant T as AuthStore
    A->>P: mở /settings
    P->>T: captureRequestStamp()
    T-->>P: loadStamp
    P->>U: settings()
    U->>H: apiFetch GET settings, authenticated
    H->>S: GET /api/v1/me/settings
    S-->>H: 200 ApiResponse SettingsPasswordView
    H-->>U: unwrap SettingsPasswordView
    U-->>P: settings view
    P->>T: isCurrent(loadStamp)
    T-->>P: current or stale
    alt Google-only
    P-->>A: hiển thị Google, không có mục đổi mật khẩu
    else Password account, kể cả đã linked Google
    P->>F: mount password form
    A->>F: nhập cũ, mới, nhập lại và gửi
    F->>T: captureRequestStamp()
    T-->>F: RequestStamp
    F->>F: validate fields, set pending
    F->>U: changePassword(values)
    U->>H: apiFetch PUT with body and Bearer
    H->>S: PUT /api/v1/me/password
    alt HTTP 200 sau commit
    S-->>H: code 200 data changed=true
    H-->>U: PasswordChangeView
    U-->>F: changed=true
    F->>T: isCurrent(stamp)
    T-->>F: same generation or stale
    F->>F: clearSensitiveFields and render success
    else 400, 401, 403, 503 hoặc mất đáp ứng
    S-->>H: safe numeric error or no response
    H-->>U: ApiError with status and fields
    U-->>F: failure or outcome unknown
    F->>F: show field/global feedback, release pending
    end
    end
```

[![Sequence client — tải settings và đổi mật khẩu](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Chủ tài khoản mở boundary SCR-M01-07. Chưa có form mật khẩu cho tới khi biết khả năng đăng nhập của account hiện hành.
2. Page chụp identity/epoch/generation cho GET, tạo AbortController và hủy request khi unmount hoặc đổi account.
3. Settings không được áp email/khả năng đăng nhập của account cũ vào một phiên mới.
4. Page yêu cầu model riêng cho khu vực email/cách đăng nhập. Không suy Google-only từ việc googleLink tồn tại ở một DTO khác.
5. Feature API chọn BE origin và Bearer theo shared auth; không gọi provider Google để đọc thông tin local.
6. Server kiểm phiên/gate rồi trả projection whitelist, không trả password hash.
7. Response có email, hasPassword, hasGoogle của chính chủ; lỗi tải không được biến thành hasPassword=false giả.
8. Helper kiểm numeric envelope và shape; không dùng ProblemDetail/mã lỗi chuỗi cũ.
9. Page bind email readonly và cách đăng nhập; chỉ hasPassword=true mới mount form.
10. Chỉ render settings khi identity/generation còn khớp; stale result bị bỏ và không được hiện email cũ.
11. Stale kết thúc phần render ở lần request cũ; nhánh tiếp theo chỉ áp khi current.
12. Đường E6 ở UI không cung cấp form, không hỏi người dùng tạo password ngoài yêu cầu.
13. Form có ba TextField và nút Đổi mật khẩu, không dialog xác nhận hoặc các field mật khẩu được điền sẵn.
14. Giữ nguyên chuỗi, kể cả dấu cách và Unicode. Không persist hoặc đưa password vào URL/log.
15. Đọc userId/epoch/generation hiện hành để không áp response của người cũ sau logout/login mới.
16. Đây là guard FE, không là chứng cứ cấp quyền backend; không thay đổi AuthRecord.
17. Kiểm shape/độ dài/repeat để feedback nhanh; old đúng và new khác hash hiện tại vẫn do BE quyết định.
18. Gửi đủ ba field trong một command, gộp double-click. Không thêm targetId, role hoặc revokeAll.
19. Protected request chỉ có thể được gửi lại sau 401 do auth từ chối trước controller và refresh thành công; không auto retry network/5xx.
20. Endpoint workflow thay password và ghi notification/email trong một transaction.
21. Đây là ack DB commit, không chứng minh email đã đến mailbox hoặc SSE đã được tab khác xử lý.
22. Không TokenPair/expiry mới, không raw User hoặc password hash.
23. Form chỉ xử lý kết quả nếu request stamp vẫn current; response cũ không chạm UI/account mới.
24. Read-only check; không clear phiên hoặc merge changed=true vào AuthStore.
25. Nếu stale, bỏ kết quả hiển thị; cleanup secret của form cũ vẫn phải thực hiện.
26. Ba ô được xóa, giữ /settings và session hiện hành, không route login/refresh hoặc phát logout.
27. 400 field lỗi, 401 phiên, 403 loại/trạng thái/gate, 503 bảo trì; network timeout không chứng minh rollback.
28. Lỗi có field/message được gắn đúng ô; không so câu message để rẽ nhánh nghiệp vụ.
29. Giữ dữ liệu nhập trong memory để sửa khi còn same epoch. Không tự gửi lại old password khi kết quả commit chưa rõ.
30. Nhả pending/focus theo đúng request, không báo đã đổi mật khẩu hoặc đã gửi email khi chưa có ack.

<!-- sequence-steps:authored:end -->


### 8.2 Server: read model và command chung transaction

```mermaid
sequenceDiagram
    autonumber
    participant C as Controller HTTP
    participant Q as UserSettingsServiceImpl
    participant Map as SettingsMapper
    participant W as AccountWorkflowService proxy
    participant U as UserPasswordServiceImpl
    participant R as UserRepository
    participant L as LoginSessionRepository
    participant G as AccountGate
    participant Rules as PasswordRules
    participant P as PasswordEncoder
    participant E as User
    participant N as NotificationService
    participant NR as NotificationRepository
    participant NE as Notification
    participant M as EmailQueueService
    participant MR as NotificationEmailRepository
    participant ME as NotificationEmail
    alt GET settings
    C->>Q: passwordSettings(actor)
    Q->>G: check(userId,sid,READ_OWN_SETTINGS)
    G-->>Q: GateDecision
    break Read gate denies request
    Q-->>C: 401,403 or503, stop
    end
    Q->>R: passwordSettingsById(userId)
    R-->>Q: SettingsPasswordProjection
    Q->>Map: toView(projection)
    Map-->>Q: SettingsPasswordView
    Q-->>C: SettingsPasswordView
    else PUT change password
    C->>W: changePassword(actor,input)
    W->>U: changePassword(actor,input,Clock.now)
    U->>R: findByIdForUpdate(actor.userId)
    R-->>U: managed User
    U->>L: findByIdAndUserIdForUpdate(sid,userId)
    L-->>U: current LoginSession or absent
    U->>G: check(userId,sid,CHANGE_PASSWORD)
    G-->>U: GateDecision
    U->>Rules: validateShapeAndRepeat(input)
    break Invalid principal, state, Google-only, gate or fields
    U-->>W: safe 400,401,403 or503, no mutation
    W-->>C: rollback and safe error via advice
    end
    U->>P: matches(oldPassword,currentHash)
    P-->>U: oldMatches
    break Old password mismatch
    U-->>W: 400 oldPassword, no writes
    W-->>C: rollback and oldPassword field error
    end
    U->>P: matches(newPassword,currentHash)
    P-->>U: newMatchesCurrent
    break New same as current
    U-->>W: 400 field error, no writes
    W-->>C: rollback and field envelope
    end
    U->>P: encode(newPassword)
    P-->>U: encodedPassword
    U->>E: changePassword(encodedPassword)
    U-->>W: PasswordChangedContext(recipientRef,now)
    W->>N: passwordChanged(context)
    N->>NE: new Notification with PASSWORD_CHANGED and recipient
    N->>NR: saveAndFlush(notification)
    NR-->>N: persisted Notification id
    N-->>W: PasswordNotificationNotice
    W->>M: enqueuePasswordChanged(context)
    M->>ME: new NotificationEmail(PASSWORD_CHANGED,now,PENDING,0,null,recipient)
    M->>MR: save(notificationEmail)
    alt Required write or commit fails
    W-->>C: rollback User and both notification records, mapped5xx
    else Commit succeeds
    W->>W: register afterCommit notice and complete transaction
    W->>N: afterCommit pushPasswordChanged(notice)
    W-->>C: return void through transactional proxy
    C->>C: new PasswordChangeView(true), ApiResponse.of(200,message,data)
    end
    end
```

[![Sequence server — owner queries, required writes và commit](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. SettingsController lấy identity/sid từ verified principal; GET đọc đúng account của người gửi.
2. Gate kiểm session/trạng thái/maintenance/policy theo luật nền, không cho BANNED dùng trang settings để vượt lane.
3. Chỉ quyết định ALLOW cho phép đọc projection; các lane chặn không được đọc email rồi trả settings.
4. UserSettingsService dừng trước query/read model, controller/advice trả trạng thái an toàn.
5. Owner user query projection email, password IS NOT NULL, googleLink IS NOT NULL; không trả hash trong projection output.
6. Projection thuộc user, không foreign repository hoặc lazy notification collections.
7. Caller gọi đúng SettingsMapper, không mô tả mapper bean như một domain mutation của service.
8. Mapper whitelist email/hasPassword/hasGoogle; không serialize hash hoặc thông tin role/secret không cần cho form.
9. Controller bọc 200, hasPassword=false vẫn là kết quả đọc hợp lệ để ẩn form.
10. AccountWorkflowController gọi public workflow bean @Transactional; proxy mở transaction và chỉ return bình thường sau commit.
11. Workflow không đọc UserRepository; user owner kiểm và thay hash, trả context nội bộ cho FK notification.
12. Khóa User trước Session, serialize với đổi/reset password/deactivate và refresh/logout có cùng lock order.
13. ORM hydrate implicit. User hiện có hash/status/role; không gọi constructor để SELECT hoặc đọc từ request body.
14. Đọc và khóa đúng sid+owner để không dùng phiên vừa revoke; không update expiry hoặc token hash.
15. Row thiếu/hết hạn thì 401 trước mutation; P01 và L01 không bị xóa bởi lệnh đổi mật khẩu.
16. Kiểm lại gate trên DB/owner services dưới transaction; maintenance dùng FeatureSwitchService và role DB, không JWT role stale.
17. Không ALLOW thì safe exception trước mutation; PasswordRules vẫn là validation độc lập, không cấp quyền.
18. Chỉ áp 8–64, repeat exact và chuỗi hợp lệ; không trim/normalize hoặc đặt thêm luật ASCII/chữ hoa/ký tự đặc biệt.
19. Google-only là password=null. Account có password và googleLink vẫn được đổi; rejected path không có notification/email.
20. Exception thoát transactional proxy, không tự gọi ApiExceptionHandler như service thường.
21. Xác thực secret hiện tại bằng encoder chung với registration/login, không decode hash hoặc trim raw.
22. False dẫn field error oldPassword, không phát event thành công.
23. Dừng trước kiểm new hash/encode khi mật khẩu cũ không đúng; không tạo thông báo.
24. Controller/advice trả envelope lỗi sau proxy, không echo password.
25. Kiểm new khác password hiện tại bằng encoder, không so hash encode mới có salt khác nhau.
26. True là E4 và phải từ chối; không encode/update khi old sai hoặc new trùng.
27. Gắn oldPassword hoặc newPassword theo lỗi đã kiểm, không đưa raw password vào data/message.
28. FE còn quyền sửa form, không auto retry mutation bằng old secret.
29. Chỉ encode sau validation; adapter/config phải bảo toàn toàn bộ input Unicode được FR chấp nhận.
30. Chỉ giá trị hash đi vào domain method, không trả lên HTTP hoặc SSE.
31. Method mới thay đúng User.password, không thay status/role/verification hoặc LoginSession.
32. Managed User reference do owner cung cấp chỉ dùng attach recipient FK trong tx, không serialize hoặc cho notification tự query hash/email.
33. Notification owner nhận context tối thiểu để ghi PASSWORD_CHANGED.
34. Dùng constructor có thật: isRead=false, occurredAt=lastUpdatedAt=now, recipient reference; actor và mọi context target không áp dụng đều null.
35. Owner repository lưu lấy notificationId, không workflow hoặc user repository truy cập bảng notification.
36. Không commit riêng; notification vẫn ở transaction bao ngoài và có thể rollback nếu enqueue email lỗi.
37. Notice chỉ userId/notificationId/occurredAt bất biến, không entity hoặc secret để giữ cho afterCommit.
38. Email event thuộc M07, ghi hàng đợi là required write; không gọi SMTP ở đây.
39. Constructor có thật; retryCount=0, chưa SENT, không giả đã gửi email.
40. Chỉ notification owner ghi notification_emails, cùng outer transaction với password và Notification.
41. Queue lỗi hoặc flush/commit lỗi làm lệnh không thành công; callback SSE chưa chạy. Mất response vẫn phải phân biệt outcome unknown.
42. Đăng ký callback trong tx, transaction manager chỉ chạy sau commit thật. Không gọi socket trước khi required writes bền.
43. Owner push qua SseService.send(userId,new SseMessage(type,data)); lỗi transport ghi metric/log an toàn, không đổi thành rollback hoặc 500 đã commit.
44. Controller nhận success chỉ sau commit, không cần đọc lại User.password.
45. Construct response DTO có đúng changed=true, code khớp status, no-store; không cấp/revoke TokenPair.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **8 nhánh E, 9 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M01-017 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-002 | Chủ tài khoản nhập mật khẩu cũ, mật khẩu mới và nhập lại trùng mật khẩu mới rồi gửi. | Giá trị giả lập: mật khẩu cũ="  Mật khẩu 2026  "; mới="mật khẩu mới 2026"; không trim hai giá trị; repeat="mật khẩu mới 2026" | M2 | FR-M01-08.01, BR-M01-14, BR-M01-35 |
| M2 | SYSTEM | Hệ thống kiểm quyền/loại/trạng thái và các mật khẩu, thay mật khẩu; giữ các phiên thiết bị khác. Ghi thông báo trong ứng dụng và một email sự kiện mật khẩu đã đổi vào hàng đợi M07; hoàn tất thay đổi không chờ gửi email. | Giá trị giả lập: mật khẩu cũ="  Mật khẩu 2026  "; mới="mật khẩu mới 2026"; không trim hai giá trị; P01 và L01 không bị chấm dứt bởi việc đổi; sự kiện gửi M07 | END:SUCCESS | FR-M01-08.01, FR-M01-08.04, FR-M01-08.05, BR-M01-14, BR-M01-31, BR-M01-35, BR-M01-36, FR-M07-04.01, FR-M07-04.02, FR-M07-04.03, FR-M07-04.09, FR-M07-04.10, BR-M07-11, BR-M07-26 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Mật khẩu cũ không đúng | 400 oldPassword | E1.1 | E1.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: old="sai 2026" | FR-M01-08.02 |
| E2 | Nhập lại không trùng mật khẩu mới | 400 repeatPassword | E2.1 | E2.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: new="mật khẩu mới 2026"; repeat="mật khẩu khác 2026" | FR-M01-08.03 |
| E3 | Mật khẩu mới ngoài 8–64 ký tự | 400 newPassword | E3.1 | E3.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: new="1234567" hoặc "A"×65 | FR-M01-08.08 |
| E4 | Mật khẩu mới trùng mật khẩu hiện tại | 400 same-password | E4.1 | E4.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: new=old="  Mật khẩu 2026  " | FR-M01-08.09 |
| E5 | Chưa đăng nhập | 401 | E5.1 | E5.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: Không có phiên P01 | FR-M01-08.07 |
| E6 | Tài khoản chỉ Google | 403 Google-only | E6.1 | E6.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: A02 không có mật khẩu iShare | FR-M01-08.06 |
| E7 | Tài khoản không ACTIVE | 403 state | E7.1 | E7.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: A01 BANNED/DEACTIVATED/DELETED | FR-M01-08.10 |
| E8 | Bảo trì bật, người thao tác không ADMIN | 503 | E8.1 | E8.1 REJECTED: Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: maintenance=true; role=USER/MOD | FR-M01-05.20, BR-M01-37 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M2 | SUCCESS | Hệ thống kiểm quyền/loại/trạng thái và các mật khẩu, thay mật khẩu; giữ các phiên thiết bị khác. Ghi thông báo trong ứng dụng và một email sự kiện mật khẩu đã đổi vào hàng đợi M07; hoàn tất thay đổi không chờ gửi email. Dữ liệu kết quả theo bước: Giá trị giả lập: mật khẩu cũ="  Mật khẩu 2026  "; mới="mật khẩu mới 2026"; không trim hai giá trị; P01 và L01 không bị chấm dứt bởi việc đổi; sự kiện gửi M07 |
| E1.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: old="sai 2026" |
| E2.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: new="mật khẩu mới 2026"; repeat="mật khẩu khác 2026" |
| E3.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: new="1234567" hoặc "A"×65 |
| E4.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: new=old="  Mật khẩu 2026  " |
| E5.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: Không có phiên P01 |
| E6.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: A02 không có mật khẩu iShare |
| E7.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: A01 BANNED/DEACTIVATED/DELETED |
| E8.1 | REJECTED | Hệ thống từ chối đổi mật khẩu; với tài khoản chỉ Google thì không cung cấp chức năng mật khẩu. Không phát sự kiện đổi thành công. Dữ liệu kết quả theo bước: maintenance=true; role=USER/MOD |






## 10. Tiêu chí kiểm thử khi gen code

| ID | Case | Kỳ vọng |
|---|---|---|
| IMP-01 | Ba giá trị Unicode/dấu cách đầu cuối | Raw exact, old cóspace vẫn xác thực đúng; không trim/NFC/ASCII rule thêm |
| IMP-02 | New7/8/64/65 ký tự theo cùng count | Reject7/65, accept8/64 khi các điều kiện khác đạt; test ký tự ngoài BMP và encoder round-trip |
| IMP-03 | Sai old/new same/repeat mismatch |400 đúng field, không mutation/notification/email |
| IMP-04 | Google-only và linked có password | GET Google-only khôngform, forged PUT403; linked cònpassword được đổi |
| IMP-05 | Guest/sid revoked/statechanged/maintenance |401/403/503 trước writes, role ADMIN phải từDB; ADMIN không bypass ACTIVE/password |
| IMP-06 | Notification INSERT lỗi | Rollback password, không email/SSE |
| IMP-07 | Email queue INSERT hoặc final commit lỗi | Rollback cả password+Notification+email, no200/noafterCommit |
| IMP-08 | User mutate thành công rồi transaction rollback | Query lại DB xác nhận hash cũ; không chỉ assertion object memory |
| IMP-09 | Sau200 P01 và L01 | Sid,access/refresh expiry và hash phiên giữ nguyên; cả hai dùng được theo gate; không session.revoked |
| IMP-10 | Change/change cùng old | Một commit, lệnh sau400old, không hai events cho cùng lần đổi |
| IMP-11 | Change/reset/logout/deactivate race | User→Session lock order; recheck dưới lock, không mutate bằng stale sid/state/hash |
| IMP-12 | SSE failure sau commit/offline | Password+notification+email vẫn bền, HTTP200; socket không làm rollback giả |
| IMP-13 | SMTP fail về sau | Chỉ retry queue M07 theo1+3, không phục hồi password/hash cũ |
| IMP-14 | Mất response hoặc epoch đổi | Unknown outcome, noauto retry mutation, không đưa feedback/account cũ vào phiên mới |
| IMP-15 | GET và response/log leakage | Settings whitelist, changed-only response, no raw/hash/token trong URL/log/SSE/email |
| IMP-16 | UI default/dark/validation/google/mod/warned | Controls/ẩn form đúng artboard, keyboard/focus/aria-busy, không confirm dialog mới |

Các case trên là tiêu chí tương lai, chưa chạy runtime. Backend cần PostgreSQL integration để chứng minh row locks/rollback và query thật; FE cần kiểm cả hai theme/keyboard. Không thêm test phản chiếu cấu trúc tài liệu để giả có test nghiệp vụ.

## 11. Handoff, giới hạn và source decisions

SC-M01-017 không có GAP riêng còn chặn nghiệp vụ đổi password. Phần này đã đủ contract để agent triển khai khi foundation JWT/gate/shared encoder/notification queue sẵn sàng. Các thành phần này chưa có implementation chức năng trong source; phải viết thật, không stub success.

Các lựa chọn mới cho review: GET settings model tối thiểu, field/message error schema, Unicode code-point count, internal recipientRef context và notice payload. Chúng không tự phê duyệt yêu cầu mới hoặc đổi envelope ADR. Không áp GAP email link/OTP của auth-mail vào PASSWORD_CHANGED vì event này đã nằm trong M07. Hash algorithm/config phải dùng chung toàn user, không thêm giới hạn byte khiến FR8–64 Unicode bị từ chối ngầm.

Khi nghiệm thu, kiểm hai chiều: control→owner→mutation/return→UI; changed=true chỉ sau commit, thông báo chưa đọc lấy từ Notification, PENDING từ NotificationEmail, hasPassword/hasGoogle từ projection User. Không có output field nào lấy từ input client để giả authority.

## 12. QA và bằng chứng

| Hạng mục | Kết quả rà riêng 07/12/2026, revision2 |
|---|---|
| Nguồn | FR-M01 v1.10, FR-M07 v1.5, US/SC hiện hành, ADR/ARCH và actual source đã đọc; không cập nhật trạng thái duyệt nguồn |
| Scope | SC-M01-017 main M1–M2, đủ E1–E8 và9terminal rows; P01/L01 giữ nguyên, Google-only reject |
| UI | Đã đọc7artboard SCR-M01-07, gồm dark; SettingsPage hiện là placeholder, các component/method mới là proposed |
| Class tĩnh |2class client/server: control/state typed, read settings, signature cụ thể, repository/entity/notification owner; đã bỏ Outcome chung |
| Sequence |2sequence với tổng83 bước diễn giải, bao gồm GETsettings/PUTpassword, gate dừng, mapper, domain method, constructor Notification/Email và failure/commit |
| Render | `Verified 4 Mermaid sources and 4 referenced SVGs.` với Mermaid CLI12.2.0, render mới sau chỉnh caller mapper/gate |
| Walkthrough | `Checked 2 sequences. Updated 0 Markdown files.` với --check --require-authored |
| Trực quan | Đã xem4hình trên contact sheet nền tối và server sequence ảnh lớn; SVG nền trắng, không cắt đầu/cuối. Hình server rộng, bấm SVG gốc để zoom; bảng contract là phần đọc kèm |
| Links | 49 tham chiếu local/SVG đã kiểm tồn tại |
| Technical review | data.errors theo ApiExceptionHandler hiện có; mapper/gate đúng caller; lockUser→Session; không write/revokeSession; queue failure rollback toàn bộ; SSE sau commit không gây rollback giả |
| Code/runtime | Chưa viết production code, chưa chạy backend/DB/16ca IMP; cần implement shared encoder/JWT/gate và notification owner thật trước runtime acceptance |
| Bàn giao | verified_documentation, user review pending; revision này phục vụ gen code, không đồng nghĩa chức năng đã chạy |

Các lệnh kiểm chứng trên riêng folder `.agents/.gpt/system_analysis/output/class-design/user/change-password`:

```text
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow> --mmdc <Mermaid CLI 12.2.0>
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow> --check
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/sync_sequence_steps.py <flow> --check --require-authored
```

Không chạy lại generator batch để ghi đè revision đã rà riêng. Khi có phản hồi review, cập nhật trực tiếp design.md và render lại các sơ đồ thực sự thay đổi.


### Snapshot nguồn trọng yếu đọc ngày07/12/2026

| Nguồn | SHA-256 |
|---|---|
| [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [SettingsPage.tsx](../../../../../../../source/frontend/src/features/user/pages/SettingsPage.tsx) | `bc5ffdb0a2a279ed796791bb3a610afd9db38571b4397a585d09f4be8fee964e` |
| [User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java) | `8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc` |
| [NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java) | `168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8` |

