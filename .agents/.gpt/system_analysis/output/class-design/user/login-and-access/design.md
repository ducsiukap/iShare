# Đăng nhập và hoàn tất điều kiện truy cập

[Vietnamese Doc] — 06/12/2026. Module chủ trì: `user`; Thành viên 1. Một tài liệu phục vụ gen code, không phải chương báo cáo. Trạng thái: bản thiết kế đầy đủ để review; chữ ký/DTO/API bổ sung là đề xuất thiết kế, chưa phải code đã có hoặc phê duyệt nghiệp vụ. Các nhánh có GAP giữ điều kiện chặn riêng ở §12; không tuyên bố toàn luồng đã sẵn sàng code không cần quyết định.

## 1. Hành trình, phạm vi và baseline

Guest vào `/login`, xác thực email/mật khẩu hoặc Google, hệ thống kiểm bảo trì → trạng thái tài khoản → mức xác minh → chính sách. Kết quả là từ chối tại trang đăng nhập, tiếp tục bước 2/3, vào màn hình bị ban, chấp nhận chính sách trước khi tiếp tục, hoặc vào ứng dụng với phiên thiết bị mới. Các nhánh setup/policy/ban không phải đăng nhập thành công vào app đầy đủ.

SC-M01-007 có hai main step và 109 nhánh E. Không chạy nối tiếp mọi E. Giữ cả các nhánh sửa lại input và handoff; ma trận §11 chỉ rõ kết quả cuối nguồn và nhóm xử lý. Email và Google là hai nhánh trong cùng folder, nhưng có sequence riêng do boundary/transaction khác nhau. User vừa đăng ký mới qua Google được bàn giao sang SC-M01-001 có consent, không tự tạo khi nhấn Google.

Trong phạm vi: entry/login/session issuance/access routing, OAuth callback và tự liên kết, bootstrap/refresh liên quan duy trì truy cập; hoàn tất verification/setup/policy đến kết quả, màn hình ban và đường thoát/handoff. Chỉ mô tả đủ hợp đồng logout/deactivate/appeal để kết thúc nhánh; không thay thế thiết kế toàn bộ vòng đời tài khoản hoặc bộ xử lý khiếu nại TV2. Không gen code ứng dụng hoặc sửa nguồn FR/US/SC trong lượt này.

### 1.1 Nguồn có thể mở trực tiếp

- [FR-M01 v1.10 — Đã chốt; §5.2–5.6, §5.15–5.17](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M02 v1.6 — Đã chốt; thông tin tùy chọn hồ sơ](../../../../../../../docs/specs/fr/FR-M02.md)
- [FR-M09 v1.2 — Đã chốt; quyền/hạn khiếu nại ban](../../../../../../../docs/specs/fr/FR-M09.md)
- [US-M01 skill 2.3 — Chờ duyệt; UC005/015/017/018, AUT001, RULE003–005](../../../../../../../docs/specs/us/US-M01.md)
- [SC-M01 skill 1.5 — Đang soạn; SC-M01-007 M1–M2 và E1–E109](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [ARCH-001 v0.11 — đích backend đã chốt, API chi tiết còn mở](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [ADR-001 — module owner](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-002 — bốn layer và package hỗ trợ](../../../../../../.claude/system_analysis/output/adr/ADR-002-four-layer-backend-modules.md)
- [ADR-003 — Q04/Q05/Q10/Q14/Q15/Q16 và các nội dung còn mở](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES — owner và mapping hiện hành](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-M01 — dùng bảng cuối §6, không lấy các cột đã loại ở bước đầu](../../../../../../.claude/system_analysis/output/data-model/db/DB-M01.md)
- [DB-CODE-MODULES — ownership](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [Screen inventory v1.1 — baseline UI bàn giao](../../../../../../../docs/specs/design/screen-inventory.md)
- [Routes v1.1](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT v1.2](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN v1.3](../../../../../../../docs/specs/design/DESIGN.md)
- [FE auth hiện có — cookie/memory cũ cần thay](../../../../../../../source/frontend/src/shared/auth.ts)
- [FE API hiện có — ProblemDetail cũ cần thay](../../../../../../../source/frontend/src/shared/api.ts)
- [AppGate hiện có — còn switch error.code chuỗi](../../../../../../../source/frontend/src/app/AppGate.tsx)
- [LoginPage hiện có — placeholder](../../../../../../../source/frontend/src/features/user/pages/LoginPage.tsx)
- [Routes code hiện có](../../../../../../../source/frontend/src/features/user/routes.tsx)
- [SecurityConfig — bootstrap, CSRF bật, chưa JWT/OAuth](../../../../../../../source/backend/src/main/java/vn/ishare/common/config/SecurityConfig.java)
- [ApiResponse có thật: code/message/data](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [Advice hiện có, không gọi trực tiếp từ controller](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [User mapping hiện có](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [LoginSession mapping hiện có](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [MagicLink mapping hiện có](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java)
- [PolicyVersion mapping hiện có](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java)
- [PolicyConsent mapping hiện có](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java)
- [Profile mapping hiện có](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java)
- [Restriction mapping hiện có, chưa banEndsAt](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java)
- [Thiết kế cũ để tái sử dụng bước xác minh/setup; không lấy contract cũ làm đích](../../../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_common/detail.md)
- [Thiết kế Google cũ — idToken/ProblemDetail cần thay](../../../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_google-registration/detail.md)

Các phiên bản tài liệu nghiệp vụ/UI lấy từ baseline trong checkout; source code là ảnh chụp hiện tại, không là bằng chứng chức năng chạy. Ghi nhận hash của nguồn trọng yếu ở §13. Căn cứ nguồn không đồng nghĩa mọi GAP được đóng.

### 1.2 Sai lệch đã xác minh và quyết định dùng

| Nguồn đang có | Khác đích hiện hành | Cách thiết kế |
|---|---|---|
| shared/auth.ts | Access token memory, refresh cookie, POST idToken Google | Thay bằng localStorage TokenPair + popup backend, theo ADR-003 Q14/Q15; không giữ hai cơ chế song song |
| shared/api.ts, AppGate.tsx | Relative same-origin, unwrap body cũ, ProblemDetail và mã lỗi chuỗi | API origin BE cấu hình riêng; unwrap ApiResponse.data; phân nhánh bằng HTTP + typed domain state/payload đề xuất §6, không so message |
| SecurityConfig.java | Chỉ public config mở, CSRF còn bật, chưa JWT/AccountGate/OAuth | Thiết kế chain theo §7. Không coi bootstrap deny-all là lỗi nghiệp vụ login |
| LoginPage/PolicyConsentGate/setup/verify | Placeholder | Page/component bên dưới là đích triển khai, không giả định đã tồn tại |
| UserWarningStatus.java | Không có banEndsAt | ARCH §5.8 yêu cầu đọc mốc hết ban tại user; thiếu mapping/schema cần xử lý D03, không query BanRepository từ user |
| LoginSession.java | Chỉ một refresh hash hiện tại; không version/revokedAt/history | Refresh cơ bản xoay hash trên cùng row; không tự bịa token-history table hay kết luận đã phát hiện reuse theo thiết bị (§7.3, D04) |
| SC E55/60/71/82/93/98/104 | Văn bản nhắc GAP-SC-M01-001 cho tự liên kết khi bảo trì | Bảng GAP có cấu trúc gán đúng vấn đề là GAP-SC-M01-003; giữ lỗi tham chiếu này làm finding, không sửa nguồn |
| Banned artboard minh họa | Các ngày, “còn 6 ngày”/thời hạn trong mẫu không là đồng hồ hệ thống | Tất cả deadline/remaining tính từ server clock/DTO; không copy literal mẫu thành rule |

### 1.3 Lựa chọn và đánh đổi

| Quyết định | Phương án khác | Đánh đổi |
|---|---|---|
| Giữ localStorage cả hai token và OAuth popup theo ADR | Refresh HttpOnly cookie như FE cũ | Tuân quyết định hiện hành, nhưng JS/XSS đọc được token; tránh HTML chèn tùy ý, không token trong log/URL. Không tự đổi lại cookie |
| Cổng quyền dựa DB mỗi request và typed AccessView | Chỉ tin role/status trong JWT | Tăng truy vấn nhưng phản ánh ban/role/consent hiện hành; cần owner query projection để tránh load graph |
| Khóa User trong lệnh phát phiên/link/setup để tái kiểm trạng thái | Chỉ kiểm trước khi băm mật khẩu/provider call | Có contention trên cùng tài khoản, nhưng ngăn TOCTOU và liên kết/setup đè nhau. Không giữ khóa khi gọi Google hoặc SMTP |
| Error payload là trạng thái tài khoản/đích tiếp tục | Thêm businessCode hoặc so message | Giữ envelope đã chọn; cần chốt DTO đề xuất §6, không sửa core tùy tiện |

## 2. Phân tích từ scenario tới boundary và operation

### 2.1 Boundary theo actor order

`LoginBoundary` (SCR-M01-04) → `EmailVerificationBoundary` (SCR-M01-02) hoặc `SetupBoundary` (SCR-M01-03), `BannedBoundary` (SCR-SHARED-05), `PolicyBoundary` (SCR-M01-10), cuối cùng nội dung app. Popup Google là boundary tích hợp do backend trả callback HTML, không là một trang thiết lập riêng. `/policy`, `/forgot-password`, `/reactivate`, `/register` là handoff có kiểm điều kiện, không tự thực thi nghiệp vụ khi click link.

### 2.2 Control → operation, input/output và owner

| SC/nhánh | Boundary/control | Vai trò | Operation và dữ liệu | Owner logic |
|---|---|---|---|---|
| M1–M2, E1–E5 | Email, mật khẩu, nút Đăng nhập | in/in/sub | A01 login(email,password,device) → phiên + AccessView hoặc từ chối | Account credentials thuộc User; Session giữ thời hạn |
| E52–E105 | GoogleButton, trạng thái popup | sub/out | A02 Google identity → account đã có/link/handoff consent | User nhận diện; use case Account phối hợp notification khi link |
| E6,12–19,106 | Email hiển thị, Gửi lại, countdown; mở magic link | out/sub | A03 resend(user); A04 verify(rawToken) → EMAIL_VERIFIED | MagicLink giữ used/sentAt; User giữ verification |
| E20,26–31,57,62–89 | Username, displayName, bio, grade, avatar; Hoàn tất | in/sub | A05 completeSetup(sessionUser,input) → SETUP_COMPLETED | User giữ định danh, Profile giữ tùy chọn; use case atomic |
| E32,38,50,51,95,100 | Lý do/mã ban/hạn; Khiếu nại; OK | out/sub | A06 readCurrentBan; A07 openAppeal(currentBanId); A08 logout | Ban/Appeal thuộc administration TV2; Session owner user |
| E107–109 | Đọc chính sách; Đồng ý; Đăng xuất; Vô hiệu hóa | out/sub | A09 consent(versionId); A08 logout; A10 deactivateSelf | PolicyConsent, User và use case Account |
| M2 và mọi protected request | Guard route/session status | out | A11 resolveAccess(user,session,currentPolicy,maintenance) | User trạng thái; common security áp quyết định |
| AUT-M01-001 | Bootstrap, token hết hạn | sub ẩn | A12 refresh(rawRefresh) → TokenPair mới hoặc guest | LoginSession; không tác động các phiên thiết bị khác |

Phép đọc để dựng UI là operation rõ ràng: public config, GET /me (access+profile tối thiểu), policy hiện hành và current ban. Không gán việc xác định ban/appeal deadline cho User entity hoặc frontend.

## 3. Thiết kế client

### 3.1 Màn hình và state đã bàn giao

Đã đọc artboard sáng của SCR-M01-02/03/04/10 và SCR-SHARED-05 (20 file, gồm sáu trạng thái verify, hai setup, bảy login, một policy, bốn banned); đối chiếu thêm dark default login. Không đổi layout/token UI-KIT. Dùng AppHeader, PageLayout --center, TextField (password input trong TextField), GoogleButton, Button, InlineAlert; các trường setup dùng TextArea/Select/AvatarUpload/StepIndicator.

| Screen/state | Sự kiện vào, control/copy thay đổi | Thoát |
|---|---|---|
| SCR-M01-04 default/validation | Thiếu email/password: inline tại field; không POST nếu thiếu; không kiểm độ dài mật khẩu theo rule đăng ký để chặn tài khoản cũ | Sửa và submit |
| wrong-credentials | 401, email không có/sai password/DELETED: “Email hoặc mật khẩu chưa đúng” | Giữ email, cho sửa; không lộ DELETED |
| error (Google only) | Password null và account Google: câu yêu cầu dùng Google | GoogleButton hoặc sửa email |
| deactivated | 403 typed accountStatus=DEACTIVATED, không tạo phiên | Link /reactivate, không tự kích hoạt |
| maintenance | 503 maintenance=true với non-Admin | Giữ LoginPage cho Admin vẫn đăng nhập; không disable cả Google/email vì public config không biết role |
| google-consent | Provider đã xác minh email nhưng account chưa tồn tại | Handoff registration consent SC-M01-001; cancel không tạo account/session |
| SCR-M01-02 default/cooldown/expired/replaced/used/error | Email, countdown từ server sentAt/retryAfterSeconds; không có “Đổi email”; link used có Đăng nhập | Verify hợp lệ → setup; lỗi giữ state; SMTP failure D06 |
| SCR-M01-03 default/validation | Required username/displayName; optional avatar/bio/grade; lỗi đúng field | Save thành công → resolve access, có thể policy trước app |
| SCR-SHARED-05 default/pending/rejected/expired | Ban reason/id/kind/endsAt; appeal deadline và trạng thái do TV2 trả | Khiếu nại chỉ current ban; OK → logout; không tới MyAppeals |
| SCR-M01-10 default | Chặn app, đọc policy, Đồng ý; nếu không đồng ý chỉ logout/deactivate | Consent mới nhất → re-resolve; deactivate/logout → guest |

Loading/busy/network retry và popup blocked/cancel/error là state triển khai đề xuất để UI không treo, không phải hành vi nghiệp vụ đã được nguồn chốt (GAP007). Khi pending, khóa submit cùng command để tránh gửi lặp; không khóa link đọc chính sách. Không thêm Remember me/CAPTCHA/giới hạn thử sai ngoài nguồn.

### 3.2 Thuộc tính hiển thị và state ẩn

| Owner | Visible control/prop typed | Binding/event |
|---|---|---|
| LoginPage | emailField:TextField, passwordField:TextField, googleButton:GoogleButton, submit:Button, alert:InlineAlert | email input, password input không trim; onSubmit/onGoogle; forgot/register/reactivate Link |
| VerifyEmailPage | email:string, resendButton:Button, cooldownLabel:string, statusAlert:InlineAlert | route/result state; onResend/onTokenArrival |
| AccountSetupPage | username:string, displayName:string, bio:string, gradeLevel:GradeLevel?, avatar:File?, complete:Button | onComplete multipart; local validation mirrored server |
| PolicyConsentGate | currentPolicy:PolicyView, accept/logout/deactivate:Button | onAccept/onLogout/onDeactivate; read current policy |
| BannedPage | ban:BanAccessView, ok:Button, appeal:Link? | only show appeal when appealable && no existing appeal; deadline from server |
| AccessRouter | access:AccessView, safeNext:string | quyết định route thay vì mỗi page tự đoán quyền |

| Owner | Hidden field và type | Init/source | Update/reset và consumer |
|---|---|---|---|
| LoginPage | email:string, password:string | '' hoặc email từ query cho phép; không email mặc định mẫu | input; password xóa khi success/unmount; không persist password |
| LoginPage | pending:boolean, error:LoginErrorData?, requestEpoch:number | false/null/0 | pending đầu/cuối; epoch chống response login cũ ghi đè logout/login mới |
| LoginPage | safeNext:string | sanitize local path từ query | Chỉ dùng khi access APP; bỏ scheme, //, backslash, control chars, /login loop; fallback / |
| OAuthPopupClient | popup:Window?, requestId:string, timer:number?, inFlight:boolean | null/new crypto id/none/false | listener chỉ trong lifecycle; origin/source/requestId đúng mới nhận; cleanup mọi kết thúc |
| AuthStore | session:AuthView?, bootstrap:'loading|guest|ready|unavailable', generation:number | đọc một JSON key localStorage đề xuất ishare.auth.v1; kiểm shape | apply atomically một setItem; merge SessionSnapshot từ /me/setup vào record hiện tại; storage event sync; không lưu access scope làm quyền thật |
| SharedApi | inFlightRefresh:Promise?, retryAttempt:0|1 | none/0 | chỉ retry request auth-expired một lần; không refresh login/refresh/verify callback; không lặp mutation khi network outcome unknown |
| VerifyEmailPage | pending:boolean, resendAt:Instant?, linkToken:string?, linkState:enum | từ result/URL | token chỉ memory; history.replaceState bỏ token URL sau đọc; cooldown server authoritative |
| AccountSetupPage | fields, fieldErrors:FieldError[], pending:boolean, avatarPreview:string? | GET /me; name Google đề xuất | giữ dữ liệu khi lỗi; revoke object URL; snapshot locale/time không đổi validation server |
| PolicyConsentGate | versionId:number, pending:boolean, rejected:boolean | GET policy/current | thay policy thì reset consent; không cho dùng version stale |
| BannedPage | pending:boolean, serverNow:Instant | GET /me/ban | countdown chỉ trình bày; server kiểm lại khi gửi appeal |

## 4. Thiết kế server và ownership

Toàn bộ tên thêm dưới đây là chữ ký đề xuất; entity/support đã có được đánh dấu. Java namespace vn.ishare. Constructor injection service interface; repositories Spring Data owner-only. Không đặt error/security/OAuth adapter vào controller hoặc service chỉ để đủ bốn thư mục.

| Package/lớp | Trách nhiệm, hợp đồng chính |
|---|---|
| user.controller.EmailVerificationController | verify(token), resend(principal) HTTP binding; domain xử lý trong EmailVerificationService |
| user.controller.AuthController | login(LoginRequest) → ApiResponse<AuthView>; refresh(RefreshRequest); logout(CurrentUser). HTTP only |
| user.service.interfaces.AuthService / impl.AuthServiceImpl | login(command):AuthView; authenticate credentials, delegate admission/session và trả DTO, không gọi administration/notification tầng trên |
| user.service.interfaces.LoginAdmissionService / impl | snapshotForCredentials(email), admitAndIssue(credentialSnapshot,device):AuthView; recheck state dưới User lock; policy/verification routing |
| user.service.interfaces.SessionService / impl | issue(user,device,now):IssuedSession; refresh(raw,deviceContext):AuthView; revoke(userId,sid); revokeAll cho account workflow |
| user.service.interfaces.AccessTokenService / impl | issue(userId,role,sid,now):IssuedToken (HS256, sub/roles/sid/iat/exp); token sau save session có ID |
| user.security.TokenHasher | newOpaqueToken():String; hash(raw):String SHA-256; refresh/magic token chỉ lưu hash, không BCrypt cho token ngẫu nhiên |
| user.service.interfaces.AccessDecisionService / impl | resolve(UserAccessSnapshot, maintenance, currentPolicy):AccessView; thứ tự §5; không truy Ban/Appeal entity |
| user.service.interfaces.EmailVerificationService / impl | resend(userId,now):VerificationView; verify(rawToken):AuthView; nguồn/GAP §12, không bịa mail queue chung |
| user.service.interfaces.ProfileService / impl | completeSetup(userId,SetupInput):AuthView/session snapshot; cùng tx User+Profile, không tự tạo phiên thiết bị thứ hai nếu sid còn hợp lệ |
| user.service.interfaces.PolicyService / impl | current():PolicyView; accept(userId,versionId):AccessView; validate bản hiện hành dưới tx |
| user.service.interfaces.AccountService / impl | deactivateSelf(userId):Deactivated; phần authority/user write, workflow Account nối group/notification |
| user.repository.* | UserRepository, LoginSessionRepository, MagicLinkRepository, ProfileRepository, PolicyVersionRepository, PolicyConsentRepository, UserWarningStatusRepository — chỉ user tables |
| user.integration.google.GoogleOAuthClient | đổi authorization code, verify issuer/audience/expiry/email_verified/sub; provider call ngoài transaction |
| user.security.OAuthAttemptStore | state+PKCE+nonce, requestId, expiry 5 phút đề xuất, one-time và bound browser attempt; in-memory một instance, restart yêu cầu retry |
| workflow.controller.AccountWorkflowController | OAuth callback có link, deactivate; không trùng AuthController method/path |
| workflow.service.interfaces.AccountWorkflowService / impl | completeGoogle(identity,attempt):OAuthOutcome; transactional link+session+Notification+NotificationEmail khi cần; after commit SSE |
| user.service.interfaces.GoogleAccountService / impl | resolveBySubjectOrEmail(identity), linkAndAdmit(existingUserId,...):GoogleAdmission; owner lock/recheck sub/email; trả linkedNow để workflow notify đúng một lần |
| administration.service.interfaces.BanAccessQueryService (TV2, đề xuất) | currentForSelf(userId):BanAccessView — kiểm userId principal, reason/deadline/appeal trạng thái; không cho caller chọn user khác |
| notification NotificationService/EmailQueueService (TV1) | lưu GOOGLE_LINKED + email record trong tx của workflow; SSE sau commit; email provider do queue job |
| common.security.JwtConfig/CurrentUser/RequestGateFilter/AccountGate | decode JWT + DB gate; CurrentUser không là DTO request; AccountGate impl thuộc user, không hardcode allow |
| common.exception.ApiExceptionHandler (đã có) | map exception thoát controller/service, không gọi trực tiếp như method thường |
| common.dto.response.ApiResponse (đã có) | envelope numeric code/message/data; không bọc OAuth redirect HTML/SSE |

AccessDecisionServiceImpl không inject PolicyService: đọc current policy/consent bằng owner repositories hoặc nhận read snapshot. PolicyService.accept gọi AccessDecisionService để resolve sau ghi mà không tạo service cycle. AccountGateImpl đọc User/Session owner projections rồi gọi cùng resolver.

### 4.1 Dữ liệu, method và query phải bổ sung

| Owner entity/bảng | Field tham gia và trạng thái có thật | Method/query thiết kế và persistence |
|---|---|---|
| User/users | id,email,password,googleLink,role,status,verificationLevel,username,displayName,deactivatedAt | findByEmail; findByGoogleLink; findByIdForUpdate(PESSIMISTIC_WRITE); User.linkGoogle(subject), verifyEmail(), completeSetup(...), deactivate(now) cần thêm. Password hash nullable, không coi “có googleLink” là mất quyền password nếu password vẫn tồn tại |
| LoginSession/login_sessions | id,user FK,device,accessExpiresAt,refreshToken(hash),refreshExpiresAt | constructor có thật; saveAndFlush trước ký sid; findByRefreshTokenForUpdate(hash), existsByIdAndUserId; rotateRefresh(hash,accessExp,refreshExp) cần thêm; revoke đề xuất DELETE đúng sid theo owner; không cascade xóa User |
| MagicLink/magic_links | id,user FK,purpose,token(hash),sentAt,isUsed | findByTokenAndPurpose; latest by sentAt,id; lock user serializes resend/consume; markUsed() cần thêm; expiresAt dẫn xuất, không query cột đã loại |
| PolicyVersion/policy_versions | id,version,content,releasedAt | current = releasedAt mới nhất (tie id đề xuất); không isCurrent persisted |
| PolicyConsent/policy_consents | id,user FK,policyVersion FK,agreedAt | existsByUserAndPolicy; constructor đã có; lock user rồi check/insert khi accept để chống lặp cùng version |
| Profile/profiles | id,user FK unique,avatar,bio,gradeLevel | create nếu chưa có; update optional; User.completeSetup + Profile trong một transaction; ảnh upload theo saga/compensation §8 |
| UserWarningStatus | warningCount,probationEndsAt; chưa banEndsAt | không duyệt User→Ban collection để đọc restriction; D03 theo ARCH. Không nói cột đã có |
| Ban/Appeal (administration) | chỉ thể hiện service DTO tại boundary | BanAccessQueryService tính endsAt/deadline/appealable và trạng thái appeal. User/FE không tự tính luật 90 ngày/ban deadline từ label |

Các relation participating: User 1—0..* LoginSession/MagicLink/PolicyConsent; PolicyVersion 1—0..* PolicyConsent; User 1—0..1 Profile/UserWarningStatus. Đồ thị JPA có thể hai chiều nhưng DTO không trả entity. Helper constructors hiện có gọi inverse collection size: có thể load LAZY toàn bộ sessions/consents; khi code phải có fetch plan hoặc rà helper, không cam kết constant query/N+1=0. Username lower(unique) và email/subject uniqueness phải kiểm schema/index thật, @Column(unique=true) hiện không tạo lower(username) index.

## 5. Quyết định quyền và routing

### 5.1 Thứ tự quyết định

1. Credential/provider identity hợp lệ trước khi trả thông tin tài khoản; hash bcrypt password không trim, email chuẩn hóa theo baseline (việc case-fold email ghi D07 nếu nguồn chưa chốt).
2. Đọc role hiện tại từ DB; maintenance và role != ADMIN → 503, không tạo phiên. Google-link side effect tại tổ hợp này giữ GAP-SC-M01-003, không âm thầm liên kết.
3. DELETED/DEACTIVATED → reject; BANNED còn hiệu lực → phát phiên hạn chế và chỉ BANNED destination, không policy/setup/app. Hết ban phải phản ánh đúng thời điểm, không chờ job (D03).
4. ACTIVE/NONE → VERIFY_EMAIL; ACTIVE/EMAIL_VERIFIED → SETUP; ACTIVE/SETUP_COMPLETED mới xét policy.
5. Chưa consent policy current → POLICY; đã đồng ý → APP. Policy áp cả phiên đang có; không chỉ kiểm lúc login. BANNED đi lane riêng; không mở deactivate cho BANNED chỉ vì policy bị thiếu.
6. safeNext chỉ được dùng khi APP và route guard đích vẫn kiểm role. Khi BANNED, đích chỉ /banned hoặc /appeals/new?ref=ban hiện tại; không dùng next để mở route khác.

### 5.2 Allowlist bị hạn chế (đề xuất phân loại operation, không chỉ prefix URL)

| Trạng thái | Cho phép | Từ chối |
|---|---|---|
| Guest | Login/OAuth, public config/policy, forgot/reset, verify link, registration theo các rule | Protected API |
| ACTIVE/NONE | /me bootstrap, resend/verify, logout, policy đọc; quyền phiên tiếp tục phụ thuộc GAP002 | setup, nội dung ghi và các chức năng cần hoàn tất đăng ký |
| ACTIVE/EMAIL_VERIFIED | /me, setup, logout, policy đọc | app nghiệp vụ trước complete setup |
| ACTIVE/SETUP_COMPLETED chưa consent | /me, current policy, consent, logout, deactivateSelf | Mọi thao tác nghiệp vụ khác, kể cả read bằng phiên này; route public có thể xem sau logout |
| BANNED | /me access, /me/ban, logout, refresh có gate; current-ban appeal entry/read-status/submit do TV2 kiểm; reset password theo FR | Profile/chat/post/search bằng phiên BANNED, MyAppeals, ban khác, deactivate |
| DEACTIVATED/DELETED hoặc sid không còn | Public/auth đúng luồng | Protected và refresh phiên đã thu hồi |
| Maintenance, non-ADMIN | Login trả 503; các operation miễn thật sự theo source/API phải ghi rõ, không blanket /auth/** | Không để refresh/current session vượt bảo trì. Logout vẫn phải có đường cleanup đề xuất để kết thúc phiên; xung đột literal “mọi thao tác” ghi D08 |

JWT roles không thay kiểm role DB, đặc biệt /mod và /admin. Gate phải chạy trước controller và kiểm đúng method+resource context; không dùng prefix /appeals/** để mở mọi khiếu nại cho BANNED. Refresh body token không là JWT Bearer nên gate được thực hiện trong SessionService, không chỉ filter.

## 6. Hợp đồng HTTP/DTO đề xuất để code hai phía

ApiResponse đã chốt; các field domain bên trong data dưới đây là **đề xuất API Contract cần review**. Không thêm businessCode, không trả CommonErrorCode.name() ra wire. `AccessView.destination` là trạng thái hành trình được backend tính, không mã lỗi trá hình. FE không route theo câu message.

```typescript
type Destination = 'APP' | 'VERIFY_EMAIL' | 'SETUP' | 'BANNED' | 'POLICY'
type SessionUser = { id:number; username:string|null; displayName:string|null;
  avatarUrl:string|null; role:'USER'|'MODERATOR'|'ADMIN' }
type AccessView = { destination:Destination; policyVersionId:number|null }
type AuthView = { accessToken:string; accessExpiresAt:string; refreshToken:string;
  refreshExpiresAt:string; user:SessionUser; access:AccessView }
type SessionSnapshot = { user:SessionUser; access:AccessView }
// AuthStore giữ AuthView khi có tokens; /me/setup chỉ merge SessionSnapshot, không xóa token đang có.
type OAuthOutcome = { requestId:string } & (
  { kind:'AUTHENTICATED'; auth:AuthView } |
  { kind:'SIGNUP_REQUIRED'; continuationHandle:string } |
  { kind:'FAILED'; httpStatus:number; data:LoginFailureData|null })
type LoginRequest = { email:string; password:string; device:string }
type LoginFailureData = { accountStatus?:'DEACTIVATED'; authenticationMethod?:'GOOGLE'; maintenance?:true }
type GateFailureData = { access:AccessView }
type SetupRequest = { username:string; displayName:string; bio?:string; gradeLevel?:'GRADE_10'|'GRADE_11'|'GRADE_12' }
// Đã đối chiếu user.enums.GradeLevel: GRADE_10/GRADE_11/GRADE_12; UI hiện 10/11/12.
type PolicyView = { id:number; version:string; content:string; releasedAt:string }
type BanAccessView = { banId:number; reason:string; kind:string; startedAt:string;
  endsAt:string|null; appealDeadline:string; appealable:boolean;
  appealStatus:'NONE'|'PENDING'|'REJECTED'; appealReason:string|null; serverNow:string }
```

| Method/path | Input/nguồn quyền | Thành công | Thất bại và tác động |
|---|---|---|---|
| POST /api/v1/auth/login | LoginRequest, public, không stale Bearer | 200 ApiResponse<AuthView>; APP hoặc hạn chế | 400 field errors; 401 credentials/Google-only; 403 deactivated; 503 maintenance; 500 commit lỗi. Không tạo session khi reject |
| GET /api/v1/me | JWT/sid + DB state | 200 SessionSnapshot(user,access), không trả refresh token; dùng bootstrap/recheck | 401 invalid/expired; 403 restricted operation trả GateFailureData khi phù hợp; maintenance 503 |
| POST /api/v1/auth/refresh | {refreshToken}, public transport nhưng xác thực token/body | 200 AuthView mới, cùng sid; refreshExp now+30d | 401 hash không hiện hành/hết hạn/row đã revoke; 503 maintenance; gate/role/state kiểm lại. Không refresh vô hạn |
| POST /api/v1/auth/logout | JWT sid hoặc refresh body fallback chỉ để revoke đúng row | 200 data=null, idempotent với phiên đã mất | Network không chứng minh server revoke; local cleanup không được báo đã revoke backend nếu request chưa tới |
| GET /oauth2/authorization/google | requestId + state PKCE/nonce do BE tạo; navigation popup | 302 provider, không envelope | OAuth failure/cancel theo D05; không provider token trong URL FE |
| GET /login/oauth2/code/google | code,state callback exact registered BE | HTML callback exact-origin postMessage OAuthOutcome, sau tx commit | Safe failure message typed result, không raw provider stack/token URL |
| POST /api/v1/auth/register/resend | principal NONE (proposal GAP-SC-M01-002), không tin email arbitrary | 200 {email,nextResendAt,sentAt}, policy mail D06 | 429 retryAfterSeconds; 409 state; 503 SMTP theo quyết định mail |
| POST /api/v1/auth/verify-email | {token}; public token bearer-equivalent | 200 AuthView hoặc current SessionSnapshot theo GAP-SC-M01-002; không downgrade | 410 expired, 409 used/replaced, 400 invalid. Biên đúng 1h còn GAP004 |
| PUT /api/v1/me/setup | principal EMAIL_VERIFIED; multipart JSON + avatar optional | 200 SessionSnapshot(user,access); giữ sid; verification SETUP_COMPLETED | 400 field errors; 409 username conflict hoặc NONE destination VERIFY_EMAIL; 401 no sid |
| GET /api/v1/policy/current | public | 200 PolicyView | 503 nếu cấu hình không có current policy; không tự coi đã consent |
| POST /api/v1/me/policy-consent | {policyVersionId}; principal restricted policy allowed | 200 AccessView sau insert/re-read policy | 409 version đã đổi trả current PolicyView; không consent nhầm |
| GET /api/v1/me/ban | principal BANNED/current user | 200 BanAccessView từ administration TV2 | 404/409 nếu ban đã hết/thay đổi, recheck /me; không chọn userId từ request |
| POST /api/v1/me/deactivate | principal ACTIVE + current user | 200; revoke mọi sid, workflow kế nhiệm; route guest | Không thuộc implementation chi tiết toàn bộ ở đây; hậu điều kiện E109 phải nối Account workflow thật |

`SetupRequest` form optional data theo FR-M02: bio tối đa 155 ký tự, avatar JPEG/PNG/WebP <=5MB; validate server và UI. Kiểm chính xác enum source trước gen code, không thêm field xuất hiện chỉ trong placeholder. Password login không trim/normalize. Device là metadata không dùng làm auth/unique-device key; cùng user-agent có thể nhiều session độc lập.

Ví dụ chuẩn:

```json
{"code":200,"message":"Đăng nhập thành công","data":{"accessToken":"<JWT>","accessExpiresAt":"2026-12-06T10:00:00Z","refreshToken":"<opaque>","refreshExpiresAt":"2027-01-05T09:00:00Z","user":{"id":101,"username":"An_12A1","displayName":"Minh An","avatarUrl":null,"role":"USER"},"access":{"destination":"APP","policyVersionId":null}}}
```

```json
{"code":401,"message":"Email hoặc mật khẩu chưa đúng","data":null}
```

```json
{"code":401,"message":"Tài khoản này đăng nhập qua Google, vui lòng dùng Google để đăng nhập","data":{"authenticationMethod":"GOOGLE"}}
```

```json
{"code":403,"message":"Tài khoản này đang bị vô hiệu hóa","data":{"accountStatus":"DEACTIVATED"}}
```

```json
{"code":403,"message":"Bạn cần hoàn tất điều kiện truy cập","data":{"access":{"destination":"POLICY","policyVersionId":7}}}
```

No token/log/raw credential in examples at runtime. JSON example token là placeholder minh họa, không secret. 401 ở login không gọi refresh; 403 tại protected API chỉ route theo typed AccessView hoặc UI feature-specific state. 5xx/network giữ input phù hợp và cho retry thủ công, không tự gửi lại login nhiều lần tạo session.

## 7. Thuật toán lệnh và security integration

### 7.1 Email login

1. Controller validate shape/bắt buộc, dùng email normalization hiện hành; password nguyên byte/string. AuthService đọc CredentialSnapshot có id,passwordHash,status,role,verification,googleLink. Không có/DELETED dùng dummy password verification để giảm timing leak, trả cùng 401. Password null trả Google-only theo UI đã bàn giao, không gọi matches(null).
2. PasswordEncoder.matches ngoài User write lock để không giữ DB lock trong expensive hash. Không upgrade hash vô điều kiện lúc login; nếu chọn rehash phải thành write riêng có guard.
3. Admission transaction khóa User theo id; kiểm credential hash vẫn khớp snapshot để không cấp phiên sau password reset race (mismatch → yêu cầu retry/401); kiểm status/role/config hiện hành. Check maintenance được đọc lại trong tx, không chỉ public config FE.
4. AccessDecisionService xác định destination theo §5. Không cấp sid cho DEACTIVATED/DELETED/maintenance. Với NONE/EMAIL_VERIFIED, phương án cùng LoginSession nhưng gate hạn chế là đề xuất GAP-SC-M01-002. BANNED cấp sid nhưng chỉ lane cho ban.
5. Tạo refresh raw 32 byte secure random, hash SHA-256. Construct LoginSession(device, now+1h, hash, now+30d, user), saveAndFlush lấy generated Long id; ORM hydration implicit. Issue JWT có sid trong tx; ký lỗi hoặc persistence lỗi rollback row. Trả AuthView qua transactional proxy: controller chỉ serialize sau commit; không trả token trước commit.
6. FE validate envelope/shape, một setItem JSON session record; AccessRouter resolve destination. Không tự dispatch logout các thiết bị khác, không “max 1 session per user” ngoài FR.

### 7.2 Google OAuth, linking và commit

BE tạo OAuthAttempt state PKCE nonce một lần, bound attempt browser (transient cookie state HttpOnly SameSite Lax được phép cho OAuth round-trip; **không refresh cookie**). URI callback exact allowlisted. Network code exchange/provider identity verification ngoài write tx. Lưu state ở one-instance memory TTL 5m đề xuất; consume exactly once; restart callback cũ retry từ đầu. FE requestId/source/origin dùng để chống nhận popup khác, không thay xác thực OAuth state tại BE.

Sau identity hợp lệ, workflow tx: tìm googleLink=sub trước, không tìm ra mới match email đã verify bởi Google; lock User và recheck identity/unique constraints. Subject đã gắn user khác → conflict, không tự chuyển link. Email mới → trả SIGNUP_REQUIRED **domain outcome**, chưa account/session, cung cấp one-time signup continuation handle bound identity; UI handoff consent SC001. Request/callback không nhận userId/role từ FE.

Email trùng: giữ password hash, không hỏi xác nhận link, nâng NONE→EMAIL_VERIFIED khi link mới. `linkedNow=true` thì cùng transaction lưu Google link, session, Notification(GOOGLE_LINKED), NotificationEmail; failure enqueue rollback toàn bộ. Không giữ DB lock trong SMTP/SSE. Đã link trước đó không phát thông báo lần nữa. Concurrent link có User lock và unique subject/email; conflict re-read owner state hoặc 409, không attach hai tài khoản.

Tổ hợp non-Admin+maintenance giữ GAP-SC-M01-003; đề xuất fail trước link để không có write khi bị từ chối nhưng **chưa chốt nghiệp vụ**, không claim nhánh này đã code-ready. DEACTIVATED/DELETED không có sid; side effect linking trước/sau cổng ở các tổ hợp nguồn chưa rõ phải ghi assumption riêng, không xem “không cấp phiên” là “không ghi link” nếu SC chưa quyết.

Sau commit: dispatch SSE nếu linked mới; lỗi SSE không rollback dữ liệu. Callback HTML no-store, CSP hẹp, serialized payload escaped `<`/U+2028, `window.opener.postMessage(payload,exactOrigin)`; không wildcard, không token query/fragment. FE chỉ accept khi origin=BE origin, source=popup, requestId đúng và chưa consume, shape hợp lệ; cleanup listener/timer/window. Việc popup close/error/cancel là D05, không auto logout một session đã tồn tại ở tab khác.

### 7.3 Bootstrap, refresh và thu hồi

Đề xuất lưu một record localStorage `ishare.auth.v1` chứa tokens+exp+SessionUser+access. Bootstrap không tin record để cấp quyền: access chưa hết → GET /me; đã hết và có refresh → refresh rồi /me. Network lỗi → unavailable/retry, không xóa refresh như thể bị server revoke. Không token → guest; hạn chế flash app trước bootstrap ready. Mọi service protected vẫn DB gate.

Refresh lock thứ tự **User → LoginSession** cùng lệnh revoke để tránh deadlock. Có thể read hash→userId không khóa rồi lock User và lookup session hash khóa lại; rotate phải check hash còn current. Một raw refresh dùng thành công đổi hash+hai expiry trong tx cùng sid, ký token và trả sau commit; request song song token cũ sau đó 401, không tạo sid mới. Giữ nguyên phiên khác. Frontend single-flight trong tab và Web Locks giữa tab, đọc lại record sau lấy lock (tab khác có thể vừa rotate), một lần retry request đủ điều kiện. Fallback không Web Locks chưa có guarantee exactly-once: nhận 401 thì re-read record/latest /me trước clear để tránh xóa phiên tab thắng; cần kiểm integration, không promise loại hết race.

Schema hiện không lưu lịch sử refresh hash. Đủ để từ chối raw cũ vì không match, **không đủ để biết raw cũ thuộc sid nào rồi revoke family hoặc giữ hash history theo ADR**. D04 cần chốt mở rộng schema/history nếu yêu cầu detection attribution; không thêm reuse-revoke-all ngoài FR. Logout đề xuất xóa row đúng sid, làm access JWT còn hạn bị gate từ chối; không cần giả field revokedAt hiện chưa có. Nếu chọn retention khác cần schema decision.

### 7.4 Security chain đích

Tách OAuth authorization/callback chain cho transient state (session chỉ phục vụ OAuth state nếu cần) khỏi `/api/v1/**` stateless JWT. Public API allowlist theo method/path, không permitAll mọi /auth/**. API Bearer+refresh JSON không cookie auth thì disable CSRF cho API chain sau khi tích hợp cơ chế mới; không disable bootstrap hôm nay rồi coi đã an toàn. CORS exact FE origin 5173, BE 8080, headers Authorization/Content-Type; allowCredentials false cho API phù hợp source. OAuth navigation/state cookie không cần CORS credential API.

JWT HS256 tối thiểu 32-byte secret từ app.security.jwt.secret, Clock injected. RequestGateFilter sau JWT authentication, AccountGateImpl đọc user+session DTO, không traverse association khác owner; check session.userId=sub, row tồn tại, access expiry, trạng thái/role hiện tại. Expired access → 401; generic 401 có thể refresh tối đa một lần protected request, nhưng không login/refresh/logout loop. Bearer rejected khác expiry khó phân biệt bởi wire numeric: client retry once có refresh rồi nếu fail thành guest; ghi trade-off, không thêm TOKEN_EXPIRED wire.

## 8. Tiếp tục điều kiện truy cập đến kết quả cuối

| Đoạn | Dữ liệu đọc, gán và transaction | Kết quả/lỗi cuối |
|---|---|---|
| Verify link | Hash raw; lookup purpose EMAIL_VERIFICATION; lock User; re-read token/latest/purpose/used/sentAt. Link chỉ mới nhất và chưa dùng; expiresAt derived. markUsed + User.verifyEmail trong một tx; session theo GAP-SC-M01-002 | Hợp lệ EMAIL_VERIFIED, setup; 409 used/replaced giữ level; 410 quá 1h; đúng biên D02. Link đã used không hạ level dù current SETUP_COMPLETED |
| Resend | Lock User NONE; latest sentAt diff >=60s; create new hash/link cùng tx mark link cũ ineffective bằng latest semantics | 429 nếu <60s, state không đổi. Gửi SMTP trực tiếp sau commit là đề xuất tái sử dụng cũ nhưng nguồn mail failure mở D06; không áp EmailQueueJob sự kiện cho email auth khi chưa chốt |
| Complete setup | Check principal/sid; lock User EMAIL_VERIFIED; validate username 3–20 `[A-Za-z0-9_]`, lower unique kể cả DELETED; displayName strip 1–50, Unicode letters/numbers + space .,-_'(); optional theo M02. User.completeSetup + Profile create/update atomic | 200 SessionSnapshot, route POLICY/APP; 400 fields, 409 unique conflict, 409 VERIFY_EMAIL nếu NONE, 401 no session; không nâng level khi lỗi |
| Optional avatar setup | Storage upload ngoài tx, chỉ input file server-validated; tx gán trusted returned reference, không arbitrary client URL; DB fail thì best-effort delete newly uploaded file, retry cleanup theo storage policy chưa chốt | Dọn lỗi không đổi kết quả DB rollback; không sửa avatar cũ trước commit. Không ghi file payload/password vào log |
| Consent | Read current policy; lock User + current PolicyVersion read/lock nhất quán, compare submitted id; nếu đã consent trả access idempotently; else new PolicyConsent(now,user,current), save | 200 re-resolve; 409 nếu version changed, yêu cầu đọc lại. Current tính releasedAt, không isCurrent column. Không tự consent chỉ do mở /policy |
| Reject policy → logout | Revoke đúng sid; local clear tokens và lịch sử tìm kiếm, cross-tab auth sync cần phân biệt cùng localStorage login vs phiên khác thiết bị | Account vẫn ACTIVE, policy cũ giữ; không xóa L01 thiết bị khác |
| Reject policy → deactivate | Handoff Account workflow: current principal ACTIVE; User.status=DEACTIVATED, deactivatedAt=now, revokeAll; group kế nhiệm, dữ liệu hiển thị theo source | E109 SUCCESS tài khoản vô hiệu hóa; không consent mới; full cleanup contract thiết kế riêng, không endpoint giả trả success |
| Banned screen | FE GET /me/ban qua administration TV2; effective ban id và appeal eligibility từ server | Còn hạn + chưa appeal → hiện link current ban; pending/rejected → state tương ứng, không tạo appeal thứ hai; hết hạn chỉ OK |
| Ban expiry | Bắt buộc state trở ACTIVE đúng mốc và gate đọc được ngay, không chờ cron | D03 chưa có mapping banEndsAt; không code workaround query BanRepository trong user |
| Handoff appeal | /appeals/new?ref=<currentBanId>, vẫn BANNED và sid; TV2 xác nhận principal/current ban/deadline trước submit | E50 HANDED_OFF, không tự ACTIVE hoặc xem mọi appeal |

### 8.1 Transaction và ca lỗi sau mutation

Email login: save session thành công nhưng JWT signer hoặc commit lỗi → rollback session, HTTP 500, không token FE, L01 giữ nguyên. Setup: gán username/verification rồi Profile persistence lỗi → rollback cả User/Profile, FE giữ form và EMAIL_VERIFIED. Google link: ghi link+session+Notification rồi enqueue email lỗi → rollback mọi ghi bắt buộc, không SSE/TokenPair. Notification push lỗi sau commit → link/session/email record vẫn committed, callback thành công; DB là nguồn tải lại. Không ném SSE exception rồi trả 500 khiến FE tưởng rollback.

Mất kết nối sau commit: FE không tự kết luận session/link/setup đã rollback; không retry POST/PUT ngầm. Cho recheck /me nếu có token hoặc login lại thủ công; có thể có orphan session server do token chưa đến FE, cleanup theo retention cần chốt. Không bịa idempotency-key storage khi schema chưa có. Google attempt one-time không được replay callback để tạo nhiều session; sau callback mất đáp ứng bắt đầu OAuth mới.

## 9. Class diagrams

Sơ đồ server có nhiều lớp và rộng; bấm ảnh SVG để mở kích thước gốc rồi zoom. Không dùng thumbnail nhúng để đọc toàn bộ chữ ký; bảng §4 và §6 là contract đọc kèm.

Các lớp hiển thị là những thành phần thật sự tham gia thiết kế, không dùng bản rút gọn report. Sơ đồ server trình bày phối hợp và entity chính, chi tiết signature/query tại §4/§6/§7 là phần contract đi kèm. Mọi method thêm vào entity/service được giữ rõ là proposed.

```mermaid
classDiagram
    direction TB
    namespace View {
      class LoginPage {
        +emailField TextField
        +passwordField TextField
        +googleButton GoogleButton
        +alert InlineAlert
        -email string
        -password string
        -pending boolean
        -requestEpoch number
        +onSubmit() Promise~void~
        +onGoogle() Promise~void~
      }
      class VerifyEmailPage {
        +email string
        +resendButton Button
        -nextResendAt string
        -pending boolean
        +onResend() Promise~void~
        +onTokenArrival(token) Promise~void~
      }
      class AccountSetupPage {
        +usernameField TextField
        +displayNameField TextField
        +bioField TextArea
        +avatarControl AvatarUpload
        -input SetupRequest
        -fieldErrors FieldError[]
        +onComplete() Promise~void~
      }
      class PolicyConsentGate {
        +policy PolicyView
        -pending boolean
        +onAccept() Promise~void~
        +onLogout() Promise~void~
        +onDeactivate() Promise~void~
      }
      class BannedPage {
        +ban BanAccessView
        +okButton Button
        +appealLink string
        +onOk() Promise~void~
        +onAppeal() void
      }
    }
    namespace ClientServices {
      class UserApi {
        +login(input) Promise~AuthView~
        +me() Promise~SessionSnapshot~
        +verify(token) Promise~AuthView~
        +resend() Promise~VerificationView~
        +setup(input) Promise~SessionSnapshot~
        +acceptPolicy(id) Promise~AccessView~
        +logout() Promise~void~
      }
      class AdministrationApi {
        +myBan() Promise~BanAccessView~
      }
      class OAuthPopupClient {
        -popup Window
        -requestId string
        +open() Promise~OAuthOutcome~
        +receive(event) void
        +cleanup() void
      }
      class SharedApi {
        +baseUrl string
        +apiFetch(path,input,authMode) Promise~Object~
        +refreshOnce() Promise~boolean~
      }
      class AuthStore {
        -session AuthView
        -generation number
        +apply(auth) void
        +clear() void
        +bootstrap() Promise~void~
      }
      class AccessRouter {
        +resolve(access,safeNext) void
        +sanitizeNext(raw) string
      }
    }
    namespace Data {
      class AuthView {
        +accessToken string
        +refreshToken string
        +accessExpiresAt string
        +refreshExpiresAt string
        +user SessionUser
        +access AccessView
      }
      class AccessView {
        +destination Destination
        +policyVersionId number
      }
      class SessionUser {
        +id number
        +username string
        +displayName string
        +avatarUrl string
        +role SystemRole
      }
      class BanAccessView {
        +banId number
        +reason string
        +endsAt string
        +appealDeadline string
        +appealable boolean
        +appealStatus string
      }
      class PolicyView {
        +id number
        +version string
        +content string
      }
    }
    LoginPage --> UserApi
    LoginPage --> OAuthPopupClient
    VerifyEmailPage --> UserApi
    AccountSetupPage --> UserApi
    PolicyConsentGate --> UserApi
    BannedPage --> UserApi
    BannedPage --> AdministrationApi
    UserApi --> SharedApi
    AdministrationApi --> SharedApi
    UserApi --> AuthView
    AuthView *-- AccessView
    AuthView *-- SessionUser
    AuthStore o-- AuthView
    LoginPage --> AuthStore
    OAuthPopupClient --> AuthStore
    AuthStore --> AccessRouter
    AccessRouter --> AccessView
    BannedPage --> BanAccessView
    PolicyConsentGate --> PolicyView
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class AuthController {
        +login(request) ApiResponse~AuthView~
        +refresh(request) ApiResponse~AuthView~
        +logout(principal) ApiResponse~Void~
      }
      class MeController {
        +me(principal) SessionSnapshot
        +setup(principal,input) SessionSnapshot
        +acceptPolicy(principal,id) AccessView
      }
      class EmailVerificationController {
        +verify(token) AuthView
        +resend(principal) VerificationView
      }
      class AccountWorkflowController {
        +googleCallback(code,state) HtmlCallback
        +deactivate(principal) ApiResponse~Void~
      }
      class RequestGateFilter {
        +doFilterInternal(request,response,chain) void
      }
    }
    namespace Services {
      class AuthService {
        <<interface>>
        +login(command) AuthView
      }
      class AuthServiceImpl {
        +login(command) AuthView
      }
      class LoginAdmissionService {
        <<interface>>
        +admitAndIssue(snapshot,device) AuthView
      }
      class LoginAdmissionServiceImpl {
        +admitAndIssue(snapshot,device) AuthView
      }
      class SessionService {
        <<interface>>
        +issue(user,device,now) IssuedSession
        +refresh(raw,context) AuthView
        +revoke(userId,sid) void
      }
      class SessionServiceImpl {
        +issue(user,device,now) IssuedSession
        +refresh(raw,context) AuthView
        +revoke(userId,sid) void
      }
      class AccessDecisionService {
        <<interface>>
        +resolve(snapshot,maintenance,policy) AccessView
      }
      class AccessDecisionServiceImpl {
        +resolve(snapshot,maintenance,policy) AccessView
      }
      class ProfileService {
        <<interface>>
        +completeSetup(userId,input) SessionSnapshot
      }
      class ProfileServiceImpl {
        +completeSetup(userId,input) SessionSnapshot
      }
      class PolicyService {
        <<interface>>
        +current() PolicyView
        +accept(userId,versionId) AccessView
      }
      class PolicyServiceImpl {
        +current() PolicyView
        +accept(userId,versionId) AccessView
      }
      class EmailVerificationService {
        <<interface>>
        +verify(raw) AuthView
        +resend(userId,now) VerificationView
      }
      class EmailVerificationServiceImpl {
        +verify(raw) AuthView
        +resend(userId,now) VerificationView
      }
      class AccountWorkflowService {
        <<interface>>
        +completeGoogle(identity,attempt) OAuthOutcome
      }
      class AccountWorkflowServiceImpl {
        +completeGoogle(identity,attempt) OAuthOutcome
      }
      class GoogleAccountService {
        <<interface>>
        +resolveBySubjectOrEmail(identity) GoogleCandidate
        +linkAndAdmit(userId,identity,device) GoogleAdmission
      }
      class GoogleAccountServiceImpl {
        +resolveBySubjectOrEmail(identity) GoogleCandidate
        +linkAndAdmit(userId,identity,device) GoogleAdmission
      }
    }
    namespace SupportAndPorts {
      class AccessTokenService {
        +issue(userId,role,sid,now) IssuedToken
      }
      class TokenHasher {
        +newOpaqueToken() String
        +hash(raw) String
      }
      class PasswordEncoder {
        +matches(raw,hash) boolean
      }
      class AccountGate {
        <<interface>>
        +check(userId,sid,operation) GateDecision
      }
      class AccountGateImpl {
        +check(userId,sid,operation) GateDecision
      }
      class FeatureSwitchService {
        +isOn(name) boolean
      }
      class GoogleOAuthClient {
        +exchangeAndVerify(code,state) GoogleIdentity
      }
      class OAuthAttemptStore {
        +consume(state) OAuthAttempt
      }
      class NotificationService {
        +notifyLinked(userId,refs) void
      }
      class EmailQueueService {
        +enqueueLinked(userId,refs) void
      }
      class BanAccessQueryService {
        +currentForSelf(userId) BanAccessView
      }
    }
    namespace Repositories {
      class UserRepository {
        +findByEmail(email) Optional~User~
        +findByIdForUpdate(id) Optional~User~
        +findByGoogleLink(subject) Optional~User~
      }
      class LoginSessionRepository {
        +saveAndFlush(session) LoginSession
        +findByRefreshTokenForUpdate(hash) Optional~LoginSession~
        +deleteByIdAndUserId(sid,userId) void
      }
      class MagicLinkRepository {
        +findByTokenAndPurpose(hash,purpose) Optional~MagicLink~
        +latestForUser(userId,purpose) Optional~MagicLink~
      }
      class ProfileRepository {
        +findByUserId(userId) Optional~Profile~
        +save(profile) Profile
      }
      class PolicyVersionRepository {
        +current() PolicyVersion
      }
      class PolicyConsentRepository {
        +existsByUserAndPolicy(userId,policyId) boolean
        +save(consent) PolicyConsent
      }
    }
    namespace Entities {
      class User {
        +id Long
        +email String
        +password String
        +role UserRole
        +status AccountStatus
        +verificationLevel VerificationLevel
        +googleLink String
        +username String
        +displayName String
        +recheckCredentialAndState(snapshot) void
        +linkGoogle(subject) void
        +verifyEmail() void
        +completeSetup(input) void
      }
      class LoginSession {
        +id Long
        +device String
        +accessExpiresAt Instant
        +refreshToken String
        +refreshExpiresAt Instant
        +rotateRefresh(hash,accessExp,refreshExp) void
      }
      class MagicLink {
        +purpose MagicLinkPurpose
        +token String
        +sentAt Instant
        +isUsed boolean
        +markUsed() void
      }
      class Profile {
        +avatar String
        +bio String
        +gradeLevel GradeLevel
        +Profile(avatar,bio,gradeLevel,user)
        +updateOptionalFields(avatar,bio,gradeLevel) void
      }
      class PolicyVersion {
        +version String
        +content String
        +releasedAt Instant
      }
      class PolicyConsent {
        +agreedAt Instant
      }
    }
    AuthController --> AuthService
    AuthServiceImpl ..|> AuthService
    AuthServiceImpl --> LoginAdmissionService
    AuthServiceImpl --> UserRepository
    AuthServiceImpl --> PasswordEncoder
    LoginAdmissionServiceImpl ..|> LoginAdmissionService
    LoginAdmissionServiceImpl --> UserRepository
    LoginAdmissionServiceImpl --> AccessDecisionService
    LoginAdmissionServiceImpl --> SessionService
    SessionServiceImpl ..|> SessionService
    SessionServiceImpl --> LoginSessionRepository
    SessionServiceImpl --> AccessTokenService
    SessionServiceImpl --> TokenHasher
    SessionServiceImpl --> UserRepository
    AccessDecisionServiceImpl ..|> AccessDecisionService
    AccessDecisionServiceImpl --> FeatureSwitchService
    AccessDecisionServiceImpl --> PolicyVersionRepository
    AccessDecisionServiceImpl --> PolicyConsentRepository
    AccountGateImpl ..|> AccountGate
    AccountGateImpl --> AccessDecisionService
    AccountGateImpl --> UserRepository
    AccountGateImpl --> LoginSessionRepository
    RequestGateFilter --> AccountGate
    MeController --> ProfileService
    MeController --> PolicyService
    ProfileServiceImpl ..|> ProfileService
    ProfileServiceImpl --> UserRepository
    ProfileServiceImpl --> ProfileRepository
    PolicyServiceImpl ..|> PolicyService
    PolicyServiceImpl --> PolicyVersionRepository
    PolicyServiceImpl --> PolicyConsentRepository
    EmailVerificationServiceImpl ..|> EmailVerificationService
    EmailVerificationController --> EmailVerificationService
    EmailVerificationServiceImpl --> MagicLinkRepository
    EmailVerificationServiceImpl --> UserRepository
    AccountWorkflowController --> GoogleOAuthClient
    AccountWorkflowController --> OAuthAttemptStore
    AccountWorkflowController --> AccountWorkflowService
    AccountWorkflowServiceImpl ..|> AccountWorkflowService
    AccountWorkflowServiceImpl --> GoogleAccountService
    AccountWorkflowServiceImpl --> NotificationService
    AccountWorkflowServiceImpl --> EmailQueueService
    GoogleAccountServiceImpl ..|> GoogleAccountService
    GoogleAccountServiceImpl --> UserRepository
    GoogleAccountServiceImpl --> SessionService
    UserRepository --> User
    LoginSessionRepository --> LoginSession
    MagicLinkRepository --> MagicLink
    ProfileRepository --> Profile
    PolicyVersionRepository --> PolicyVersion
    PolicyConsentRepository --> PolicyConsent
    User "1" -- "0..*" LoginSession : R-M01-03
    User "1" -- "0..*" MagicLink : R-M01-01
    User "1" -- "0..*" PolicyConsent : R-M01-04
    PolicyVersion "1" -- "0..*" PolicyConsent : R-M01-05
    User "1" -- "0..1" Profile : profile owner
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 10. Sequence và diễn giải thực thi

Chia theo các đoạn có boundary/transaction khác nhau trong cùng hành trình. Dùng chung AccessDecisionService cho email/Google/refresh; không ba cổng với rule khác nhau. Các matrix E tại §11 nối tới nhóm execution này. Main và alternatives trong sequence là các lần thực thi độc lập.


### 10.1 Client — email login, bootstrap và định tuyến

```mermaid
sequenceDiagram
    autonumber
    actor U as Guest
    participant P as LoginPage
    participant A as UserApi
    participant H as SharedApi
    participant S as Server
    participant T as AuthStore
    participant R as AccessRouter
    U->>P: Nhập email và mật khẩu, submit
    P->>P: validateRequired(), setPending(true)
    P->>A: login(LoginRequest)
    A->>H: apiFetch(login, input, public)
    H->>S: POST /api/v1/auth/login
    alt HTTP 200
    S-->>H: ApiResponse(AuthView)
    H-->>A: unwrap and validate AuthView
    A-->>P: AuthView
    P->>T: apply(auth, requestEpoch)
    T->>R: resolve(access, safeNext)
    R->>R: APP or VERIFY_EMAIL or SETUP or BANNED or POLICY
    else HTTP 400, 401, 403 or 503
    S-->>H: ApiResponse(LoginFailureData or errors)
    H-->>A: ApiError(status, data)
    A-->>P: LoginErrorData
    P->>P: showLocalError(), keepEmail()
    end
    P->>P: finally setPending(false)
    opt Mở lại ứng dụng với record đã lưu
    T->>A: me() or refreshOnce() then me()
    A->>H: apiFetch(me, authenticated)
    H->>S: GET /api/v1/me
    S-->>H: SessionSnapshot or gate response
    H-->>T: validated snapshot or unavailable
    T->>R: resolve current access
    end
```

[![10.1 Client — email login, bootstrap và định tuyến](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Guest nhập email và mật khẩu vào form rồi gửi; mật khẩu giữ nguyên khoảng trắng để xác thực đúng giá trị gốc.
2. LoginPage kiểm các trường bắt buộc và khóa submit trong lần gửi hiện tại; không áp giới hạn mật khẩu đăng ký lên thao tác login.
3. Page đóng gói email, password và tên thiết bị thành LoginRequest để feature API làm một thao tác đăng nhập.
4. UserApi gửi request với chế độ public để không đính token cũ hoặc tự refresh khi credentials bị từ chối.
5. SharedApi gọi đúng BE origin và JSON endpoint; Server là boundary duy nhất của backend trong sơ đồ client.
6. Backend trả envelope có token và đích truy cập đã tính; BANNED hay SETUP không được hiểu là quyền vào app đầy đủ.
7. SharedApi kiểm code số khớp status, giải mã data và kiểm shape trước khi feature sử dụng kết quả.
8. UserApi trả dữ liệu phiên đúng kiểu cho handler, không tự chọn route dựa vào message tiếng Việt.
9. Page chỉ nhận kết quả nếu generation của lần login còn hiện hành; AuthStore lưu một record atomic để không trộn hai token pair.
10. AuthStore cung cấp AccessView cho router; safeNext đã được lọc chỉ có hiệu lực khi destination là APP.
11. Router hiển thị đúng boundary tiếp theo; các màn hình hạn chế không bị route next hoặc role cache vượt qua.
12. Server trả lỗi có cấu trúc cho input, credentials, deactivated hoặc maintenance; không phát phiên mới trên các rejection này.
13. SharedApi giữ HTTP status và payload domain trong ApiError; không dựng businessCode hay kích hoạt refresh cho login.
14. Feature API chuyển lỗi cho LoginPage để trang sở hữu lỗi field và trạng thái sai thông tin/Google-only/bảo trì.
15. Page giữ email và thông tin cần sửa, hiển thị lỗi tương ứng artboard; không điều hướng đến app hoặc tự kích hoạt tài khoản.
16. Handler mở lại nút khi request kết thúc nếu component/lần gửi vẫn còn hiện hành, tránh state update sau unmount.
17. Bootstrap phải xác minh record qua backend; token hết hạn được refresh trước, không dùng localStorage làm bằng chứng quyền.
18. Feature yêu cầu snapshot tài khoản hiện hành; SharedApi giới hạn một refresh và không lặp vô hạn.
19. Backend kiểm sid và trạng thái DB để ban, role hay policy thay đổi có hiệu lực dù access token chưa hết hạn.
20. Server trả user/access hiện hành hoặc quyết định gate, phân biệt với network outage chưa có kết quả xác thực.
21. AuthStore áp snapshot hợp lệ; mạng lỗi cho retry và không xóa refresh như thể phiên đã bị thu hồi.
22. Router áp quyết định mới nhất trước khi cho thấy nội dung bảo vệ để tránh flash app từ cache cũ.

<!-- sequence-steps:authored:end -->


### 10.2 Server — email credentials, admission và phiên atomic

```mermaid
sequenceDiagram
    autonumber
    participant C as AuthController
    participant A as AuthServiceImpl
    participant R as UserRepository
    participant P as PasswordEncoder
    participant D as LoginAdmissionServiceImpl
    participant E as User
    participant G as AccessDecisionServiceImpl
    participant F as FeatureSwitchService
    participant SS as SessionServiceImpl
    participant H as TokenHasher
    participant LS as LoginSession
    participant SR as LoginSessionRepository
    participant J as AccessTokenService
    C->>A: login(command)
    A->>R: findByEmail(normalizedEmail)
    R-->>A: User credential snapshot or empty
    A->>P: matches(rawPassword, hashOrDummy)
    P-->>A: matches or rejection
    alt Credential không hợp lệ
    A-->>C: authentication failure, no writes
    else Credential hợp lệ
    A->>D: admitAndIssue(snapshot, device)
    D->>R: findByIdForUpdate(userId)
    R-->>D: managed User
    D->>E: recheckCredentialAndState(snapshot)
    D->>F: isOn(MAINTENANCE)
    F-->>D: maintenance flag
    D->>G: resolve(snapshot, maintenance, policy)
    G-->>D: AccessView or rejection
    alt Admission rejected
    D-->>A: rollback and typed rejection
    A-->>C: rejection for HTTP mapping
    else Admission allowed
    D->>SS: issue(user, device, now)
    SS->>H: newOpaqueToken(), hash(raw)
    H-->>SS: rawRefresh and refreshHash
    SS->>LS: new LoginSession(device, now+1h, hash, now+30d, user)
    SS->>SR: saveAndFlush(session)
    SR-->>SS: sessionId
    SS->>J: issue(userId, role, sessionId, now)
    J-->>SS: IssuedToken
    SS-->>D: IssuedSession
    D->>D: construct AuthView, commit at proxy boundary
    D-->>A: committed AuthView
    A-->>C: AuthView
    end
    end
```

[![10.2 Server — email credentials, admission và phiên atomic](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller bind và validate LoginRequest rồi gọi use case, không tự truy repository hoặc phát token.
2. AuthService đọc snapshot credentials trong module user; tài khoản bị xóa không được nhận diện lại bằng email đã giải phóng.
3. Repository trả snapshot cần thiết; ORM hydration là ngầm, không có lời gọi constructor entity giả.
4. PasswordEncoder xác thực chuỗi nguyên gốc ngoài write lock; empty/deleted dùng dummy work, password null xử lý Google-only riêng.
5. Kết quả false dẫn 401 không có mutation; Google-only có payload cho đúng thông báo UI, không mở phiên.
6. Use case trả lỗi để framework advice ánh xạ HTTP; không gọi ApiExceptionHandler như một service và không tạo LoginSession.
7. AuthService chuyển snapshot đã xác thực sang bean transactional riêng để Spring proxy thực sự mở transaction.
8. Admission khóa tài khoản theo thứ tự chung User trước Session để chặn thay đổi trạng thái/credentials đồng thời.
9. Repository trả entity managed; chỉ đọc fields owner user, không traverse Ban hoặc Notification của module khác.
10. Caller kiểm password hash vẫn trùng snapshot và đọc role/status/verification hiện hành trước quyết định cấp quyền.
11. Admission đọc công tắc thật ở backend thay vì tin public config hoặc lựa chọn ADMIN từ request.
12. Giá trị công tắc được dùng với role DB hiện tại; ADMIN chỉ vượt maintenance, không vượt trạng thái tài khoản.
13. AccessDecisionService áp thứ tự maintenance, trạng thái, verification và consent, giữ các quyết định chưa chốt GAP-SC-M01-002/D03 rõ ràng.
14. APP, VERIFY_EMAIL, SETUP, BANNED hoặc POLICY là đích thực sự; DEACTIVATED/DELETED hay maintenance bị từ chối trước tạo phiên.
15. Transaction không tạo session; rollback bảo toàn user và các phiên thiết bị khác.
16. Controller nhận rejection để advice trả 401/403/503 đúng contract; token không có trong body lỗi.
17. Admission gọi service phiên trong cùng transaction đang mở, không dùng REQUIRES_NEW làm session commit trước account gate.
18. TokenHasher tạo refresh ngẫu nhiên và hash SHA-256; raw chỉ dùng cho response, DB không giữ raw.
19. Cặp này được giữ trong bộ nhớ trong lệnh, không log; raw không dùng làm sid.
20. Service dựng entity bằng constructor mapping có thật, với expiry dựa trên cùng Clock và reference User managed.
21. Repository lưu session owner user và flush để có generated ID trước khi tạo JWT sid.
22. ID vừa sinh là định danh phiên thiết bị; không ghi đè phiên L01 đã có.
23. AccessTokenService ký JWT một giờ chứa sub/roles/sid; lỗi ký phải thoát transaction để rollback session.
24. Service nhận token/expiry, không phát cookie refresh; hạn chế access vẫn do gate DB kiểm trên request tiếp theo.
25. Kết quả gồm tokens và thời hạn để Admission map cùng user/access thành AuthView, không trả JPA entity.
26. Proxy chỉ trả kết quả sau commit thành công; commit lỗi làm session rollback và không serialize token.
27. AuthService nhận phiên đã commit, không phát SSE vô điều kiện cho login email không có nghiệp vụ cần thông báo.
28. Controller đóng gói ApiResponse code 200 sau khi transaction đã kết thúc, kể cả đích hạn chế như BANNED.

<!-- sequence-steps:authored:end -->


### 10.3 Client — Google popup và bàn giao có kiểm nguồn

```mermaid
sequenceDiagram
    autonumber
    actor U as Guest
    participant P as LoginPage
    participant O as OAuthPopupClient
    participant B as BackendPopupWindow
    participant S as Server
    participant T as AuthStore
    participant R as AccessRouter
    U->>P: Chọn Tiếp tục với Google
    P->>O: open(requestId)
    O->>B: window.open(BE authorization URL)
    B->>S: OAuth authorization and callback navigation
    S-->>B: no-store callback HTML with OAuthOutcome
    B->>O: postMessage(outcome, exact FE origin)
    O->>O: validate origin, source, requestId, shape and one-time
    alt Existing account admitted
    O->>T: apply(AuthView)
    T->>R: resolve(access,safeNext)
    else Identity chưa thuộc account
    O-->>P: signup continuation handle
    P->>P: open registration consent dialog
    else Authentication denied or provider failure
    O-->>P: safe outcome or proposed cancellation state
    P->>P: keep LoginPage and show local result
    end
    O->>O: cleanup listeners, timer and popup reference
```

[![10.3 Client — Google popup và bàn giao có kiểm nguồn](diagrams/google-client-sequence.svg)](diagrams/google-client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Guest chọn đúng GoogleButton trên trang login; đây chưa phải đồng ý tạo tài khoản mới.
2. Page khởi tạo attempt riêng và chuyển sang pending Google; helper sở hữu popup/listener/timer để có cleanup nhất quán.
3. Popup mở navigation BE, không FE nhận idToken rồi POST /auth/google; requestId chỉ tương quan phản hồi.
4. Backend/provider hoàn tất redirect/code/state; chi tiết Google là backend boundary, không trộn domain provider vào FE token issuance.
5. Backend chỉ trả callback chứa outcome an toàn sau commit, không đặt tokens vào URL hoặc location hash.
6. Callback gửi cho opener với origin FE cố định, không wildcard và không gửi provider token.
7. Helper kiểm nguồn là BE, window source đúng popup, request hiện hành và payload hợp lệ trước khi tin token.
8. Token pair iShare được persist atomically; không cần người dùng xác nhận việc tự liên kết email đã được backend xử lý.
9. Router áp lane APP/setup/ban/policy, không tự cho APP chỉ vì Google xác thực thành công.
10. Popup trả handoff danh tính đã xác minh bound một lần; không tạo phiên vào account giả định.
11. Page mở state google-consent của artboard, yêu cầu đồng ý rõ ràng và bàn giao SC-M01-001; hủy không tạo account.
12. Maintenance/deactivated dùng typed domain outcome; provider cancel/error là đề xuất D05 cần review, không tự gán rule nguồn mới.
13. Trang giữ lựa chọn đăng nhập, không hủy phiên thiết bị khác hoặc tự liên kết từ dữ liệu FE.
14. Mọi đường kết thúc gỡ listener/timer để popup cũ hoặc message replay không ghi đè phiên hiện hành.

<!-- sequence-steps:authored:end -->


### 10.4 Server — Google identity, linking và thông báo atomic

```mermaid
sequenceDiagram
    autonumber
    participant C as AccountWorkflowController
    participant O as OAuthAttemptStore
    participant G as GoogleOAuthClient
    participant W as AccountWorkflowServiceImpl
    participant A as GoogleAccountServiceImpl
    participant R as UserRepository
    participant U as User
    participant D as AccessDecisionServiceImpl
    participant SS as SessionService
    participant N as NotificationService
    participant E as EmailQueueService
    participant SSE as SseService
    C->>O: consume(state)
    O-->>C: OAuthAttempt or reject
    C->>G: exchangeAndVerify(code,state)
    G-->>C: GoogleIdentity(sub,email,verifiedName)
    C->>W: completeGoogle(identity,attempt)
    W->>W: begin required write transaction
    W->>A: resolveBySubjectOrEmail(identity)
    A->>R: findByGoogleLink then findByEmail
    R-->>A: candidate account or none
    alt No existing account
    A-->>W: SignupRequired(identityHandle)
    else Existing account
    A->>R: findByIdForUpdate(candidateId)
    R-->>A: managed User
    A->>D: precheck admission with current DB state
    D-->>A: access or rejection or open-decision path
    break Admission rejected or unresolved source decision
    A-->>W: rejection without session
    W-->>C: rollback and safe denied outcome
    end
    opt Link mới trên đường đã được quyết định cho phép
    A->>U: linkGoogle(sub), verifyEmail when NONE
    end
    A->>D: resolve after link verification change
    D-->>A: current AccessView after linking
    A->>SS: issue(user,device,now)
    SS-->>A: IssuedSession
    A-->>W: GoogleAdmission(AuthView,linkedNow)
    opt linkedNow
    W->>N: notifyLinked(userId,refs)
    W->>E: enqueueLinked(userId,refs)
    end
    end
    W->>W: commit required writes
    opt committed linkedNow
    W->>SSE: send(userId,notificationCreated)
    end
    W-->>C: committed OAuthOutcome
    C->>C: write escaped callback HTML, no-store, exact target origin
```

[![10.4 Server — Google identity, linking và thông báo atomic](diagrams/google-server-sequence.svg)](diagrams/google-server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Callback kiểm và consume OAuth state một lần, bound browser attempt/PKCE/nonce; không chấp nhận code không có attempt hợp lệ.
2. Attempt cung cấp requestId và browser context đã được server lưu; expired/replayed attempt không được cấp phiên.
3. Provider code exchange và verify identity diễn ra ngoài write transaction để không giữ khóa DB khi Google chậm.
4. Client trả sub/email đã kiểm issuer/audience/expiry/email_verified, không phải dữ liệu FE tự khai.
5. Controller gọi workflow entry không transactional bao toàn external I/O; workflow dùng TransactionTemplate cho các ghi bắt buộc.
6. Một transaction bao link, phiên và notification/email khi cần; service con tham gia cùng transaction, không commit riêng.
7. GoogleAccountService owner user ưu tiên sub rồi email hiện hành, không match account DELETED qua email đã bị xóa.
8. Queries chỉ đọc users owner user; không truy repository notification hoặc administration.
9. Kết quả none là handoff đăng ký, không bằng chứng được tạo account không consent.
10. Service trả one-time continuation để registration kiểm consent/pause/maintenance; không có User hay LoginSession mới.
11. Lock User và kiểm lại sub/email, role/status/verification nhằm tránh link cạnh tranh hoặc đọc snapshot cũ.
12. ORM trả entity managed; caller chỉ thao tác fields user trong owner service.
13. Gate được áp cho identity Google như email; ordering side effect trong maintenance giữ D01, không vẽ như đã được phê duyệt.
14. Nếu trường hợp cần D01 chưa quyết thì không đánh code-ready; allowed path mới tiếp tục mutation đã mô tả.
15. GoogleAccountService dừng trước link/session trên nhánh đã chốt là reject; nhánh side effect chưa quyết được giữ pending thay vì tự đoán.
16. Workflow không trả token trên rejection, rollback mọi ghi chưa commit và bàn giao kết quả an toàn cho callback.
17. User nhận sub, giữ password hiện có và chỉ nâng NONE lên EMAIL_VERIFIED; không downgrade hoặc tự complete setup.
18. Sau link mới có thể nâng NONE lên EMAIL_VERIFIED nên phải tính lại destination, không trả VERIFY_EMAIL từ snapshot trước mutation.
19. Kết quả sau link là SETUP hoặc lane hiện hành tương ứng; không để client dùng AccessView stale.
20. SessionService tạo sid/token trong transaction chung như email path; BANNED vẫn chỉ có quyền hạn chế.
21. Service trả session data để tạo GoogleAdmission gồm linkedNow và AccessView, không serialize entity.
22. Workflow biết có thực sự link mới để không gửi lại thông báo trên mỗi login Google đã liên kết.
23. NotificationService lưu GOOGLE_LINKED cho chủ tài khoản trong cùng transaction với link/session theo FR04.05.
24. EmailQueueService ghi email bảo mật bền; lỗi tại đây rollback cả link/session/Notification, không gọi SMTP ở transaction.
25. Chỉ sau commit mới cho callback trả AuthView; SignupRequired không có các ghi account/session vừa liệt kê.
26. SSE là best-effort sau commit; lỗi gửi không biến kết quả login/link đã commit thành rollback hoặc HTTP lỗi giả.
27. Controller nhận outcome an toàn cho callback HTML, bao gồm AuthView hoặc handoff đăng ký, không bao raw provider credentials.
28. Callback escape dữ liệu và CSP để không chèn script qua tên/email, không ghi token vào log hay URL và đóng vòng navigation an toàn.

<!-- sequence-steps:authored:end -->


### 10.5 Client — xác minh, thiết lập, chính sách và màn hình ban

```mermaid
sequenceDiagram
    autonumber
    actor U as Chủ tài khoản
    participant R as AccessRouter
    participant V as VerifyEmailPage
    participant P as AccountSetupPage
    participant C as PolicyConsentGate
    participant B as BannedPage
    participant A as UserApi
    participant BA as AdministrationApi
    participant H as SharedApi
    participant S as Server
    participant T as AuthStore
    alt destination VERIFY_EMAIL
    R->>V: render email and current verification state
    U->>V: Gửi lại hoặc mở magic link
    V->>A: resend() or verify(rawToken)
    A->>H: request verification endpoint
    H->>S: POST resend or verify-email
    S-->>H: verification result or expired,used,replaced
    H-->>V: typed result
    V->>T: apply verified AuthView when successful
    end
    opt destination SETUP
    R->>P: render current profile draft
    U->>P: Nhập username và displayName, chọn tùy chọn, Hoàn tất
    P->>A: setup(multipart input)
    A->>H: PUT setup with current sid
    H->>S: PUT /api/v1/me/setup
    S-->>H: SessionSnapshot or field errors
    H-->>P: snapshot or errors
    P->>T: update snapshot after successful commit
    end
    alt destination POLICY
    R->>C: render currentPolicy
    U->>C: Đồng ý hoặc chọn đường thoát
    C->>A: acceptPolicy(id) or logout() or deactivateSelf()
    A->>H: send selected command
    H->>S: consent or logout or deactivate
    S-->>H: new AccessView or completed exit
    H-->>C: typed outcome
    C->>T: update access or clear local session/history
    else destination BANNED
    R->>B: render banned boundary
    B->>BA: myBan()
    BA->>H: apiFetch(current ban endpoint)
    H->>S: GET /api/v1/me/ban
    S-->>H: BanAccessView
    H-->>BA: unwrap BanAccessView
    BA-->>B: show eligible appeal or only OK
    U->>B: OK hoặc Gửi khiếu nại
    B->>A: logout() when OK
    A->>H: POST logout
    H->>S: POST /api/v1/auth/logout
    S-->>H: 200 after revoke
    H-->>T: clear session and browser search history
    end
```

[![10.5 Client — xác minh, thiết lập, chính sách và màn hình ban](diagrams/continuation-client-sequence.svg)](diagrams/continuation-client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Router chỉ mở bước 2, không cho tài khoản NONE vào setup hoặc app; email hiển thị đến từ state tin cậy, không sample artboard.
2. Người dùng yêu cầu resend theo cooldown hoặc mở token từ email; link token chỉ giữ trong memory sau khi đọc URL.
3. Page gọi feature operation tương ứng, không tự đổi verificationLevel hoặc reset countdown khi server chưa nhận.
4. Feature API map payload và auth mode; quyền phiên tiếp tục ở GAP-SC-M01-002 cần được chốt trước implementation đầy đủ.
5. Backend kiểm token/latest/used/thời hạn hoặc cooldown, không tin countdown FE.
6. Server trả state thật; dùng lại link không hạ mức tài khoản, lỗi giữ giao diện có đường resend/login theo handoff.
7. Page hiển thị lỗi/cooldown hoặc nhận phiên/snapshot đã verify, không coi HTTP bất kỳ là xác minh thành công.
8. Chỉ kết quả thành công được áp vào session; AccessRouter sẽ mở setup đúng quyền.
9. Setup lấy username/displayName hiện hành, tên Google có thể điền sẵn nhưng người dùng được sửa; optional không ép nhập.
10. Actor gửi định danh và trường optional theo nguồn, không tự chọn userId/verificationLevel.
11. Page map form cùng optional avatar file; lỗi field sẽ quay về đúng control.
12. Feature gửi principal qua Bearer, không nhét identity từ local userId làm authority.
13. Server validate trạng thái/unique và ghi User/Profile atomic; NONE hoặc no sid bị chặn.
14. Commit thành công trả user/access mới; validation/DB rollback giữ EMAIL_VERIFIED và dữ liệu cũ.
15. Page cập nhật lỗi theo field, giữ input để sửa; không clear form khi 409 username.
16. AuthStore nhận user/access cập nhật, giữ phiên thiết bị hiện tại và không tạo sid thứ hai từ FE.
17. Policy gate chặn app và cho đọc chính sách hiện hành, không bỏ qua vì đã có token.
18. Người dùng chọn đồng ý; nếu từ chối chỉ có logout hoặc deactivate phù hợp trạng thái ACTIVE.
19. Các lựa chọn là ba command độc lập; mở tài liệu policy không tạo bản ghi consent.
20. Feature map đúng method/path và dữ liệu; không gộp consent cùng logout để vô tình ghi đồng ý.
21. Server tái kiểm current version/current principal và áp transaction riêng của command.
22. Accept trả access mới hoặc 409 version đổi; logout/deactivate không làm user được consent phiên bản mới.
23. Policy gate xử lý kết quả của lựa chọn thật; không dựa message để suy tài khoản đã deactivate.
24. Accept cập nhật access; exit xóa state và history sau thao tác phù hợp, giữ kết quả chưa xác định khi network fail.
25. Router chỉ mở màn hình bị khóa, không APP hoặc MyAppeals; role ADMIN không bỏ qua ban.
26. Boundary gọi feature API administration lấy ban đang hiệu lực của principal, không tự đọc dữ liệu chế tài từ user DTO.
27. AdministrationApi chuyển request qua SharedApi với auth mode hiện hành, không tạo cửa HTTP riêng thiếu gate.
28. Endpoint owner administration kiểm đúng current user và ban hiện hành, không dùng banId tùy ý.
29. Server trả reason, id, deadline, appealable, existing appeal status và serverNow để UI hiển thị đúng.
30. SharedApi giải mã envelope thành dữ liệu ban có kiểu, không so message để xác định quyền khiếu nại.
31. UI ẩn countdown/nút khi hết hạn hoặc đã appeal, hiển thị pending/rejected theo source; không tự tính chính sách từ label.
32. Actor chọn logout thiết bị hiện tại hoặc handoff current ban sang M09; đây là hai kết quả khác nhau.
33. OK gọi revoke sid thật; mở appeal chỉ điều hướng với ref current ban và giữ phiên hạn chế.
34. SharedApi gửi đúng session hoặc refresh fallback được contract cho phép, không revoke toàn bộ user.
35. Server thu hồi P01; các thiết bị khác như L01 vẫn còn.
36. Response thành công xác nhận revoke command đã hoàn tất; network mất không có bằng chứng này.
37. AuthStore xóa tokens và lịch sử cục bộ; không gọi đây là logout mọi thiết bị và không đổi trạng thái BANNED.

<!-- sequence-steps:authored:end -->


### 10.6 Server — hoàn tất verification, setup và consent

```mermaid
sequenceDiagram
    autonumber
    participant RF as RequestGateFilter
    participant C as MeController
    participant VC as EmailVerificationController
    participant G as AccountGateImpl
    participant V as EmailVerificationServiceImpl
    participant R as UserRepository
    participant U as User
    participant MR as MagicLinkRepository
    participant M as MagicLink
    participant P as ProfileServiceImpl
    participant PR as ProfileRepository
    participant F as Profile
    participant PS as PolicyServiceImpl
    participant PV as PolicyVersionRepository
    participant PC as PolicyConsentRepository
    participant E as PolicyConsent
    participant D as AccessDecisionServiceImpl
    alt Verify magic link
    VC->>V: verify(rawToken)
    V->>MR: findByTokenAndPurpose(hash,EMAIL_VERIFICATION)
    MR-->>V: link metadata or empty
    break Token not found
    V-->>VC: 400 invalid token, no writes
    end
    V->>R: findByIdForUpdate(userId)
    R-->>V: managed User
    V->>MR: latestForUser and re-read token
    MR-->>V: current token state
    break Used or replaced or expired link
    V-->>VC: 409 or 410, no mutation
    end
    V->>M: markUsed()
    V->>U: verifyEmail()
    V->>V: commit managed flush, session continuation per GAP-SC-M01-002
    V-->>VC: verified result or typed error
    else Complete setup
    RF->>G: check(userId,sid,SETUP)
    G-->>RF: allow or restricted access
    break Gate rejects request
    RF->>RF: write 401 or restricted 403 envelope and stop
    end
    RF->>C: continue permitted setup request
    C->>P: completeSetup(userId,input)
    P->>R: findByIdForUpdate(userId)
    R-->>P: managed User
    P->>U: completeSetup(validatedInput)
    P->>PR: findByUserId(userId)
    PR-->>P: existing Profile or empty
    alt Profile chưa tồn tại
    P->>F: new Profile(avatar,bio,gradeLevel,user)
    else Profile đã tồn tại
    P->>F: updateOptionalFields(avatar,bio,gradeLevel)
    end
    P->>PR: save(profile)
    alt Profile persistence fails
    PR-->>P: persistence exception
    P-->>C: rollback User and Profile, mapped error
    else Persistence succeeds
    PR-->>P: managed Profile
    P->>D: resolve(current user,config,policy)
    D-->>P: AccessView
    P->>P: commit and map SessionSnapshot
    P-->>C: SessionSnapshot or field errors
    end
    else Accept current policy
    C->>PS: accept(principalUserId,versionId)
    PS->>R: findByIdForUpdate(userId)
    PS->>PV: current() and compare submitted id
    PV-->>PS: current PolicyVersion
    break Submitted policy no longer current
    PS-->>C: 409 and current PolicyView, no consent
    end
    PS->>PC: existsByUserAndPolicy(userId,currentId)
    PC-->>PS: alreadyAccepted
    opt Chưa có consent hiện hành
    PS->>E: new PolicyConsent(now,user,current)
    PS->>PC: save(consent)
    end
    PS->>D: resolve after consent
    D-->>PS: current AccessView
    PS->>PS: commit before returning access
    PS-->>C: AccessView or stale-policy conflict
    end
```

[![10.6 Server — hoàn tất verification, setup và consent](diagrams/continuation-server-sequence.svg)](diagrams/continuation-server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Verification controller nhận token công khai tương đương bearer, không dùng userId từ input để xác minh tài khoản khác.
2. Service hash raw, lookup đúng purpose, đọc owner userId để khóa theo thứ tự chuẩn.
3. Không có token thì reject, không tạo User/Session; metadata chỉ dùng nội bộ, không gửi raw hash về FE.
4. Token không tồn tại kết thúc trước khi khóa user; không dùng userId rỗng hoặc tạo tài khoản mới.
5. Lock User serializes resend và verify; sau lock phải re-read link/latest để tránh token vừa bị thay thế.
6. User hiện hành cung cấp status/level để không hạ verification hoặc xác minh tài khoản không hợp lệ.
7. Service kiểm used, latest, sentAt và expiry dẫn xuất; biên đúng 1h còn D02.
8. Nếu used/replaced/expired thì trả lỗi không mutation; không tự đánh used cho token sai.
9. Đường lỗi kết thúc trước markUsed/verifyEmail, giữ mức hiện hành và UI tương ứng; biên đúng hạn chưa phê duyệt vẫn chặn riêng.
10. Trên đường hợp lệ, caller đánh dấu link đã dùng trong cùng transaction với nâng verification.
11. Entity chuyển NONE lên EMAIL_VERIFIED, không ghi SETUP_COMPLETED khi chưa có định danh hợp lệ.
12. JPA dirty checking lưu link/user atomic; cơ chế session chuyển tiếp phải theo quyết định GAP-SC-M01-002, không vẽ constructor giả cho hydration.
13. Controller trả phiên/snapshot theo contract được chốt; lỗi rollback bảo toàn level/link, không giả tất cả case success.
14. Filter kiểm principal, sid và operation allowlist trước controller use case; NONE hoặc phiên mất không được đặt định danh.
15. Kết quả chỉ cho setup khi phù hợp status/verification; filter sở hữu nhánh dừng trước controller.
16. ApiResponseWriter xuất lỗi an toàn trước controller; không gọi ProfileService và không thay đổi account.
17. Chỉ request qua gate mới tới controller; domain service vẫn kiểm lại dưới transaction chống race.
18. Service nhận identity từ principal và fields form, không cho body set role/status/totalPoints.
19. Lock tái kiểm EMAIL_VERIFIED, validate username/displayName và uniqueness; DB constraint xử lý race giữa hai user.
20. Entity managed được dùng trong transaction để đảm bảo User và Profile cùng rollback nếu một ghi lỗi.
21. Entity gán username giữ case, displayName đã strip và verificationLevel SETUP_COMPLETED; chỉ sau validate hợp lệ.
22. Profile được đọc từ owner user, không assume luôn có hoặc tạo duplicate one-to-one.
23. Snapshot quyết định update hoặc create; constructor Profile có thật sẽ nhận owning User reference.
24. Dùng constructor có thật để gắn owning User; giá trị avatar là storage reference đã validate, không URL arbitrary từ client.
25. Method entity đề xuất cập nhật các field tùy chọn đã validate; không tạo đối tượng Profile thứ hai cho cùng User.
26. Repository giữ profile trong transaction; lỗi persistence sau User mutation phải rollback cả User/Profile.
27. Lỗi xảy ra sau User đã thay đổi trong memory, là đường kiểm chứng atomicity thực sự chứ không chỉ validation trước ghi.
28. Exception thoát transaction rollback toàn bộ; advice map lỗi an toàn, FE giữ form và EMAIL_VERIFIED.
29. Profile hợp lệ ở cùng persistence context; proxy commit còn có thể thất bại và không được trả success sớm.
30. Service tính access sau setup: có thể POLICY chứ không mặc định APP nếu policy vừa được cập nhật.
31. AccessView giải thích chính xác UI kế tiếp và không trả JPA entity trong response.
32. Commit proxy hoàn tất trước serialize; mapping chỉ đưa user fields được phép và access, giữ sid hiện tại.
33. Controller trả 200 sau commit, hoặc 400/409 an toàn để FE giữ form; không raw SQL/constraint diagnostics.
34. Service nhận version người dùng đã đọc và user từ principal, không cho acceptedAt từ FE thay Clock.
35. Lock User để serialize consent trùng và kiểm tài khoản vẫn đủ điều kiện, không vô hiệu hóa đồng thời rồi accept.
36. Current policy lấy releasedAt mới nhất; nếu id thay đổi trả 409 đọc lại, không consent phiên bản cũ.
37. Policy entity chứa nội dung/version/time; không truy cột is_current đã bị loại.
38. Version đổi chặn trước insert, người dùng phải đọc bản mới; không tự sửa consent sang version chưa được đồng ý.
39. Kiểm bản consent cùng version dưới lock để request lặp không tạo thêm ghi vô nghĩa.
40. Có consent thì resolve idempotently; chưa có mới construct và save.
41. Constructor entity gắn đúng User và PolicyVersion cùng timestamp server, không dùng thời điểm client.
42. Consent là ghi owner user; lỗi ghi rollback và không mở quyền APP.
43. Service áp lại gate trạng thái hiện hành; consent không là quyền bỏ qua ban/maintenance hoặc bước đăng ký.
44. Chỉ khi mọi điều kiện đạt mới có APP; các lane hạn chế vẫn được bảo toàn.
45. Transaction kết thúc trước response; không hiển thị app nếu chỉ lưu consent trong bộ nhớ rồi commit thất bại.
46. Controller chuyển snapshot/409 theo contract, FE không tự set accepted bằng button click.

<!-- sequence-steps:authored:end -->


### 10.7 Server — refresh xoay vòng và bảo toàn phiên thiết bị

```mermaid
sequenceDiagram
    autonumber
    participant C as AuthController
    participant S as SessionServiceImpl
    participant H as TokenHasher
    participant R as LoginSessionRepository
    participant U as UserRepository
    participant G as AccessDecisionServiceImpl
    participant E as LoginSession
    participant J as AccessTokenService
    C->>S: refresh(rawRefresh,context)
    S->>H: hash(rawRefresh)
    H-->>S: suppliedHash
    S->>R: lookupOwner(suppliedHash)
    R-->>S: ownerId or missing
    break ownerId missing
    S-->>C: 401, no mutation
    end
    S->>U: findByIdForUpdate(ownerId)
    U-->>S: current user snapshot
    S->>R: findByRefreshTokenForUpdate(suppliedHash)
    R-->>S: managed LoginSession or invalid
    break session invalid or refresh expired
    S-->>C: 401, leave all sessions unchanged
    end
    S->>G: resolve current admission
    G-->>S: AccessView or rejection
    break Admission rejected
    S-->>C: typed rejection without rotate
    end
    S->>H: newOpaqueToken(), hash(newRaw)
    H-->>S: newRaw and newHash
    S->>E: rotateRefresh(newHash,now+1h,now+30d)
    S->>J: issue(userId,currentRole,existingSid,now)
    J-->>S: IssuedToken
    S->>S: commit managed session flush
    S-->>C: committed AuthView
```

[![10.7 Server — refresh xoay vòng và bảo toàn phiên thiết bị](diagrams/refresh-server-sequence.svg)](diagrams/refresh-server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller nhận refresh body theo ADR, không lấy refresh cookie cũ hoặc tin userId/sid do client khai.
2. Raw được băm SHA-256 để so DB; tuyệt đối không ghi raw vào query log hoặc lỗi.
3. Hash là khóa tìm phiên hiện hành, không tự chứng minh phiên còn quyền truy cập.
4. Read projection lấy userId để khóa theo thứ tự User rồi Session; không khóa Session trước rồi chờ User.
5. Token không match hiện hành bị 401; schema hiện không cho quy ra family của token cũ (D04).
6. Token không thuộc hash hiện hành kết thúc request trước khi khóa User, không dùng ownerId rỗng để tiếp tục rotation.
7. User lock chống ban/revokeAll hoặc password reset cạnh tranh trong lúc rotate.
8. Role/status hiện hành được dùng cho access mới, không giữ role cũ từ refresh record client.
9. Service khóa và recheck hash vẫn hiện hành cùng refreshExpiresAt; request rotate thua không được dùng lại raw cũ.
10. Không có/hết hạn/revoked trả 401; các phiên thiết bị khác không bị xóa khi token này không hợp lệ.
11. Request thua rotation hoặc hết hạn không được rotate tiếp và không xóa session thiết bị khác.
12. Refresh kiểm maintenance, account state, onboarding và policy như login; không trở thành đường bypass gate.
13. Lệnh chỉ phát token cho trạng thái được phép; BANNED vẫn lane hạn chế, normal APP cần consent hiện hành.
14. Không quay vòng refresh để vượt maintenance hoặc trạng thái tài khoản; các hash/expiry chưa đổi trên nhánh này.
15. Refresh raw mới khác raw cũ; tối đa một cặp được commit trong transaction thắng.
16. New raw chỉ đi vào response sau commit; hash đi vào entity, không lưu plaintext.
17. Domain operation cập nhật hash và thời hạn trên cùng sid; không tạo session mới hoặc kéo dài các thiết bị khác.
18. JWT mới dùng sid cũ và role DB hiện tại; lỗi ký rollback rotate để client raw cũ chưa bị mất bởi failed transaction.
19. Token được map cùng user/access thành AuthView, không dựa claim cũ làm current state.
20. Dirty checking lưu rotate atomic; response chỉ rời service qua proxy sau commit.
21. Controller trả envelope 200, client thay record atomic; nếu response bị mất sau commit cần recovery đã nêu, không hứa exactly-once.

<!-- sequence-steps:authored:end -->


## 11. Ma trận bao phủ nguồn và kiểm chứng

Mỗi E dưới đây lấy đúng ID/condition/result từ SC; group Cxx liên kết thuật toán, HTTP/write/UI dự kiến. Bảng bao phủ là review tài liệu, không phải test đã chạy. Nhánh có GAP không được đánh PASS nghiệp vụ chỉ vì đã có hàng trong bảng.

### 11.1 Nhóm kết quả thiết kế

| Nhóm | HTTP/result | Dữ liệu và UI cần kiểm | Vị trí thiết kế |
|---|---|---|---|
| C01 | 401 invalid credentials | Không session/link/consent mới, wrong-credentials; DELETED không được phục hồi | §7.1; server-sequence |
| C02 | 401 authenticationMethod=GOOGLE | Không session mới; login error và GoogleButton; password vẫn có sau link thì không chặn password | §6/§7.1 |
| C03 | 403 DEACTIVATED hoặc 401 deleted | Không phiên mới, không tự kích hoạt; link /reactivate chỉ đúng deactivated. Link side effect ở Google riêng phải giữ D01 | §5/§7.2 |
| C04 | 503 maintenance | Non-ADMIN không có phiên; Google link side effect chưa chốt D01. ADMIN đi tiếp gate bình thường | §5/§12 |
| C05 | 200 VERIFY_EMAIL → verify/setup | Không app trước verify/setup, không bỏ bước; GAP-SC-M01-002/GAP-SC-M01-004/GAP-SC-M01-008 áp đoạn chuyển tiếp/mail | §8; continuation sequences |
| C06 | 410 expired/409 replaced → resend → setup | Cooldown >=60s; dùng link mới, old ineffective; boundary đúng 1h chưa chốt | §8; D02/D06 |
| C07 | 409 used | Level không hạ, không tạo session bằng token used; UI used có login | §8 |
| C08 | 400 fields hoặc 409 username → sửa → 200 | Giữ EMAIL_VERIFIED, validation đúng field, atomic completeSetup; không thay đổi bằng bộ dữ liệu sai trước sửa | §8 |
| C09 | 401 khi setup no session | Không nâng level hoặc profile, không dùng userId body để thay principal | §5/§8 |
| C10 | 200 BANNED; logout 200 | Ban giữ nguyên, chỉ current-ban appeal hoặc OK; OK revoke đúng P01, clear history, giữ L01 | §5/§8 |
| C11 | 200/redirect APP | Chỉ ACTIVE/SETUP_COMPLETED + consent; ADMIN vượt maintenance, không vượt state; phát sid độc lập | §5/§7 |
| C12 | SIGNUP_REQUIRED domain outcome | Handoff SC001, chưa tạo account/consent/session chỉ do click Google | §7.2; google sequences |
| C13 | Google link → SETUP/APP | Một link, giữ password, NONE nâng EMAIL_VERIFIED; Notification+Email atomic khi linkedNow; D01 ở tổ hợp chặn | §7.2 |
| C14 | 200 POLICY → accept/logout/deactivate | Không dùng app trước consent; reject không ghi policy mới; từng đường kết thúc đúng E107–109 | §8; continuation sequences |
| C16 | 200 SETUP rồi completeSetup | Tài khoản EMAIL_VERIFIED tiếp tục thiết lập, không bắt buộc có lỗi validation; chỉ APP sau setup/consent đạt | §5/§8 |
| C15 | HANDED_OFF current-ban appeal | Ban/session hạn chế giữ nguyên; TV2 kiểm đối tượng/hạn; không tự lật ban | §8 |

### 11.2 Main và 109 nhánh

| SC step/branch | Điều kiện nguồn | Nhóm | END nguồn | Hậu điều kiện trọng yếu nguồn và quyết định cần lưu |
|---|---|---|---|---|
| M1–M2 | Email/password đúng; ACTIVE/SETUP_COMPLETED, consent hiện hành | C11 | M2 SUCCESS | Phiên P01 mới 1h/30d; L01 giữ nguyên; resolve access trước app |
| E1 | Email hoặc mật khẩu không đúng | C01 | E1.1 REJECTED | Hệ thống từ chối đăng nhập, không tạo phiên mới. |
| E2 | Email thuộc tài khoản chỉ Google | C02 | E2.1 REJECTED | Hệ thống từ chối đăng nhập bằng mật khẩu cho tài khoản Google. |
| E3 | Tài khoản DEACTIVATED | C03 | E3.1 REJECTED | Hệ thống từ chối đăng nhập; không tự kích hoạt lại. |
| E4 | Tài khoản DELETED | C03 | E4.1 REJECTED | Hệ thống từ chối đăng nhập, không phục hồi tài khoản. |
| E5 | Bảo trì bật và không phải ADMIN | C04 | E5.1 REJECTED | Hệ thống từ chối đăng nhập dù thông tin đúng. |
| E6 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh | C05 | E6.6 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E7 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Email hoặc mật khẩu không đúng | C01 | E7.2 REJECTED | Hệ thống từ chối đăng nhập, không tạo phiên mới. |
| E8 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Email thuộc tài khoản chỉ Google | C02 | E8.2 REJECTED | Hệ thống từ chối đăng nhập bằng mật khẩu cho tài khoản Google. |
| E9 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Tài khoản DEACTIVATED | C03 | E9.2 REJECTED | Hệ thống từ chối đăng nhập; không tự kích hoạt lại. |
| E10 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Tài khoản DELETED | C03 | E10.2 REJECTED | Hệ thống từ chối đăng nhập, không phục hồi tài khoản. |
| E11 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Bảo trì bật và không phải ADMIN | C04 | E11.2 REJECTED | Hệ thống từ chối đăng nhập dù thông tin đúng. |
| E12 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Link xác minh quá 1 giờ | C06 | E12.10 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. GAP-SC-M01-004/D02 ở biên expiry; GAP-SC-M01-008/D06 nếu mail thất bại. |
| E13 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Link xác minh bị thay bởi lần gửi mới | C06 | E13.10 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. GAP-SC-M01-004/D02 ở biên expiry; GAP-SC-M01-008/D06 nếu mail thất bại. |
| E14 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Link xác minh đã được dùng trước lần mở này | C07 | E14.4 REJECTED | Hệ thống từ chối dùng lại; giữ mức xác minh hiện có, không hạ về NONE hoặc yêu cầu lại bước đã hoàn tất. |
| E15 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Thiếu username hoặc display_name | C08 | E15.8 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E16 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Username ngoài độ dài hoặc tập ký tự cho phép | C08 | E16.8 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E17 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Username trùng khi bỏ phân biệt hoa/thường, kể cả của DELETED | C03 | E17.8 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E18 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Display_name sau trim rỗng hoặc quá 50 ký tự | C08 | E18.8 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E19 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục bước xác minh; Display_name chứa ký tự không được nhận | C08 | E19.8 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E20 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập | C16 | E20.4 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E21 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Email hoặc mật khẩu không đúng | C01 | E21.2 REJECTED | Hệ thống từ chối đăng nhập, không tạo phiên mới. |
| E22 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Email thuộc tài khoản chỉ Google | C02 | E22.2 REJECTED | Hệ thống từ chối đăng nhập bằng mật khẩu cho tài khoản Google. |
| E23 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Tài khoản DEACTIVATED | C03 | E23.2 REJECTED | Hệ thống từ chối đăng nhập; không tự kích hoạt lại. |
| E24 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Tài khoản DELETED | C03 | E24.2 REJECTED | Hệ thống từ chối đăng nhập, không phục hồi tài khoản. |
| E25 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Bảo trì bật và không phải ADMIN | C04 | E25.2 REJECTED | Hệ thống từ chối đăng nhập dù thông tin đúng. |
| E26 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Thiếu username hoặc display_name | C08 | E26.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E27 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Username ngoài độ dài hoặc tập ký tự cho phép | C08 | E27.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E28 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Username trùng khi bỏ phân biệt hoa/thường, kể cả của DELETED | C03 | E28.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E29 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Display_name sau trim rỗng hoặc quá 50 ký tự | C08 | E29.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E30 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Display_name chứa ký tự không được nhận | C08 | E30.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E31 | Phương thức/ngữ cảnh thay thế: Đăng nhập email để tiếp tục thiết lập; Yêu cầu không có phiên đăng nhập | C09 | E31.4 REJECTED | Hệ thống từ chối thiết lập; không nâng mức xác minh. |
| E32 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa còn hạn khiếu nại | C10 | E32.4 CANCELLED | Hệ thống kết thúc phiên truy cập và phiên làm mới P01; giữ các phiên thiết bị khác; xóa toàn bộ lịch sử tìm kiếm trên trình duyệt P01. |
| E33 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa còn hạn khiếu nại; Email hoặc mật khẩu không đúng | C01 | E33.2 REJECTED | Hệ thống từ chối đăng nhập, không tạo phiên mới. |
| E34 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa còn hạn khiếu nại; Email thuộc tài khoản chỉ Google | C02 | E34.2 REJECTED | Hệ thống từ chối đăng nhập bằng mật khẩu cho tài khoản Google. |
| E35 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa còn hạn khiếu nại; Tài khoản DEACTIVATED | C03 | E35.2 REJECTED | Hệ thống từ chối đăng nhập; không tự kích hoạt lại. |
| E36 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa còn hạn khiếu nại; Tài khoản DELETED | C03 | E36.2 REJECTED | Hệ thống từ chối đăng nhập, không phục hồi tài khoản. |
| E37 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa còn hạn khiếu nại; Bảo trì bật và không phải ADMIN | C04 | E37.2 REJECTED | Hệ thống từ chối đăng nhập dù thông tin đúng. |
| E38 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa đã hết hạn khiếu nại | C10 | E38.4 CANCELLED | Hệ thống kết thúc phiên truy cập và phiên làm mới P01; giữ các phiên thiết bị khác; xóa toàn bộ lịch sử tìm kiếm trên trình duyệt P01. |
| E39 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa đã hết hạn khiếu nại; Email hoặc mật khẩu không đúng | C01 | E39.2 REJECTED | Hệ thống từ chối đăng nhập, không tạo phiên mới. |
| E40 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa đã hết hạn khiếu nại; Email thuộc tài khoản chỉ Google | C02 | E40.2 REJECTED | Hệ thống từ chối đăng nhập bằng mật khẩu cho tài khoản Google. |
| E41 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa đã hết hạn khiếu nại; Tài khoản DEACTIVATED | C03 | E41.2 REJECTED | Hệ thống từ chối đăng nhập; không tự kích hoạt lại. |
| E42 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa đã hết hạn khiếu nại; Tài khoản DELETED | C03 | E42.2 REJECTED | Hệ thống từ chối đăng nhập, không phục hồi tài khoản. |
| E43 | Phương thức/ngữ cảnh thay thế: Đăng nhập email tài khoản bị khóa đã hết hạn khiếu nại; Bảo trì bật và không phải ADMIN | C04 | E43.2 REJECTED | Hệ thống từ chối đăng nhập dù thông tin đúng. |
| E44 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập email khi hệ thống bảo trì | C11 | E44.2 SUCCESS | Hệ thống xác thực, nhận diện đúng vai trò ADMIN, áp dụng cổng trạng thái/mức xác minh và cấp phiên cho thiết bị; cho thao tác trong quyền ADMIN. |
| E45 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập email khi hệ thống bảo trì; Email hoặc mật khẩu không đúng | C01 | E45.2 REJECTED | Hệ thống từ chối đăng nhập, không tạo phiên mới. |
| E46 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập email khi hệ thống bảo trì; Email thuộc tài khoản chỉ Google | C02 | E46.2 REJECTED | Hệ thống từ chối đăng nhập bằng mật khẩu cho tài khoản Google. |
| E47 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập email khi hệ thống bảo trì; Tài khoản DEACTIVATED | C03 | E47.2 REJECTED | Hệ thống từ chối đăng nhập; không tự kích hoạt lại. |
| E48 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập email khi hệ thống bảo trì; Tài khoản DELETED | C03 | E48.2 REJECTED | Hệ thống từ chối đăng nhập, không phục hồi tài khoản. |
| E49 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập email khi hệ thống bảo trì; Bảo trì bật và không phải ADMIN | C04 | E49.2 REJECTED | Hệ thống từ chối đăng nhập dù thông tin đúng. |
| E50 | Phương thức/ngữ cảnh thay thế: Đăng nhập tài khoản bị khóa và mở đường khiếu nại | C15 | E50.4 HANDED_OFF | Hệ thống mở ngữ cảnh gửi khiếu nại của M09 cho chính lệnh ban đó; giữ nguyên trạng thái BANNED và quyền hạn chế. |
| E51 | Phương thức/ngữ cảnh thay thế: Đăng nhập tài khoản bị khóa và mở đường khiếu nại; Chủ tài khoản chọn OK để thoát thay vì Khiếu nại | C10 | E51.4 CANCELLED | Hệ thống kết thúc phiên P01, giữ nguyên phiên thiết bị khác và xóa lịch sử tìm kiếm trên trình duyệt P01. |
| E52 | Phương thức/ngữ cảnh thay thế: Đăng nhập tài khoản Google đã hoàn tất thiết lập | C11 | E52.4 SUCCESS | Hệ thống áp dụng cổng trạng thái/mức xác minh, cấp phiên mới cho P01 và cho vào ứng dụng theo quyền; phiên L01 giữ riêng. |
| E53 | Phương thức/ngữ cảnh thay thế: Đăng nhập tài khoản Google đã hoàn tất thiết lập; Cổng nhận tài khoản DEACTIVATED | C03 | E53.4 REJECTED | Hệ thống từ chối đăng nhập, giữ DEACTIVATED; không tự kích hoạt lại và không cấp phiên truy cập. Liên kết nếu đã được xử lý trước cổng không được hiểu là mở khóa tài khoản. |
| E54 | Phương thức/ngữ cảnh thay thế: Đăng nhập tài khoản Google đã hoàn tất thiết lập; Cổng nhận snapshot DELETED | C03 | E54.4 REJECTED | Hệ thống từ chối truy cập DELETED; không phục hồi danh tính/phiên đã xóa. Không khớp Google vào tài khoản DELETED bằng email đã bị xóa. |
| E55 | Phương thức/ngữ cảnh thay thế: Đăng nhập tài khoản Google đã hoàn tất thiết lập; Bảo trì bật và người đăng nhập không phải ADMIN | C04 | E55.4 REJECTED | Hệ thống từ chối đăng nhập, không cấp phiên. Không khẳng định thứ tự thay đổi liên kết trước/sau kiểm bảo trì khi FR/US chưa thống nhất; phần này bị đánh dấu GAP-SC-M01-001. **GAP-SC-M01-003/D01: side effect link chưa chốt; nguồn nhầm GAP001.** |
| E56 | Phương thức/ngữ cảnh thay thế: Đăng nhập tài khoản Google đã hoàn tất thiết lập; Email Google chưa thuộc tài khoản nào | C12 | E56.4 HANDED_OFF | Hệ thống không đăng nhập vào một tài khoản giả định đã có; chuyển danh tính sang hành trình tạo mới có kiểm đồng ý, tạm dừng đăng ký và bảo trì. |
| E57 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo | C16 | E57.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E58 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Cổng nhận tài khoản DEACTIVATED | C03 | E58.4 REJECTED | Hệ thống từ chối đăng nhập, giữ DEACTIVATED; không tự kích hoạt lại và không cấp phiên truy cập. Liên kết nếu đã được xử lý trước cổng không được hiểu là mở khóa tài khoản. |
| E59 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Cổng nhận snapshot DELETED | C03 | E59.4 REJECTED | Hệ thống từ chối truy cập DELETED; không phục hồi danh tính/phiên đã xóa. Không khớp Google vào tài khoản DELETED bằng email đã bị xóa. |
| E60 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Bảo trì bật và người đăng nhập không phải ADMIN | C04 | E60.4 REJECTED | Hệ thống từ chối đăng nhập, không cấp phiên. Không khẳng định thứ tự thay đổi liên kết trước/sau kiểm bảo trì khi FR/US chưa thống nhất; phần này bị đánh dấu GAP-SC-M01-001. **GAP-SC-M01-003/D01: side effect link chưa chốt; nguồn nhầm GAP001.** |
| E61 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Email Google chưa thuộc tài khoản nào | C12 | E61.4 HANDED_OFF | Hệ thống không đăng nhập vào một tài khoản giả định đã có; chuyển danh tính sang hành trình tạo mới có kiểm đồng ý, tạm dừng đăng ký và bảo trì. |
| E62 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Thiếu username hoặc display_name | C08 | E62.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E63 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Username ngoài độ dài hoặc tập ký tự cho phép | C08 | E63.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E64 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Username trùng khi bỏ phân biệt hoa/thường, kể cả của DELETED | C03 | E64.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E65 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Display_name sau trim rỗng hoặc quá 50 ký tự | C08 | E65.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E66 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Display_name chứa ký tự không được nhận | C08 | E66.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E67 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google để tiếp tục thiết lập tài khoản đã tạo; Yêu cầu không có phiên đăng nhập | C09 | E67.6 REJECTED | Hệ thống từ chối thiết lập; không nâng mức xác minh. |
| E68 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh | C13 | E68.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E69 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Cổng nhận tài khoản DEACTIVATED | C03 | E69.4 REJECTED | Hệ thống từ chối đăng nhập, giữ DEACTIVATED; không tự kích hoạt lại và không cấp phiên truy cập. Liên kết nếu đã được xử lý trước cổng không được hiểu là mở khóa tài khoản. |
| E70 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Cổng nhận snapshot DELETED | C03 | E70.4 REJECTED | Hệ thống từ chối truy cập DELETED; không phục hồi danh tính/phiên đã xóa. Không khớp Google vào tài khoản DELETED bằng email đã bị xóa. |
| E71 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Bảo trì bật và người đăng nhập không phải ADMIN | C04 | E71.4 REJECTED | Hệ thống từ chối đăng nhập, không cấp phiên. Không khẳng định thứ tự thay đổi liên kết trước/sau kiểm bảo trì khi FR/US chưa thống nhất; phần này bị đánh dấu GAP-SC-M01-001. **GAP-SC-M01-003/D01: side effect link chưa chốt; nguồn nhầm GAP001.** |
| E72 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Email Google chưa thuộc tài khoản nào | C12 | E72.4 HANDED_OFF | Hệ thống không đăng nhập vào một tài khoản giả định đã có; chuyển danh tính sang hành trình tạo mới có kiểm đồng ý, tạm dừng đăng ký và bảo trì. |
| E73 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Thiếu username hoặc display_name | C08 | E73.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E74 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Username ngoài độ dài hoặc tập ký tự cho phép | C08 | E74.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E75 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Username trùng khi bỏ phân biệt hoa/thường, kể cả của DELETED | C03 | E75.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E76 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Display_name sau trim rỗng hoặc quá 50 ký tự | C08 | E76.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E77 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Display_name chứa ký tự không được nhận | C08 | E77.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E78 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email chưa xác minh; Yêu cầu không có phiên đăng nhập | C09 | E78.6 REJECTED | Hệ thống từ chối thiết lập; không nâng mức xác minh. |
| E79 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập | C13 | E79.6 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E80 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Cổng nhận tài khoản DEACTIVATED | C03 | E80.4 REJECTED | Hệ thống từ chối đăng nhập, giữ DEACTIVATED; không tự kích hoạt lại và không cấp phiên truy cập. Liên kết nếu đã được xử lý trước cổng không được hiểu là mở khóa tài khoản. |
| E81 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Cổng nhận snapshot DELETED | C03 | E81.4 REJECTED | Hệ thống từ chối truy cập DELETED; không phục hồi danh tính/phiên đã xóa. Không khớp Google vào tài khoản DELETED bằng email đã bị xóa. |
| E82 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Bảo trì bật và người đăng nhập không phải ADMIN | C04 | E82.4 REJECTED | Hệ thống từ chối đăng nhập, không cấp phiên. Không khẳng định thứ tự thay đổi liên kết trước/sau kiểm bảo trì khi FR/US chưa thống nhất; phần này bị đánh dấu GAP-SC-M01-001. **GAP-SC-M01-003/D01: side effect link chưa chốt; nguồn nhầm GAP001.** |
| E83 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Email Google chưa thuộc tài khoản nào | C12 | E83.4 HANDED_OFF | Hệ thống không đăng nhập vào một tài khoản giả định đã có; chuyển danh tính sang hành trình tạo mới có kiểm đồng ý, tạm dừng đăng ký và bảo trì. |
| E84 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Thiếu username hoặc display_name | C08 | E84.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E85 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Username ngoài độ dài hoặc tập ký tự cho phép | C08 | E85.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E86 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Username trùng khi bỏ phân biệt hoa/thường, kể cả của DELETED | C03 | E86.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E87 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Display_name sau trim rỗng hoặc quá 50 ký tự | C08 | E87.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E88 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Display_name chứa ký tự không được nhận | C08 | E88.8 SUCCESS | Hệ thống kiểm quyền/mức xác minh và các giá trị; trim display_name; lưu username giữ hoa/thường, dùng display_name làm tên chính; chuyển sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E89 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã xác minh, chưa thiết lập; Yêu cầu không có phiên đăng nhập | C09 | E89.6 REJECTED | Hệ thống từ chối thiết lập; không nâng mức xác minh. |
| E90 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã thiết lập | C13 | E90.4 SUCCESS | Hệ thống nhận diện email trùng tài khoản email, tự liên kết Google không hỏi xác nhận; giữ mức xác minh đã có; ghi thông báo trong ứng dụng và email sự kiện liên kết qua M07. Hệ thống áp dụng cổng trạng thái/mức xác minh, cấp phiên mới cho P01 và cho vào ứng dụng theo quyền; phiên L01 giữ riêng. |
| E91 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã thiết lập; Cổng nhận tài khoản DEACTIVATED | C03 | E91.4 REJECTED | Hệ thống từ chối đăng nhập, giữ DEACTIVATED; không tự kích hoạt lại và không cấp phiên truy cập. Liên kết nếu đã được xử lý trước cổng không được hiểu là mở khóa tài khoản. |
| E92 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã thiết lập; Cổng nhận snapshot DELETED | C03 | E92.4 REJECTED | Hệ thống từ chối truy cập DELETED; không phục hồi danh tính/phiên đã xóa. Không khớp Google vào tài khoản DELETED bằng email đã bị xóa. |
| E93 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã thiết lập; Bảo trì bật và người đăng nhập không phải ADMIN | C04 | E93.4 REJECTED | Hệ thống từ chối đăng nhập, không cấp phiên. Không khẳng định thứ tự thay đổi liên kết trước/sau kiểm bảo trì khi FR/US chưa thống nhất; phần này bị đánh dấu GAP-SC-M01-001. **GAP-SC-M01-003/D01: side effect link chưa chốt; nguồn nhầm GAP001.** |
| E94 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google và liên kết tài khoản email đã thiết lập; Email Google chưa thuộc tài khoản nào | C12 | E94.4 HANDED_OFF | Hệ thống không đăng nhập vào một tài khoản giả định đã có; chuyển danh tính sang hành trình tạo mới có kiểm đồng ý, tạm dừng đăng ký và bảo trì. |
| E95 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google tài khoản bị khóa còn hạn khiếu nại | C10 | E95.6 CANCELLED | Hệ thống kết thúc phiên truy cập và phiên làm mới P01; giữ các phiên thiết bị khác; xóa toàn bộ lịch sử tìm kiếm trên trình duyệt P01. |
| E96 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google tài khoản bị khóa còn hạn khiếu nại; Cổng nhận tài khoản DEACTIVATED | C03 | E96.4 REJECTED | Hệ thống từ chối đăng nhập, giữ DEACTIVATED; không tự kích hoạt lại và không cấp phiên truy cập. Liên kết nếu đã được xử lý trước cổng không được hiểu là mở khóa tài khoản. |
| E97 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google tài khoản bị khóa còn hạn khiếu nại; Cổng nhận snapshot DELETED | C03 | E97.4 REJECTED | Hệ thống từ chối truy cập DELETED; không phục hồi danh tính/phiên đã xóa. Không khớp Google vào tài khoản DELETED bằng email đã bị xóa. |
| E98 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google tài khoản bị khóa còn hạn khiếu nại; Bảo trì bật và người đăng nhập không phải ADMIN | C04 | E98.4 REJECTED | Hệ thống từ chối đăng nhập, không cấp phiên. Không khẳng định thứ tự thay đổi liên kết trước/sau kiểm bảo trì khi FR/US chưa thống nhất; phần này bị đánh dấu GAP-SC-M01-001. **GAP-SC-M01-003/D01: side effect link chưa chốt; nguồn nhầm GAP001.** |
| E99 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google tài khoản bị khóa còn hạn khiếu nại; Email Google chưa thuộc tài khoản nào | C12 | E99.4 HANDED_OFF | Hệ thống không đăng nhập vào một tài khoản giả định đã có; chuyển danh tính sang hành trình tạo mới có kiểm đồng ý, tạm dừng đăng ký và bảo trì. |
| E100 | Phương thức/ngữ cảnh thay thế: Đăng nhập Google tài khoản bị khóa còn hạn khiếu nại; Tài khoản vẫn BANNED nhưng thời hạn khiếu nại đã hết | C10 | E100.4 SUCCESS | Hệ thống cấp phiên hạn chế và chỉ hiển thị lý do ban cùng OK; ẩn nút/thời gian Khiếu nại. |
| E101 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập Google trong bảo trì | C11 | E101.4 SUCCESS | Hệ thống áp dụng cổng trạng thái/mức xác minh, cấp phiên mới cho P01 và cho vào ứng dụng theo quyền; phiên L01 giữ riêng. |
| E102 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập Google trong bảo trì; Cổng nhận tài khoản DEACTIVATED | C03 | E102.4 REJECTED | Hệ thống từ chối đăng nhập, giữ DEACTIVATED; không tự kích hoạt lại và không cấp phiên truy cập. Liên kết nếu đã được xử lý trước cổng không được hiểu là mở khóa tài khoản. |
| E103 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập Google trong bảo trì; Cổng nhận snapshot DELETED | C03 | E103.4 REJECTED | Hệ thống từ chối truy cập DELETED; không phục hồi danh tính/phiên đã xóa. Không khớp Google vào tài khoản DELETED bằng email đã bị xóa. |
| E104 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập Google trong bảo trì; Bảo trì bật và người đăng nhập không phải ADMIN | C04 | E104.4 REJECTED | Hệ thống từ chối đăng nhập, không cấp phiên. Không khẳng định thứ tự thay đổi liên kết trước/sau kiểm bảo trì khi FR/US chưa thống nhất; phần này bị đánh dấu GAP-SC-M01-001. **GAP-SC-M01-003/D01: side effect link chưa chốt; nguồn nhầm GAP001.** |
| E105 | Phương thức/ngữ cảnh thay thế: ADMIN đăng nhập Google trong bảo trì; Email Google chưa thuộc tài khoản nào | C12 | E105.4 HANDED_OFF | Hệ thống không đăng nhập vào một tài khoản giả định đã có; chuyển danh tính sang hành trình tạo mới có kiểm đồng ý, tạm dừng đăng ký và bảo trì. |
| E106 | Tại cổng đăng nhập, tài khoản ACTIVE/NONE yêu cầu bước thiết lập trước xác minh | C05 | E106.5 SUCCESS | Hệ thống kiểm tên, trim display_name, lưu định danh đúng quy tắc và chuyển mức xác minh sang SETUP_COMPLETED. GAP-SC-M01-002/D08 cho phiên chuyển tiếp; validation/route đã rõ. |
| E107 | Đăng nhập ACTIVE/SETUP_COMPLETED; phiên bản chính sách mới hơn bản đã đồng ý; Đồng ý phiên bản chính sách mới | C14 | E107.4 SUCCESS | Hệ thống lưu thời điểm và phiên bản P2.0 đã đồng ý; cho tiếp tục trong quyền hiện có. |
| E108 | Đăng nhập ACTIVE/SETUP_COMPLETED; phiên bản chính sách mới hơn bản đã đồng ý; Từ chối chính sách mới rồi đăng xuất | C14 | E108.6 CANCELLED | Hệ thống triển khai UC-M01-006: kết thúc phiên P01, giữ các phiên khác, xóa lịch sử tìm kiếm trình duyệt P01; không ghi đồng ý P2.0. |
| E109 | Đăng nhập ACTIVE/SETUP_COMPLETED; phiên bản chính sách mới hơn bản đã đồng ý; Từ chối chính sách mới rồi vô hiệu hóa | C14 | E109.6 SUCCESS | Hệ thống triển khai UC-M01-009: kiểm ACTIVE/quyền chủ tài khoản, chuyển DEACTIVATED, kết thúc mọi phiên và áp cách hiển thị nội dung; tính cửa sổ 14×24 giờ. Không ghi đồng ý P2.0. |


### 11.3 Kiểm tra triển khai bổ sung (IMP, không phải requirement mới)

| ID | Tình huống | Mong đợi và nguồn thiết kế |
|---|---|---|
| IMP01 | Reset password/ban/role đổi giữa matches và issue | Recheck dưới User lock; không cấp dựa credential snapshot cũ (§7.1) |
| IMP02 | Hai request refresh cùng raw token | Một rotate thắng; cũ bị từ chối; client re-read record sau Web Lock, không xóa phiên thắng (§7.3) |
| IMP03 | JWT signer/commit lỗi sau save session | Row rollback, no tokens/UI success, thiết bị khác nguyên (§8.1) |
| IMP04 | Setup username cùng lúc khác case | DB unique lower index hoặc constraint tương đương; loser 409 rollback, không 500 raw SQL (§4.1) |
| IMP05 | Hai OAuth callback/link concurrent | State one-time + lock+unique; một linking event, không chuyển subject/account ngầm (§7.2) |
| IMP06 | OAuth message fake origin/source/requestId | Bỏ qua, không persist token, không navigate (§7.2) |
| IMP07 | NotificationEmail save lỗi sau link | Atomic rollback link/session/notification; không SSE (§8.1) |
| IMP08 | SSE thất bại sau commit | Không rollback/500 login; record bền vẫn có (§8.1) |
| IMP09 | next=https://evil, //evil, backslash/encoded separators | Chỉ local allowlisted route, fallback /; BANNED không đi next app (§3/§5) |
| IMP10 | Copy stale JWT role ADMIN hoặc sid của user khác | Gate kiểm DB và sid/sub, không tin localStorage/JWT role đơn độc (§7.4) |
| IMP11 | Policy đổi giữa GET và accept | 409 current policy, không consent version stale (§8) |
| IMP12 | Network lỗi lúc bootstrap và sau commit | Không coi là invalid session/rollback; không tự retry mutation (§7.3/§8.1) |
| IMP13 | LAZY helper User có hàng nghìn session/consent | Rà SQL/collection init; không trả graph hoặc N+1, nghiệm thu PostgreSQL khi được phép (§4.1) |
| IMP14 | localStorage/storage event/tab logout race | generation guard bỏ result cũ; atomic single key; cleanup không nhầm logout mọi thiết bị (§3/§7.3) |
| IMP15 | Exact expiry 1h/30d và ban endsAt | Clock controlled; token expiry >= hết hạn là kỹ thuật đề xuất; magic link biên giữ GAP004, ban cần D03 |

## 12. Quyết định và phụ thuộc cần review

Không dừng việc hoàn thiện tài liệu vì GAP, nhưng không giấu những đường chưa có hợp đồng. Có thể gen code phần đã chốt cùng contract được người dùng chấp thuận; các nhánh dưới đây cần quyết định trước nghiệm thu. Không đóng GAP nguồn trong lượt này.

| ID | Nguồn | Còn mở và đề xuất cụ thể | Ảnh hưởng |
|---|---|---|---|
| D01 | GAP-SC-M01-003; E55/60/71/82/93/98/104 | Đề xuất check maintenance/status trước ghi Google link, trả reject không side effect; nguồn US còn link trước gate. Ngoài maintenance, side effect linking khi DEACTIVATED/DELETED cũng không suy thành policy đã chốt | Chặn chốt hậu điều kiện link của tổ hợp này; normal Google/ADMIN vẫn mô tả đủ |
| D02 | GAP-SC-M01-004 | Đề xuất magic link hợp lệ khi now < sentAt+1h (exact boundary hết hạn); chưa phê duyệt | Biên đúng 1h; 59m/61m đã rõ |
| D03 | ARCH §5.8; UserWarningStatus source | Cần bổ sung banEndsAt theo owner user và đồng bộ CD/DB/source hoặc quyết định kiến trúc khác. Không có cột hiện tại; không dùng đọc ngược administration repository | Hết ban đúng mốc tại gate/login; normal ACTIVE có thể làm trước |
| D04 | ADR Q14 và retention; LoginSession schema | Có một current hash nên reject reuse được nhưng không lưu hash cũ/attribution. Chốt schema/history/retention nếu cần phát hiện reuse thuộc sid; không tự thêm bảng hoặc revoke-all | Bootstrap/rotate cơ bản đủ mô tả; full retention/reuse attribution chưa code-ready |
| D05 | GAP-SC-M01-007 | Đề xuất hủy/đóng popup quay về login không đổi account, safe retry; provider error generic. TTL 5m/popup timeout 120s là cấu hình đề xuất, không rule FR | Exception provider không được tuyên bố covered nguồn đầy đủ |
| D06 | GAP-SC-M01-008 | Email auth resend/verify không nằm danh sách email sự kiện M07; đề xuất adapter trực tiếp sau commit, trả delivery result và giữ link state rõ; queue/retry/failure policy cần chốt | E12/13 có mail thành công đủ; failure auth mail chưa nghiệm thu |
| D07 | API chi tiết còn mở ADR003 §5 | Chốt AccessView, LoginFailureData, BanAccessQueryService, endpoint callback và email normalization/enum wire. Không thêm businessCode để né thiết kế | Hai phía phải dùng cùng typed contract, không copy auth.ts cũ |
| D08 | GAP-SC-M01-002; FR05.10/11, FR03.09 | Đề xuất dùng LoginSession chuẩn cho NONE/EMAIL_VERIFIED, gate chỉ mở resume endpoints; verify cấp/đổi session như §8, không sessionkind DB mới. Ngoại lệ cleanup logout trong maintenance cần đối chiếu literal FR05.20 | E6/E20/E57/E68/E79/E106 và verify/setup resume; không tự coi source đã cho quyền |

Các dependency TV2: current ban/appeal status/deadline và quyền appeal đúng ban; notification email/ref hợp đồng nếu thay đổi; không user repository join Ban/Appeal. Deactivate/logout/registration mới là handoff source đầy đủ, cần nối service thật khi thực thi; không đánh response success giả nếu chưa có downstream bắt buộc.

## 13. Review và bằng chứng

Đồng bộ lượt review cả module: endpoint consent canonical là `POST /api/v1/me/policy-consent` theo ARCH và thiết kế accept-policy-update. TokenPair mới dùng AuthStore.applyNewAuthIfGeneration (hoặc wrapper apply tương đương có cùng generation guard); mergeIfEpoch chỉ merge snapshot/profile/access của phiên đang có. Các GAP D01–D08 giữ trạng thái nguồn, không tự coi việc đồng bộ API là quyết định nghiệp vụ.


Tài liệu được hoàn thiện để người dùng review một lượt; tự review kỹ thuật và artifact review khác phê duyệt nghiệp vụ/code/runtime. Checklist chỉ được đánh hoàn tất khi xử lý đủ điều kiện của dự án; nếu D01–D08 còn mở thì ghi “đã soạn và review kỹ thuật, chờ quyết định”, không gọi toàn hành trình verified/code-ready.

| Hạng mục | Kết quả tự review ngày 06/12/2026 |
|---|---|
| Nguồn | 33 tham chiếu trực tiếp; FR/US/SC, ADR/ARCH, UI và code đã đối chiếu; giữ nguyên trạng thái duyệt của nguồn |
| Coverage | SC-M01-007 M1–M2, E1–E109; ma trận đủ 109 nhánh, đối chiếu 110 hậu điều kiện cuối nguồn (gồm main) |
| Sơ đồ | 2 class diagram + 7 sequence; render mới bằng Mermaid CLI 12.2.0 sau thay đổi cuối về guard, rollback, Google re-resolve và Profile constructor/update |
| Render/check | `Verified 9 Mermaid sources and 9 referenced SVGs.`; `--check` đạt sau render |
| Authored walkthrough | `Checked 7 sequences. Updated 0 Markdown files.` với `--check --require-authored`; đã đọc lại thứ tự lời gọi/nhánh, không chỉ đếm bước |
| Link | 58 tham chiếu local được kiểm tra tồn tại (tính cả ảnh/link mở SVG); không có link file thiếu |
| Trực quan | Đã xem contact sheet 9 hình nền tối và ảnh lớn các class/sequence trọng yếu; SVG nền trắng, không mất phần đầu/cuối. Server class rộng, cần mở SVG gốc và zoom để đọc chữ ký; đây là sơ đồ detail |
| Technical review | Đã sửa service cycle Policy/AccessDecision, nhánh dừng trước mutation, gate trước controller, rollback User+Profile, tái tính access sau Google link và typed SessionSnapshot/OAuthOutcome |
| Quyết định nguồn | D01–D08 tại §12 còn mở; tự review kỹ thuật đạt với các giới hạn đã ghi, chưa phê duyệt nghiệp vụ hoặc khẳng định toàn hành trình code-ready |
| Runtime | Công việc tạo tài liệu và kiểm tra artifact; chưa gen code ứng dụng, chưa chạy backend/DB hay thực thi các ca IMP01–IMP15 |

Lệnh kiểm chứng (chạy tại repository root; `<flow>` = `.agents/.gpt/system_analysis/output/class-design/user/login-and-access`):

```text
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow> --mmdc <Mermaid CLI 12.2.0>
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow> --check
python -B -X utf8 .agent-instructions/skills/designing-class-diagrams/tools/sync_sequence_steps.py <flow> --check --require-authored
```

Trạng thái bàn giao: `reviewed_with_open_decisions`; review của người dùng: `completed` — người dùng xác nhận “đã review” ngày 06/12/2026. Xác nhận này không cung cấp câu trả lời riêng cho D01–D08, nên giữ các quyết định nguồn còn mở. Các ca kiểm thử §11 là tiêu chí nghiệm thu cho lần code sau, không phải kết quả test đã chạy.

### Snapshot nguồn trọng yếu

| Source | SHA-256 tại thời điểm viết |
|---|---|
| [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | `fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa` |
| [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts) | `f1aa15181e0c0453e4f0418a81b02f7dae12dd022bbd2ad884733a19a4695161` |
| [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |

