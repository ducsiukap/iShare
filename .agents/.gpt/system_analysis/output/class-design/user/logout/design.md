# Đăng xuất khỏi thiết bị hiện tại — thiết kế phục vụ triển khai

[Vietnamese Doc] — 06/12/2026. Module chủ trì: `user`; Thành viên 1. Một tài liệu cuối để gen code, kèm SVG; không tạo bộ ba tài liệu báo cáo. Chữ ký, DTO, port và state mới dưới đây là **thiết kế đề xuất để triển khai**, không khẳng định chúng đã có trong code. Người dùng đã yêu cầu triển khai liên tục luồng này.

## 1. Phạm vi và nguồn

Actor ACT-002/ACT-003 chọn Đăng xuất trên P01; hoặc BANNED bấm OK; hoặc từ chối chính sách rồi chọn Đăng xuất. Kết quả đầy đủ: row phiên P01 không còn, access/refresh P01 không dùng được, history trình duyệt P01 rỗng; row phiên L01 và trạng thái tài khoản/consent giữ nguyên. Hai nhánh E dùng cùng command, không tách thành ba tài liệu hay chạy nối tiếp.

Không bao gồm quản lý danh sách thiết bị, đăng xuất tất cả, đổi/reset mật khẩu, deactivation, logout khỏi tài khoản Google hoặc thu hồi Google grant. Google/email đều đang dùng phiên iShare nên đi cùng một cơ chế revoke.

- [FR-M01 v1.10 — Đã chốt; §5.5–5.7, §5.16; BR-M01-17/19/45](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M06 v1.5 — Đã chốt; FR-M06-05.10, BR-M06-20](../../../../../../../docs/specs/fr/FR-M06.md)
- [US-M01 skill 2.3 — Chờ duyệt; UC-M01-006](../../../../../../../docs/specs/us/US-M01.md)
- [SC-M01 skill 1.5 — Đang soạn; SC-M01-014 M1/M2, E1.1/E1.2, E2.1/E2.2 và ba hậu điều kiện](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [ARCH-001 v0.11 — §5.7.3/5.7.4, phiên và shared auth](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [ADR-001 — owner user/discovery/common](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-002 — controller/service/repository/entity](../../../../../../.claude/system_analysis/output/adr/ADR-002-four-layer-backend-modules.md)
- [ADR-003 Accepted — Q04/Q10/Q13/Q14, core SSE và tích hợp còn thiếu](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD ownership](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-M01 §6 — login_sessions, FK user_id; không có revoked_at](../../../../../../.claude/system_analysis/output/data-model/db/DB-M01.md)
- [Screen inventory v1.1 — SCR-SHARED-01/05 và SCR-M01-10](../../../../../../../docs/specs/design/screen-inventory.md)
- [Routes v1.1 — app shell, /banned, policy gate](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT v1.2 — AppHeader, Menu, Button, Toast, InlineAlert](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN v1.3 — menu tài khoản và guest shell](../../../../../../../docs/specs/design/DESIGN.md)
- [Code hiện có: cookie refresh cũ, logout finally clear, BroadcastChannel không scope](../../../../../../../source/frontend/src/shared/auth.ts)
- [Shared API hiện có — phải di chuyển sang envelope số của ADR](../../../../../../../source/frontend/src/shared/api.ts)
- [SSE provider hiện có — abort theo auth state, fetch/reconnect](../../../../../../../source/frontend/src/shared/sse.ts)
- [Menu hiện có — logout rồi navigate /](../../../../../../../source/frontend/src/app/layouts/AccountMenu.tsx)
- [AppGate hiện có — session.revoked đang clear không kiểm scope](../../../../../../../source/frontend/src/app/AppGate.tsx)
- [SearchPage placeholder — chưa có history store để gọi thật](../../../../../../../source/frontend/src/features/discovery/pages/SearchPage.tsx)
- [Entity có thật, chưa có revoke method/tombstone](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [User có quan hệ loginSessions, không xóa User khi logout](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [Bootstrap security, CSRF bật, Spring logout mặc định đã disable](../../../../../../../source/backend/src/main/java/vn/ishare/common/config/SecurityConfig.java)
- [Envelope có thật: code:int, message, data luôn xuất kể cả null](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [SSE core open/send theo user, chưa có session-aware close](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java)
- [Registry hiện có byUser, không có sid](../../../../../../../source/backend/src/main/java/vn/ishare/common/web/sse/SseConnectionRegistry.java)
- [Owner đọc flag, isOn(ConfigSwitchName)](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java)
- [Enum có thật MAINTENANCE_MODE](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/ConfigSwitchName.java)
- [Thiết kế login đã được người dùng review; tham chiếu session/gate, không tự đóng D01–D08](../login-and-access/design.md)

### 1.1 Bằng chứng và khác biệt với code hiện tại

| Đã xác minh trong checkout | Hệ quả thiết kế |
|---|---|
| `shared/auth.ts` gọi logout không Bearer, theo cookie cũ; finally clear bất kể HTTP lỗi; broadcast chuỗi logout không scope | Chuyển sang localStorage theo ADR Q14, credentials explicit; phân biệt remote revoked/unconfirmed; đồng bộ bằng epoch; không copy finally hiện có thành success |
| AccountMenu gọi logout rồi navigate `/`; SearchPage vẫn placeholder | Giữ đích guest `/` hiện có; cần triển khai history store thật, không gọi một clearHistory tưởng đã có |
| LoginSession không có revokedAt/status/history; User có collection sessions | DELETE đúng `id+user_id`; không tạo method entity revoke giả, không load collection toàn bộ; retention lịch sử là scope khác |
| SecurityConfig disable Spring logout mặc định, CSRF vẫn bật, chưa JWT/gate | Thêm explicit POST JSON endpoint và credential chain; permit transport không đồng nghĩa guest có quyền xóa session |
| SseService/Registry chỉ định danh user, không sid; AppGate nhận session.revoked rồi clear | Cần bổ sung session-aware integration; không dùng send(userId,session.revoked) để logout một thiết bị |
| Login design có đề xuất cho logout và điểm mở D08 về maintenance | Luồng này cụ thể hóa hợp đồng. Theo FR-M01-05.20/ARCH gate, non-ADMIN đang maintenance nhận 503; không tự mở ngoại lệ cleanup backend |

### 1.2 Đánh đổi đã chọn

| Chọn | Phương án khác | Chi phí/lý do |
|---|---|---|
| DELETE một row và DB gate mỗi protected request | Chỉ xóa token FE hoặc đợi JWT hết hạn | Cần query kiểm sid, nhưng token bị copy không dùng tiếp tới hết 1h; không cần blacklist JWT mới |
| Proof JWT còn hạn, fallback current refresh để revoke | Auto-refresh trước logout | Không phát thêm token/chạm rotation khi đang thoát; phải có logout verifier riêng và revalidate hash trong tx |
| Dọn local cả khi remote thất bại, hiển thị trạng thái chưa xác nhận | Giữ đăng nhập đến khi server trả 200 | Thoát dữ liệu trên trình duyệt sớm nhưng không bảo đảm revoke remote khi offline; không tuyên bố SC success; retry thủ công chỉ giữ proof memory |
| Scoped epoch và dùng chung Web Lock với refresh | Broadcast chuỗi logout không định danh | Thêm coordination nhưng tránh response/event cũ xóa phiên mới; không làm L01 logout |

## 2. Từ scenario tới boundary, control và owner

| SC step | Boundary/screen | Control riêng biệt | Vai trò | Operation, input → output | Owner và lý do |
|---|---|---|---|---|---|
| M1 | AccountMenu, SCR-SHARED-01 | Avatar mở menu | sub/out | Hiện menu từ SessionUser hiện có; không HTTP đọc thêm chỉ để logout | App shell dùng lại session |
| M1 | AccountMenu | Mục Đăng xuất | sub | logoutCurrent(credential snapshot) → LogoutResult | Session thuộc user; app auth phối hợp local cleanup |
| E1.1 | BannedBoundary, SCR-SHARED-05 | Nút OK | sub | Cùng logoutCurrent; không đòi ACTIVE | Không đổi trạng thái BANNED |
| E2.1 | PolicyBoundary, SCR-M01-10 | Nút Đăng xuất | sub | Cùng logoutCurrent; không yêu cầu consent P2.0 | Không insert/xóa consent |
| M2/E1.2/E2.2 | Guest app shell | Header Đăng nhập/Đăng ký, history rỗng | out | Revoke acknowledged + local reset → guest `/` | BE user xóa phiên; FE discovery xóa history; common đóng stream đúng phiên |
| IMP-LO-01/02 | LogoutFeedback đề xuất | Thông báo lỗi/trạng thái; Thử thu hồi lại | out/sub | retryRevoke(memory proof) → result mới | State kỹ thuật bổ sung cho lỗi chưa có FR, không tạo UC nghiệp vụ mới |

Không có input userId/sid/device picker, xác nhận logout hay nhập mật khẩu. Không lưu “đã từ chối policy” như consent mới. Cùng browser profile/origin có nhiều tab dùng chung record phiên được xem là P01; L01 là row phiên khác, không phải tab khác cùng record.

## 3. Thiết kế client

### 3.1 UI baseline và trạng thái

Đã đọc artboard SCR-SHARED-01 default/dark/guest/mod/admin, SCR-SHARED-05 default/dark/appeal-pending/appeal-rejected/appeal-expired, SCR-M01-10 default/dark (12 file). Menu tài khoản có tên/@username và mục Đăng xuất; guest không có mục này. Banned mọi trạng thái có OK; policy có Đồng ý và tiếp tục, Đăng xuất, Vô hiệu hóa. Không thêm trang logout riêng hoặc dialog xác nhận.

Dùng `AccountMenu`/`Menu`, `Button`, `Toast`/`InlineAlert` theo UI-KIT. Pending/timeout/cleanup-warning và retry là state triển khai đề xuất, không có artboard logout riêng: khóa double-submit, aria-busy, phản hồi có thể đọc bằng bàn phím/screen reader, không dùng disabled toàn app gây kẹt đường thoát.

| Owner | Visible prop/control typed | Event và dữ liệu |
|---|---|---|
| AccountMenu | logoutItem:MenuEntry, label:string i18n | onLogout; giữ menu các role theo UI baseline |
| BannedPage | okButton:Button | onOk; không gọi unban hoặc API appeal |
| PolicyConsentGate | logoutButton:Button | onLogout; tách khỏi onAccept/onDeactivate |
| LogoutFeedback | result:LogoutResult, retryButton:Button | Hiện kết quả phù hợp, onRetry chỉ revoke snapshot cũ |

| Owner | Hidden state/type | Init/nguồn | Update/reset và invariant |
|---|---|---|---|
| AuthStore | record:AuthRecord hoặc null, generation:number, status:authenticated/terminating/guest/cleanup_failed | bootstrap đọc ishare.auth.v1, shape validated | suspend tăng generation; response login/refresh cũ không apply khi generation không khớp |
| AuthRecord | epoch:string, auth:AuthView | random UUID khi login mới; refresh giữ epoch | Metadata FE, không gửi làm quyền BE; wrapper additive cần migrate key đang dùng trong login design |
| AuthCoordinator | inflight:Promise&lt;LogoutResult&gt; hoặc null | null | same-tab single-flight, clear finally; khóa ishare-refresh như baseline; login apply cũng phải dùng cùng khóa |
| AuthCoordinator | snapshot:LogoutSnapshot hoặc null, retryProof:LogoutSnapshot hoặc null | capture token pair hiện tại dưới lock | Chọn một proof; retry chỉ memory, hết hạn/unmount/reload/login mới thì xóa; không log/persist token |
| AuthChannel | message:{type,epoch}, listener | BroadcastChannel ishare-auth; storage removal fallback | Người nhận chỉ xử lý epoch hiện hành; không phát tiếp hoặc gọi BE lặp; listener cleanup |
| SseClient | AbortController, reconnect timer, epoch | stream hiện hành | suspend/clear phải abort và cancel timer; không reconnect/refresh phiên đang terminating |
| SearchHistoryStore | history:string[], registeredKeys:Set&lt;string&gt; | discovery sở hữu lịch sử browser | clearBrowserHistory xóa mọi history key của module, memory và popup; không xóa theme, locale hoặc draft ngoài scope |
| PrivateCache | ownerEpoch:string, query cache/subscriptions | dữ liệu phiên đang dùng | resetIfEpoch khi logout; response tới muộn không repopulate dữ liệu tài khoản cũ |
| LogoutFeedback | result, pendingRetry:boolean | kết quả coordinator | Không expose hash/raw token; logout mới/login mới xóa retryProof và message lỗi cũ |

State kỹ thuật: `remote=revoked` chỉ có 200 đúng envelope; mọi lỗi khác là `unconfirmed`. `local=cleared` chỉ khi token record/history đã được xóa bền và cache/stream đã dừng; storage lỗi là `failed`. `superseded` nghĩa epoch cũ đã bị thay bằng login mới: không xóa token/history của phiên mới hoặc navigate guest đè phiên mới. Logout của epoch cũ vẫn có thể revoke row cũ.

Thông báo đề xuất: remote chưa xác nhận + local sạch → “Đã thoát trên trình duyệt này. Chưa xác nhận kết thúc phiên trên máy chủ.”, có thử thu hồi lại nếu còn proof memory. Storage lỗi → “Chưa xóa được dữ liệu đăng nhập/lịch sử trên trình duyệt. Vui lòng thử lại.”; không coi là SUCCESS. Không tự tiếp tục dùng token lỗi cleanup; bootstrap phải kiểm lại BE khi mở lần sau.

### 3.2 Class diagram client

UML class biểu diễn module/type/hook React, không yêu cầu chuyển React sang class component. `LogoutProof` là union đúng một loại, hai field trong hình là hai lựa chọn, không cùng xuất hiện.

```mermaid
classDiagram
    direction TB
    namespace View {
      class AccountMenu {
        +logoutItem MenuEntry
        +onLogout() Promise~void~
      }
      class BannedPage {
        +okButton Button
        +onOk() Promise~void~
      }
      class PolicyConsentGate {
        +logoutButton Button
        +onLogout() Promise~void~
      }
      class LogoutFeedback {
        +result LogoutResult
        +retryButton Button
        +show(result) void
        +onRetry() Promise~void~
      }
    }
    namespace SharedAuth {
      class AuthCoordinator {
        -inflight Promise~LogoutResult~
        -retryProof LogoutSnapshot
        +logout() Promise~LogoutResult~
        +retryRevoke() Promise~LogoutResult~
        +runExclusive(task) Promise~LogoutResult~
      }
      class AuthStore {
        -record AuthRecord
        -generation number
        -status AuthStatus
        +captureForLogout() LogoutSnapshot
        +suspend(epoch) void
        +clearIfEpoch(epoch) LocalCleanupState
        +onScopedLogout(message) void
      }
      class UserApi {
        +logout(proof,signal) Promise~ApiResponse~
      }
      class SharedApi {
        +fetchLogout(proof,signal) Promise~ApiResponse~
      }
      class SseClient {
        -controller AbortController
        +stopIfEpoch(epoch) void
      }
      class AuthChannel {
        +publish(message) void
        +subscribe(handler) void
      }
    }
    namespace OwnerCleanup {
      class SearchHistoryStore {
        +clearBrowserHistory() void
      }
      class PrivateCache {
        +resetIfEpoch(epoch) void
      }
    }
    namespace Types {
      class AuthRecord {
        +epoch string
        +auth AuthView
      }
      class LogoutSnapshot {
        +epoch string
        +proof LogoutProof
        +fallbackRefresh string
      }
      class LogoutProof {
        +bearer string
        +refreshToken string
      }
      class LogoutResult {
        +remote revoked_or_unconfirmed
        +local cleared_or_failed_or_superseded
      }
    }
    AccountMenu --> AuthCoordinator
    BannedPage --> AuthCoordinator
    PolicyConsentGate --> AuthCoordinator
    LogoutFeedback --> AuthCoordinator
    AuthCoordinator --> AuthStore
    AuthCoordinator --> UserApi
    UserApi --> SharedApi
    AuthCoordinator --> SseClient
    AuthCoordinator --> AuthChannel
    AuthCoordinator --> SearchHistoryStore
    AuthCoordinator --> PrivateCache
    AuthCoordinator --> LogoutFeedback
    AuthStore o-- AuthRecord
    AuthCoordinator o-- LogoutSnapshot
    LogoutSnapshot *-- LogoutProof
    AuthCoordinator --> LogoutResult
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server và persistence

Java package `vn.ishare`; signatures bổ sung là proposed. Không cần workflow module vì chỉ ghi bảng owner user, common stream là transport cleanup sau commit, không là nghiệp vụ ghi module khác.

| Package/lớp | Hợp đồng và triển khai |
|---|---|
| user.controller.AuthController | logout(LogoutCredentials):ResponseEntity&lt;ApiResponse&lt;Void&gt;&gt;; mapping POST, shape binding, không tự xóa DB |
| user.security.LogoutCredentialResolver | resolve(headers,LogoutRequest?):LogoutCredentials; đúng một Bearer hoặc refreshToken; cả hai/shape sai → 400 |
| user.service.interfaces.SessionLogoutService / impl.SessionLogoutServiceImpl | logout(credentials):void; verify proof, gọi bean SessionService tx, sau proxy commit gọi stream cleanup; không đặt @Transactional bao coordinator |
| user.security.LogoutProofVerifier | verify(credentials):VerifiedLogoutProof; JWT decoder hiện hành signature/iss/aud/exp/positive sub+sid, hoặc hash lookup refresh; không tin JWT chưa verify |
| user.service.interfaces.SessionService / impl.SessionServiceImpl | revokeCurrent(proof):RevokedSession, @Transactional; lock User → LoginSession, revalidate proof, conditional DELETE một sid |
| user.repository.UserRepository | findByIdForUpdate(userId):Optional&lt;User&gt;; PESSIMISTIC_WRITE; không sửa field User |
| common.service.interfaces.FeatureSwitchService (đã có) | isOn(ConfigSwitchName.MAINTENANCE_MODE):boolean; user gọi owner service, không truy repository cấu hình |
| user.repository.LoginSessionRepository | lookupOwnerByRefreshHash(hash):Optional&lt;SessionOwner&gt;; findByIdAndUserIdForUpdate; deleteByIdAndUserId trả affected rows; SQL chi tiết dưới |
| user.entity.LoginSession/User | Dùng mapping hiện có; không new entity, không gọi changeUser hoặc User collection remove gây hydrate graph; không thêm revokedAt/revoked enum |
| common.service.interfaces.AuthenticatedStreamService (đề xuất) | closeSession(userId,sid):void; tích hợp auth/session metadata với core SSE, chỉ đóng đúng sid sau commit; chưa có trong core |
| user.service.interfaces.SessionAccessService (đề xuất, login integration) | activeSessions(Set&lt;SessionKey&gt;,Instant):Set&lt;SessionKey&gt;; SessionKey(userId,sid); owner query batch theo cặp, chỉ trả phiên đủ gate/expiry để common dùng khi admission/dispatch; không trả entity/token |
| common ApiResponse/ApiExceptionHandler/ApiResponseWriter | Numeric envelope, exception thoát service/controller; filter errors dùng writer; không businessCode chuỗi trên wire |

| Repository operation | SQL/lock tương đương và result |
|---|---|
| lookupOwnerByRefreshHash | SELECT id,user_id,refresh_expires_at FROM login_sessions WHERE refresh_token=:hash; scalar projection, không fetch User; kiểm hash unique khi migration, nếu nhiều row fail closed |
| findByIdForUpdate | SELECT ... FROM users WHERE id=:userId FOR UPDATE; cùng lock order với refresh/revokeAll |
| findByIdAndUserIdForUpdate | SELECT ... FROM login_sessions WHERE id=:sid AND user_id=:userId FOR UPDATE; hydrate LoginSession implicit, không load User/loginSessions |
| deleteByIdAndUserId | DELETE FROM login_sessions WHERE id=:sid AND user_id=:userId; 0/1 row. Bulk query owner user, không JPQL delete entity rồi cascade. Persistence context này không dùng lại managed LoginSession sau DELETE |

Thực thể tham gia: User.id/status chỉ đọc; LoginSession.id/device/accessExpiresAt/refreshToken/refreshExpiresAt và FK user_id; quan hệ User 1 — 0..* LoginSession. `refresh_token` chứa hash theo ARCH, không raw. Không có bảng session history/revoked tombstone hiện tại; không tự thêm retention/history trong luồng này. PK sid không tái sử dụng; migration/code phải giữ invariant này. Chỉ JWT có chữ ký còn hạn cho phép xác nhận idempotent row đã vắng, không cần lưu token cũ cho logout.

### 4.1 Class diagram server

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class AuthController {
        +logout(credentials) ApiResponse~Void~
      }
      class LogoutCredentialResolver {
        +resolve(headers,body) LogoutCredentials
      }
      class ApiResponse {
        +code int
        +message String
        +data Void
      }
    }
    namespace Service {
      class SessionLogoutService {
        <<interface>>
        +logout(credentials) void
      }
      class SessionLogoutServiceImpl {
        +logout(credentials) void
      }
      class LogoutProofVerifier {
        +verify(credentials) VerifiedLogoutProof
      }
      class SessionService {
        <<interface>>
        +revokeCurrent(proof) RevokedSession
      }
      class SessionServiceImpl {
        +revokeCurrent(proof) RevokedSession
      }
      class AuthenticatedStreamService {
        <<proposed common port>>
        +closeSession(userId,sid) void
      }
      class FeatureSwitchService {
        <<interface existing>>
        +isOn(name) boolean
      }
    }
    namespace Repository {
      class UserRepository {
        +findByIdForUpdate(userId) Optional~User~
      }
      class LoginSessionRepository {
        +lookupOwnerByRefreshHash(hash) Optional~SessionOwner~
        +findByIdAndUserIdForUpdate(sid,userId) Optional~LoginSession~
        +deleteByIdAndUserId(sid,userId) int
      }
    }
    namespace Entity {
      class User {
        +id Long
        +status UserStatus
        +role UserRole
      }
      class LoginSession {
        +id Long
        +device String
        +refreshToken String
        +accessExpiresAt Instant
        +refreshExpiresAt Instant
      }
    }
    namespace SecurityTypes {
      class TokenHasher {
        +hash(raw) String
      }
      class LogoutCredentials {
        +bearer String
        +refreshToken String
      }
      class VerifiedLogoutProof {
        +userId long
        +sid long
        +kind JWT_or_REFRESH
        +refreshHash String
        +expiresAt Instant
      }
      class RevokedSession {
        +userId long
        +sid long
        +affectedRows int
      }
    }
    AuthController --> LogoutCredentialResolver
    AuthController --> SessionLogoutService
    AuthController --> ApiResponse
    SessionLogoutServiceImpl ..|> SessionLogoutService
    SessionLogoutServiceImpl --> LogoutProofVerifier
    SessionLogoutServiceImpl --> SessionService
    SessionLogoutServiceImpl --> AuthenticatedStreamService
    SessionServiceImpl ..|> SessionService
    SessionServiceImpl --> UserRepository
    SessionServiceImpl --> LoginSessionRepository
    SessionServiceImpl --> FeatureSwitchService
    LogoutProofVerifier --> TokenHasher
    LogoutProofVerifier --> LoginSessionRepository
    LogoutProofVerifier --> VerifiedLogoutProof
    LogoutCredentialResolver --> LogoutCredentials
    SessionServiceImpl --> RevokedSession
    UserRepository --> User
    LoginSessionRepository --> LoginSession
    User "1" -- "0..*" LoginSession : owns
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)


## 5. Hợp đồng HTTP và security

```typescript
type ApiResponse<T> = { code:number; message:string; data:T }
type LogoutProof = { kind:'JWT'; bearer:string } | { kind:'REFRESH'; refreshToken:string }
type LogoutRequest = { refreshToken:string }
type AuthRecord = { epoch:string; auth:AuthView } // AuthView lấy từ login design
type LogoutSnapshot = { epoch:string; proof:LogoutProof; fallbackRefresh?:string }
type LocalCleanupState = 'cleared'|'failed'|'superseded'
type LogoutResult = { remote:'revoked'|'unconfirmed'; local:'cleared'|'failed'|'superseded' }
type AuthMessage = { type:'LOGOUT_STARTED'|'LOGOUT_FINISHED'; epoch:string }
```

`POST /api/v1/auth/logout`, BE origin cấu hình; Authorization Bearer khi access còn hạn, **không có JSON body**; khi access hết hạn thì bỏ Authorization và gửi JSON `{refreshToken}`. FE `credentials:'omit'`, không refresh cookie; POST JSON cần Content-Type khi có body. Không nhận userId/sid/device ở query/body; userId/sid từ JWT verified hoặc lookup hash owner. Nếu JWT hết hạn trên đường truyền, caller có thể thử đúng một lần bằng refresh snapshot vẫn còn, chỉ trên 401; đây là thử revoke bằng proof khác, không gọi /refresh. Sequence trình bày lỗi tổng quát; retry này thuộc IMP-LO-04.

Transport endpoint phải đi tới logout verifier ngay cả khi Bearer đã expired/row absent. Cấu hình matcher riêng `POST /auth/logout` cho resolver, không bị generic JWT filter từ chối trước fallback hoặc generic AccountGate đòi consent. Có thể security chain/matcher riêng với resolver trong controller; không bật Spring mặc định `/logout`, không blanket permit `/auth/**`. Đây không phải bypass quyền: mọi thao tác DELETE đều cần proof được server verify.

| Kết quả | JSON và tác động |
|---|---|
| 200 | `{"code":200,"message":"Đăng xuất thành công","data":null}` sau commit; JWT hợp lệ và sid đã vắng cũng 200; không phân biệt deleted/already absent |
| 400 | numeric envelope; body/header proof không đúng một loại, malformed JSON; không DELETE |
| 401 | Không có/invalid/expired proof hoặc refresh đã rotate/không còn row; không khẳng định đã revoke. Không lộ user/sid/hash |
| 503 | Maintenance với non-ADMIN theo FR/ARCH, hoặc dịch vụ chưa sẵn sàng; không DELETE; FE vẫn cleanup local và báo chưa xác nhận |
| 5xx | DB/commit lỗi; không chạy stream hook trước commit. FE không suy rollback chỉ dựa mất kết nối |

Response `Cache-Control:no-store`; code khớp HTTP status, data luôn xuất kể cả null; không 204 có envelope, không ProblemDetail/string businessCode hoặc so câu message. 200 không phát token mới, không sửa expiry.

JWT proof phải được verify issuer/audience/key/algorithm/expiry như login, không dùng decode-only; role trong JWT không cấp ADMIN bypass: maintenance đọc role hiện hành DB dưới User lock. BANNED, NONE/EMAIL_VERIFIED và policy pending vẫn được logout theo quyền phiên; không bắt trả về setup/policy trước khi thoát. DEACTIVATED/DELETED có sid đã revoke thì JWT proof còn hạn vẫn xác nhận idempotent absence, không kích hoạt lại tài khoản.

SecurityConfig bootstrap đang CSRF bật: khi code chuỗi API Bearer/body-token stateless, cần cấu hình CSRF cho đúng endpoint/token transport như login integration; không vô hiệu hóa CORS hoặc dùng cookie làm fallback. CORS exact allowed FE origins, Authorization/Content-Type theo config hiện có. Không log request body/Authorization, không echo token trong exception.

## 6. Thứ tự thực thi, concurrency và side effect

### 6.1 Thu hồi đúng row

1. Controller/resolver kiểm shape, chuyển credentials vào SessionLogoutService; auth transport không bị gate BANNED/policy chặn đường thoát.
2. Verifier tạo VerifiedLogoutProof: JWT sub+sid đã xác minh, hoặc hash → projection owner/sid. Refresh lookup ban đầu chưa quyết định quyền cuối. Không có proof hợp lệ → 401, không tx ghi.
3. Gọi SessionService qua transactional proxy: khóa User theo userId rồi khóa LoginSession theo sid+userId. Đọc role hiện hành để áp maintenance. User đã vắng chỉ JWT proof còn hạn được xác nhận absence; refresh cần row thật.
4. Revalidate `now < proof.expiresAt`; refresh còn row, `storedHash == proof.hash` và `now < refreshExpiresAt`; nếu đổi/hết hạn trả 401 trước DELETE. JWT không yêu cầu session row còn để idempotent nhưng phải giữ verified owner/sid/expiry. Không cho client chọn một sid khác.
5. Conditional DELETE đúng một sid; 0/1 result nội bộ. Proxy commit thành công mới trả RevokedSession; persistence/commit exception thoát ra advice, không swallow lỗi để trả 200.
6. Ngoài transaction, closeSession(userId,sid) và xử lý lỗi cleanup riêng; HTTP 200 thể hiện DB revoke đã commit, không là ack mọi socket client đã nhận/đóng.
7. Mọi protected HTTP/refresh sau commit kiểm sid tồn tại+owner; access JWT ký hợp lệ còn hạn cũng 401 nếu row đã mất. Không coi chữ ký JWT tự đủ để truy cập. Request đã bắt đầu/được authorize trước thời điểm commit không bị thu hồi hồi tố; write nhạy cảm cần recheck dưới cùng User lock tại transaction của nó.

### 6.2 Đua refresh/logout và login mới

FE dùng cùng lock `ishare-refresh` của login baseline cho refresh/logout/login apply. Capture record mới nhất sau lấy khóa; suspend tăng generation và các tab cùng epoch dừng refresh. Network timeout 10s là cấu hình đề xuất để không giữ Web Lock vô hạn. Hết timeout chỉ abort đợi FE, không chứng minh server đã ngừng DELETE.

BE khóa cùng thứ tự User → Session. Nếu refresh commit trước, logout JWT còn hạn xóa cùng sid dù hash vừa đổi; refresh-token proof cũ bị reject và không xóa nhầm phiên mới. Nếu logout commit trước, refresh tái lookup không có row và trả 401, không tạo lại session. Nếu trình duyệt không hỗ trợ Web Locks, vẫn dùng generation/epoch + in-tab single-flight/BroadcastChannel; không hứa exactly-once cross-tab, DB quyết định an toàn, lỗi remote unconfirmed xử lý như §3.

`AuthRecord` bổ sung epoch là metadata mới so với login doc; cập nhật reader/writer của auth record thống nhất trong lần code. Refresh giữ epoch; login mới tạo epoch khác. Trước clear record/history/navigation phải so epoch hiện tại dưới cùng lock. Event/response epoch cũ không xóa record hoặc cache của login mới. Storage event removal chỉ dọn tab đang dùng đúng epoch của oldValue; không dùng removeItem không điều kiện. Nếu không có record nhưng tab còn cache epoch cũ thì vẫn dọn cache/history. Never `localStorage.clear()`.

### 6.3 Lỗi mạng, retry và local cleanup

Không có distributed transaction giữa DB và browser. 200 hợp lệ + token/history cleanup đạt mới thỏa đầy đủ hậu điều kiện SC. DB rollback → remote unconfirmed; mất đáp ứng sau DB commit cũng unconfirmed dù thực tế row có thể đã mất. FE dừng private view/stream và xóa token record sau kết quả/timeout để không tự đăng nhập lại; retryProof chỉ memory, tách khỏi AuthStore và không được apiFetch/refresh dùng lại.

Nếu capture không có credential (guest sẵn hoặc tab khác vừa xóa), bỏ HTTP call và chỉ cleanup epoch cũ còn ở memory; không gửi body rỗng rồi coi 401 là revoke thành công. Có thể giữ thông báo guest bình thường nhưng không ghi remote=revoked khi không có ack. Bản thân luồng SC có tiền điều kiện P01 có phiên.

Retry thủ công gửi lại logout snapshot, không tạo session mới hoặc gọi refresh. JWT còn hạn xác nhận idempotent row vắng → 200; nếu chỉ refresh đã vắng thì 401 không đủ chứng minh request trước thành công. Khi mất/reload retryProof không có bảo đảm thu hồi remote; cần báo trạng thái đúng, không lưu durable queue chứa secret chỉ để che giới hạn offline. Search history cleanup và local record deletion phải có try/catch riêng để một lỗi không bỏ qua cleanup khác; memory luôn về trạng thái chặn dùng phiên cũ. Storage bị cấm/ghi lỗi là partial failure và không tích runtime SUCCESS.

Không khởi phát Notification/NotificationEmail, audit moderation/admin, đổi policy, đổi User.status, điểm hoặc tác động group. FR không yêu cầu thông báo đăng xuất; không tạo side effect nghiệp vụ mới.

### 6.4 SSE phải gắn sid, không fan-out logout theo user

Dependency bắt buộc để gen code tích hợp: thêm session metadata cho authenticated stream, port `AuthenticatedStreamService.closeSession(userId,sid)` và index theo cặp owner/sid. Core hiện chỉ byUser nên đây là **việc phải triển khai**, không gọi method tưởng đã có.

closeSession phải đánh connection không còn dispatchable, bỏ pending queue, remove registry đúng sid rồi complete emitter ngoài registry lock; không close mọi connection của user, không giữ DB lock trong socket I/O. Kết nối L01 không bị thay đổi. Không bắt buộc gửi session.revoked; client P01 chủ động abort, tab khác sync bằng epoch. Nếu dùng event đó trong tương lai phải scoped sid và FE kiểm đúng sid/epoch; event user-wide hiện có không phù hợp cho self logout.

Đóng stream sau commit còn race với kết nối đang mở: stream admission phải bind userId/sid đã xác thực rồi recheck owner SessionAccessService trước khi activate; nếu revoke xảy ra giữa các bước phải close, không để connection mới thoát cleanup. Session validity phải được kiểm khi reconnect và trước dispatch business frame qua service owner (batch theo các sid khác nhau để tránh query mỗi recipient frame); lỗi xác minh thì không dispatch. Cơ chế này cũng bảo vệ khi post-commit cleanup hook lỗi; cần retry cleanup ngắn hạn và metric, không rollback DB hoặc trả 500 sau commit. Payload đã ra socket trước revoke không thể lấy lại; không cam kết thu hồi hồi tố hoặc delivery exactly-once. Chi tiết HTTP stream/core thay đổi được triển khai cùng common security integration, không SQL user từ common registry.

## 7. Sequence client

Ba entry dùng chung phần thân; nhánh lỗi kỹ thuật được ghi IMP riêng, không thêm vào SC nguồn. Mỗi message đánh số có giải thích ngay dưới ảnh.

```mermaid
sequenceDiagram
    autonumber
    actor A as Chủ tài khoản
    participant V as Menu hoặc Banned hoặc PolicyGate
    participant C as AuthCoordinator
    participant T as AuthStore
    participant E as SseClient
    participant U as UserApi
    participant H as SharedApi
    participant S as Server
    participant D as SearchHistoryStore
    participant P as PrivateCache
    participant B as AuthChannel
    participant F as LogoutFeedback
    A->>V: Chọn Đăng xuất hoặc OK
    V->>C: logout()
    C->>C: runExclusive and single-flight
    C->>T: captureForLogout()
    T-->>C: LogoutSnapshot
    C->>T: suspend(epoch)
    C->>E: stopIfEpoch(epoch)
    C->>B: publish(LOGOUT_STARTED,epoch)
    C->>U: logout(proof,signal)
    U->>H: fetchLogout(proof,signal)
    H->>S: POST /api/v1/auth/logout
    alt HTTP 200 envelope hợp lệ
    S-->>H: code 200, data null
    H-->>U: valid acknowledgement
    U-->>C: remote revoked
    else 400 hoặc 401 hoặc 503 hoặc 5xx hoặc mất đáp ứng
    S-->>H: error or no observable response
    H-->>U: typed failure or network error
    opt HTTP 401 and captured fallback refresh is available
    U->>H: fetchLogout(refreshProof,signal)
    H->>S: POST logout with refreshToken body only
    S-->>H: 200 acknowledgement or failure
    H-->>U: final fallback outcome
    end
    U-->>C: revoked if fallback 200, otherwise unconfirmed
    end
    C->>T: clearIfEpoch(epoch)
    T-->>C: cleared or failed or superseded
    C->>P: resetIfEpoch(epoch)
    C->>D: clearBrowserHistory() when not superseded
    D-->>C: cleared or storage failure
    C->>B: publish(LOGOUT_FINISHED,epoch)
    C->>F: show(LogoutResult)
    F-->>V: render guest home or cleanup warning
    V-->>A: Guest hoặc kết quả cần thử lại
```

[![Sequence client — logout và kết quả thu hồi](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Chủ tài khoản khởi phát M1, E1.1 hoặc E2.1; mỗi lần chỉ có một đường vào và không cần nhập lại mật khẩu.
2. Boundary gọi cùng một coordinator, tránh việc ba màn hình có ba cách xóa phiên hoặc vô tình gọi revokeAll.
3. Coordinator dùng cùng khóa ishare-refresh với refresh/login apply để đọc snapshot mới nhất, gộp double-click trong tab và không đua refresh.
4. Snapshot lấy epoch và proof của phiên hiện tại, không lấy userId hoặc sid từ URL/menu; proof chỉ giữ trong memory cho request này.
5. Store trả access JWT hoặc refresh raw nếu access hết hạn; epoch chỉ dùng bảo vệ local state, không phải chứng cứ xác thực backend.
6. Store tăng generation và chặn request/refresh mới của epoch đang thoát, để response cũ không khôi phục phiên trong lúc logout.
7. Client abort stream và timer reconnect của phiên đang thoát ngay, không đợi server để tiếp tục nhận dữ liệu riêng tư.
8. Tab khác cùng browser profile dừng hoạt động cho cùng epoch; message không chứa token và không áp dụng sang phiên login mới.
9. UserApi nhận đúng một proof đã capture và signal timeout, không tự lấy một token mới của phiên khác sau khi logout bắt đầu.
10. SharedApi chọn transport logout chuyên biệt: không auto-refresh, không replay protected mutation, origin BE theo cấu hình.
11. Request dùng Bearer còn hạn hoặc body refreshToken, credentials omit; không gửi cả hai và không gửi userId/device selector.
12. Server chỉ trả 200 sau commit thu hồi đúng sid hoặc xác nhận sid đó đã vắng bằng JWT proof hợp lệ; L01 không bị xóa.
13. HTTP client kiểm code bằng status và data null, không so message và không nhầm HTML/login redirect thành logout thành công.
14. Coordinator ghi remote=revoked, phân biệt chứng cứ backend với việc chỉ dọn localStorage.
15. Nhánh này bao gồm rollback DB, bảo trì, proof không còn current hoặc mất mạng sau commit; FE không biết backend đã thu hồi hay chưa.
16. Transport giữ HTTP status nếu có; không tự gọi refresh để cấp thêm token khi người dùng đang muốn kết thúc phiên.
17. Chỉ khi lần đầu dùng JWT và nhận 401, UserApi có thể thử một lần bằng refresh của cùng snapshot; không đọc token của login mới và không gọi refresh endpoint.
18. Lần thử proof khác bỏ Authorization; backend vẫn hash lookup/revalidate current refresh và chỉ revoke row mà proof đó chứng minh.
19. 200 xác nhận revoke, còn hash đã rotate/mất hoặc network error vẫn không đủ chứng cứ remote success.
20. HTTP helper kiểm envelope như lần đầu; không retry thêm sau lần này và không phát access/refresh mới.
21. Coordinator nhận kết quả cuối; giữ proof memory nếu cần thử thu hồi thủ công, không ghi queue chứa token xuống storage.
22. Sau kết quả hoặc timeout, xóa record nếu vẫn là epoch cũ; login mới ở tab khác không bị response logout muộn xóa nhầm.
23. Store báo xóa bền thành công, lỗi storage hoặc phiên đã thay thế; không báo local cleared khi removeItem thất bại.
24. Cache riêng tư, subscriptions và response handlers của epoch cũ bị hủy; cache của login mới được giữ nguyên nếu epoch đã thay thế.
25. Discovery owner xóa mọi history key đã đăng ký của browser và state memory; không localStorage.clear để tránh mất theme/ngôn ngữ hoặc token của login mới.
26. Kết quả dọn lịch sử là điều kiện hậu kiểm riêng, lỗi phải hiện cho người dùng và không được coi SC success đầy đủ.
27. Các tab cùng epoch dọn cache/history, tắt stream và về guest; tab khác epoch bỏ qua, không gọi lại backend logout tạo vòng lặp.
28. Feedback phân biệt revoked+cleared với remote unconfirmed/local failed; message đề xuất được ghi tại §3, không tuyên bố đã thu hồi khi lỗi mạng.
29. Nếu local đã dọn, navigate replace về / và dùng guest shell; nếu cleanup bền lỗi thì chặn app với cảnh báo thay vì hiển thị thành công giả.
30. Actor thấy kết quả cuối; bản consent và trạng thái tài khoản vẫn giữ nguyên, lần login sau còn phải đồng ý P2.0 nếu chưa có consent.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

Sequence bắt đầu ở controller sau shape binding, phần filter/credential transport ở §5. Các guard maintenance và proof expiry phải áp như §5–6; hình tập trung vào proof → lock → DELETE → commit và failure path thật.

```mermaid
sequenceDiagram
    autonumber
    participant C as AuthController
    participant L as SessionLogoutServiceImpl
    participant V as LogoutProofVerifier
    participant R as LoginSessionRepository
    participant T as SessionService transactional proxy
    participant I as SessionServiceImpl
    participant U as UserRepository
    participant F as FeatureSwitchService
    participant E as LoginSession
    participant S as AuthenticatedStreamService
    C->>L: logout(credentials)
    L->>V: verify(credentials)
    opt Proof là refresh token
    V->>R: lookupOwnerByRefreshHash(SHA256(raw))
    R-->>V: SessionOwner or empty
    end
    V-->>L: VerifiedLogoutProof or 401
    break Invalid proof
    L-->>C: 401, no writes
    end
    L->>T: revokeCurrent(proof)
    T->>I: begin transaction and invoke
    I->>U: findByIdForUpdate(proof.userId)
    U-->>I: managed User or absent
    I->>F: isOn(MAINTENANCE_MODE)
    F-->>I: maintenance boolean
    break Maintenance and current DB role is not ADMIN
    I-->>T: service unavailable, no delete
    T-->>L: rollback and propagate 503
    L-->>C: 503 envelope via advice
    end
    I->>R: findByIdAndUserIdForUpdate(sid,userId)
    R-->>I: managed LoginSession or absent
    opt Session tồn tại
    I->>E: getRefreshToken and getRefreshExpiresAt
    E-->>I: current hash and expiry
    end
    break Refresh no longer current or expired or proof expired
    I-->>T: authentication exception, no delete
    T-->>L: rollback and propagate 401
    L-->>C: 401 safe envelope via advice
    end
    I->>R: deleteByIdAndUserId(sid,userId)
    R-->>I: affectedRows 0 or 1, or persistence exception
    alt Persistence hoặc commit lỗi
    I-->>T: exception or result before failing commit
    T-->>L: rollback exception
    L-->>C: mapped 5xx, no stream hook
    else Commit thành công
    I-->>T: RevokedSession(userId,sid,count)
    T->>T: commit transaction
    T-->>L: committed RevokedSession
    L->>S: closeSession(userId,sid)
    S-->>L: closed or cleanup failure
    L-->>C: completed, no body payload
    C->>C: construct ApiResponse(200,message,null)
    end
```

[![Sequence server — thu hồi một phiên và rollback](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller nhận credentials đã kiểm shape từ dedicated logout path; resolver không tin userId/sid tự khai và không chạy AccountGate chặn BANNED/policy trước đường thoát.
2. Verifier chọn JWT còn hạn hoặc current refresh, kiểm chữ ký/issuer/audience/expiry nếu JWT; chỉ owner lookup bằng hash nếu refresh.
3. Đọc projection userId/sid/expiry để xác định thứ tự lock; đây chưa phải quyết định cuối vì hash có thể vừa rotate.
4. Projection không hydrate User graph và không trả hash/raw token cho client; empty là proof không xác thực được, không suy ra mọi phiên đã bị thu hồi.
5. JWT proof chứa userId/sid đã ký; refresh proof chứa current hash cần tái kiểm dưới khóa. Không có proof hợp lệ thì không xóa row.
6. Request kết thúc trước transaction; advice/envelope trả lỗi an toàn. FE chỉ dọn local và ghi remote unconfirmed.
7. Coordinator gọi service qua bean proxy khác, không tự gọi method @Transactional trong cùng instance khiến mất transaction.
8. Proxy mở transaction owner user. Các lock và conditional delete diễn ra trong cùng transaction này.
9. Khóa User trước LoginSession để serialize cùng refresh/password reset/revoke; không khóa user khác hoặc lock theo device metadata.
10. ORM hydrate entity implicit. Nếu User đã vắng, FK bảo đảm không còn session thuộc User; chỉ JWT proof hợp lệ mới xác nhận vắng idempotently.
11. SessionService đọc trạng thái bảo trì qua owner service đã có, không query repository config từ user hoặc dùng public config FE làm quyền.
12. Kết quả dùng cùng role hiện hành dưới User lock để quyết định guard; snapshot flag có thể đổi ngay sau lần đọc như mọi gate request.
13. User lock cung cấp role hiện hành để áp maintenance theo FR; JWT claim ADMIN cũ không được cấp ngoại lệ.
14. Proxy giải phóng khóa không ghi phiên, giữ nguyên L01 và không đóng stream backend.
15. FE vẫn dọn local nhưng remote là unconfirmed; không mở ngoại lệ logout backend trong bảo trì khi nguồn chưa cho phép.
16. Đọc đúng cặp owner+session, không query toàn bộ user.loginSessions và không dùng repository module khác.
17. Session entity có expiry/current hash khi còn tồn tại; absence với JWT proof vẫn có thể trả idempotent success, absence với refresh proof không tái xác thực được.
18. Trường hash/expiry được đọc bởi caller để revalidate refresh proof dưới lock; JWT path không cần refresh và không thay đổi các field.
19. Đây là getter trên managed entity có thật, không vẽ revoke() hoặc revokedAt giả khi entity chỉ hỗ trợ xóa row.
20. Hash/expiry mismatch hoặc JWT hết hạn trước tái kiểm thì kết thúc không ghi; không xóa phiên vừa rotate bằng một refresh cũ.
21. Proxy rollback và giải phóng khóa; coordinator không chạy hook đóng stream khi transaction bị từ chối.
22. Controller/advice giữ remote unconfirmed ở FE; không trả affectedRows hoặc phân biệt tài khoản khác cho người gọi.
23. Direct conditional DELETE chỉ tác động một sid. Không gọi deleteByUserId/revokeAll hoặc remove User làm ảnh hưởng L01.
24. Số row là internal result; row 0 với JWT hợp lệ nghĩa sid mục tiêu đã vắng, còn exception phải rollback.
25. Service có thể trả trước khi proxy commit, vì vậy chưa được gửi HTTP 200 hoặc phát side effect tại đây.
26. Proxy rollback DELETE và giải phóng khóa; nếu lỗi commit có kết quả không xác định ở tầng transport thì phải ghi rõ không chứng minh committed.
27. Lỗi thoát coordinator tới advice, không trực tiếp gọi ApiExceptionHandler như service và không đóng stream của phiên chưa commit revoke.
28. Result nội bộ chỉ cung cấp định danh cho hook đúng phiên; không trả credential, User entity hoặc collection sessions.
29. DELETE bền sau commit, access và refresh của P01 không còn vượt DB gate; thiết bị L01 vẫn có row riêng.
30. Chỉ lúc transactional proxy trả bình thường coordinator mới biết revoke đã commit để chạy cleanup stream.
31. Port session-aware đề xuất hủy queue/kết nối đúng sid sau commit; tuyệt đối không broadcast session.revoked theo user tới mọi thiết bị.
32. Transport cleanup lỗi không thể rollback DB đã commit; phải log không secret, metric/retry cleanup có giới hạn và kiểm session trước dispatch/reconnect như §6.4.
33. Coordinator trả thành công sau commit; post-commit cleanup thất bại không đổi thành 500 khiến FE tưởng revoke chưa thực hiện.
34. Controller tạo envelope đúng numeric code/status và Cache-Control no-store; không trả access/refresh hoặc affectedRows.

<!-- sequence-steps:authored:end -->


## 9. Truy vết nghiệp vụ và hậu điều kiện

| Nguồn/path | Điều kiện thực hiện | HTTP/result | DB/side effect | UI/kết quả cuối |
|---|---|---|---|---|
| SC-M01-014 M1→M2 | P01 đang login, L01 row riêng, history=[đạo hàm,hình học] | 200 data null + cleanup đạt | DELETE P01, giữ L01; không sửa User/consent, stream chỉ P01 | Guest `/`, token/history P01 rỗng; M2 SUCCESS |
| SC-M01-014 E1.1→E1.2 | User BANNED bấm OK; trạng thái appeal bất kỳ trên screen | Cùng endpoint, không gate ACTIVE | DELETE P01; User vẫn BANNED, ban/appeal không đổi; L01 giữ | Guest, history rỗng; E1.2 SUCCESS |
| SC-M01-014 E2.1→E2.2 | Chưa consent P2.0, chọn logout | Không đòi consent mới rồi mới gọi logout | DELETE P01, không insert/xóa policy consent; L01 giữ | Guest, history rỗng; lần login/mở sau vẫn hỏi P2.0; E2.2 SUCCESS |
| FR-M01-07.01/02; BR-M01-17 | Kiểm token P01 sau logout và token L01 | P01 protected+refresh 401; L01 vẫn theo gate riêng | Không delete theo user/device string | Không broadcast làm L01 guest |
| FR-M06-05.10; BR-M06-20 | Browser có history keys/memory/dropdown | clearBrowserHistory không cần API discovery | Chỉ browser P01; không xóa dữ liệu BE/theme/locale | History và gợi ý lịch sử rỗng trên các tab cùng browser |

Ba terminal rows SC đã đối chiếu, không chỉ hai E. Nguồn SC/US chưa quy định retry/network; bảng dưới là kiểm chứng triển khai đề xuất từ ADR, code evidence và phân tích concurrency, không khẳng định test đã chạy.

## 10. Tiêu chí kiểm thử khi gen code

| ID | Ca kiểm chứng | Kỳ vọng và bằng chứng cần có khi code |
|---|---|---|
| IMP-LO-01 | DB DELETE hoặc commit lỗi | Không 200; rollback khi xác định; không stream hook trước commit; FE dọn local, remote unconfirmed |
| IMP-LO-02 | Mất mạng trước request và mất response sau commit | UI không báo remote revoked; local cleanup vẫn chạy; retry JWT còn hạn idempotent |
| IMP-LO-03 | Double click/tab logout lặp | FE single-flight; DB tối đa xóa một row; không delete phiên L01; không event loop |
| IMP-LO-04 | Access hết hạn / hết hạn trên đường truyền | Dùng refresh snapshot hoặc thử revoke một lần sau 401; không gọi /refresh/phát token mới; expired refresh 401 |
| IMP-LO-05 | Chèn sid/userId khác, JWT forged/bad alg/issuer/aud | 400/401 no write, không dùng decoder không verify; không lộ row tồn tại |
| IMP-LO-06 | Refresh/logout cùng thời điểm | Theo User→Session locks; logout trước thì refresh không tái tạo; refresh trước thì JWT logout xóa đúng sid/current-hash proof cũ bị reject |
| IMP-LO-07 | Login mới khi logout/event cũ đang về | Epoch mới giữ nguyên, không xóa auth/history/cache/navigation của login mới; retryProof cũ bị hủy khi đổi epoch |
| IMP-LO-08 | JWT còn hạn nhưng row đã absent | Logout 200 idempotent; protected API 401; không thêm tombstone/bảng mới |
| IMP-LO-09 | Current refresh sai/old/absent | 401, không revokeAll hoặc đoán phiên từ userAgent; remote unconfirmed |
| IMP-LO-10 | LocalStorage/history deletion throw | Dọn memory/private stream vẫn chạy; báo partial failure, không SUCCESS đầy đủ; theme/locale giữ |
| IMP-LO-11 | SSE P01 nhiều tab + L01 cùng user | Chỉ close P01; L01 stream tiếp tục. Reconnect/admission race phải bị owner sid gate chặn sau revoke |
| IMP-LO-12 | SSE close thất bại sau commit | 200 vẫn phản ánh revoke DB; dispatch validity fail closed, retry/metric; không gửi user-wide revoked event |
| IMP-LO-13 | BANNED/policy/onboarding/maintenance | BANNED+policy có đường thoát; non-ADMIN maintenance 503 no DELETE theo FR; ADMIN role đọc DB, không tin JWT stale |
| IMP-LO-14 | Late refresh/API/SSE response | Generation/epoch guard không repopulate auth/cache, timer không reconnect epoch terminating |
| IMP-LO-15 | Network proof/log leak và contract | Request dùng BE origin, no cookie, đúng một proof, no-store; numeric envelope, không token trong log/URL/storage queue |

Để nghiệm thu runtime: chạy integration với PostgreSQL thật cho khóa/rollback/refresh race, hai browser profile cho P01/L01 và nhiều tab cùng P01; kiểm cả theme/keyboard. Đó là bước của lần code sau, không chạy backend/DB trong lượt tài liệu.

## 11. Quyết định thiết kế và dependency cần bàn giao

| ID | Quyết định dùng cho lần gen code | Căn cứ/giới hạn |
|---|---|---|
| LO-D01 | POST 200 data null, JWT còn hạn hoặc current refresh; idempotent chỉ theo proof xác minh được | Cụ thể hóa login §6; API payload là đề xuất, FR chỉ bắt hành vi revoke |
| LO-D02 | Maintenance non-ADMIN 503; FE cleanup local không được báo remote success | Tuân FR-M01-05.20/ARCH hiện hành; không tiếp nhận ngoại lệ logout maintenance từng đề xuất trong login D08. Đổi hành vi phải cập nhật owner requirement/ARCH |
| LO-D03 | Network lỗi dọn local, feedback remote unconfirmed; retry proof memory, timeout đề xuất 10s | US không quy định lỗi kỹ thuật; chọn phương án an toàn cho local privacy, không thêm retry nghiệp vụ/bảo đảm offline |
| LO-D04 | Thêm AuthRecord.epoch và coordinator lock chung, owner history API, private cache guard | Migrate cả login/refresh reader-writer cùng lúc, tránh hai format auth record tồn tại song song |
| LO-D05 | Bổ sung session-aware SSE close/admission/dispatch check như §6.4 | Core hiện thiếu sid; cần làm trong common security integration trước nghiệm thu logout realtime; không phụ thuộc thiết kế nghiệp vụ TV2 |
| LO-D06 | DELETE sid, không thêm revoked column/history | Schema hiện có đủ revoke current; retention/reuse attribution vẫn thuộc login D04, không tự đóng quyết định đó |

Các lựa chọn trên đủ cụ thể để agent viết implementation thay vì phải tự phát minh phương án. Chưa có code thực thi các contract mới. Dependency bắt buộc: JWT/sid và owner gate từ login, SessionService tx/repository queries, history store discovery, local AuthStore/SSE session integration. Không cần TV2 xử lý Ban/Appeal để thực hiện nút OK vì logout chỉ cần chứng minh phiên; không truy BanRepository.

Người dùng nói “đã review” luồng login được ghi nhận là review tài liệu; không diễn giải thành câu trả lời thay cho tám quyết định D01–D08 hoặc tự sửa nguồn FR/US/SC. Những GAP Google/verification/ban không chặn DELETE phiên hiện tại; LO-D02 làm rõ phạm vi thiết kế logout đang dùng.

## 12. QA và trạng thái bàn giao

| Hạng mục | Kết quả tự review ngày 06/12/2026 |
|---|---|
| Nguồn | Đối chiếu 29 tham chiếu FR/US/SC, ARCH/ADR, CD/DB, UI và code hiện tại; giữ nguyên approval status nguồn |
| UI | Đã đọc 12 artboard của app shell/menu, BANNED và policy, gồm light/dark; không thêm dialog xác nhận hoặc trang logout |
| Coverage nghiệp vụ | SC-M01-014 main và E1/E2, đủ ba hậu điều kiện M2/E1.2/E2.2; kiểm giữ L01, xóa history và không đổi consent/status |
| Class và sequence | 2 class + 2 sequence; mới render lại bằng Mermaid CLI 12.2.0 sau review fallback credentials, PrivateCache và FeatureSwitchService |
| SVG/source | `Verified 4 Mermaid sources and 4 referenced SVGs.`; source nằm trong design.md, SVG nền trắng cùng folder diagrams |
| Walkthrough | `Checked 2 sequences. Updated 0 Markdown files.` với `--check --require-authored`; từng bước có giải thích caller/data/return/guard |
| Links | Đã kiểm 44 link local và SVG tồn tại, không link placeholder file chưa có |
| Trực quan | Preview cả 4 hình trên nền tối; đã xem contact sheet và sequence server ở ảnh lớn, không cắt nội dung; mở SVG gốc để zoom chữ ký chi tiết |
| Technical review | Credential proof đúng một loại; JWT/current refresh; lock User→Session; DELETE owner+sid; commit trước close stream; không fan-out L01; generation/epoch, local storage failure và remote unconfirmed được mô tả |
| Runtime | Chưa gen code ứng dụng, chưa chạy backend/DB hoặc 15 ca IMP; bảng kiểm thử là tiêu chí dành cho giai đoạn code |
| Hoàn tất tài liệu | `verified_documentation`; chưa có phản hồi review của người dùng cho bản logout; không coi trạng thái này là code đã chạy |

Lệnh kiểm chứng, chạy từ repository root (`<flow>` = `.agents/.gpt/system_analysis/output/class-design/user/logout`):

```text
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow> --mmdc <Mermaid CLI 12.2.0>
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow> --check
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/sync_sequence_steps.py <flow> --check --require-authored
```

Checklist đánh hoàn tất **đầu ra tài liệu và tự review kỹ thuật**. Contract mới trong LO-D01–LO-D06 là phương án cụ thể được chọn cho bản thiết kế, còn các dependency ở §11 là việc phải code và nghiệm thu. Không tự sửa source requirement hoặc đóng GAP login.


### Snapshot nguồn trọng yếu

| Nguồn | SHA-256 |
|---|---|
| [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [FR-M06.md](../../../../../../../docs/specs/fr/FR-M06.md) | `63606046efb11356276a2c9180f53cadad76f83e2e86502ed00341d915e0b084` |
| [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts) | `f1aa15181e0c0453e4f0418a81b02f7dae12dd022bbd2ad884733a19a4695161` |
| [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [SseService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java) | `68c368471669b534aaa9c6a5ca458068eb37124819a72f43473e5c4740426fb9` |

