# Đăng ký và hoàn tất tài khoản

[Phân tích](analysis-design.md) · [Chi tiết](detail.md).

## 5.1.1 Kết quả
Guest đăng ký với email hoặc Google, xác minh danh tính rồi tạo username và hồ sơ. Email có link một lần và gửi lại. Google có consent trước khi ghi tài khoản mới. Cả hai đến SETUP_COMPLETED qua cùng một bước thiết lập.

## 5.1.2 Biểu đồ lớp thiết kế

### Phía client
[![Các trang và lớp gọi API đăng ký](diagrams/m01-client-classes.svg)](diagrams/m01-client-classes.svg)

### Phía server
[![Các lớp đăng ký, xác minh, phiên và hồ sơ](diagrams/m01-server-classes.svg)](diagrams/m01-server-classes.svg)

## 5.1.3 Biểu đồ tuần tự

### Phía client
[![Đăng ký, xác minh và thiết lập phía client](diagrams/m01-client-sequence.svg)](diagrams/m01-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Guest / User` → `RegisterPage` — `open()`
2. `RegisterPage` → `UserFeatureApi` — `currentPolicy()`
3. `UserFeatureApi` → `SharedApi` — `apiFetch(policies/current, GET)`
4. `SharedApi` → `Server` — `GET /api/v1/policies/current`
5. `Server` → `SharedApi` — `HTTP 200 PolicyView`
6. `SharedApi` → `UserFeatureApi` — `response`
7. `UserFeatureApi` → `RegisterPage` — `PolicyView`
8. `Guest / User` → `RegisterPage` — `onRegister(form)` · Nhánh `Tạo qua email`
9. `RegisterPage` → `UserFeatureApi` — `register({email,password,policyVersionId})`
10. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/register, POST input)`
11. `SharedApi` → `Server` — `POST /api/v1/auth/register`
12. `Server` → `SharedApi` — `HTTP 2xx EMAIL_PENDING hoặc 400/409/503`
13. `SharedApi` → `UserFeatureApi` — `response`
14. `UserFeatureApi` → `RegisterPage` — `RegisterResult hoặc ApiError`
15. `Guest / User` → `RegisterPage` — `onResend()` · Nhánh `Tạo qua email` → `Đã tạo và cần gửi lại`
16. `RegisterPage` → `UserFeatureApi` — `resend(email)`
17. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/register/resend, POST email)`
18. `SharedApi` → `Server` — `POST /api/v1/auth/register/resend`
19. `Server` → `SharedApi` — `HTTP 2xx ResendResult hoặc 429 TOO_MANY_REQUESTS`
20. `SharedApi` → `UserFeatureApi` — `response`
21. `UserFeatureApi` → `RegisterPage` — `resendAvailableAt hoặc lỗi`
22. `Guest / User` → `VerifyEmailPage` — `onOpen(rawToken)` · Nhánh `Tạo qua email` → `Người dùng mở đường dẫn xác minh`
23. `VerifyEmailPage` → `UserFeatureApi` — `verifyEmail(rawToken)`
24. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/verify-email, POST token)`
25. `SharedApi` → `Server` — `POST /api/v1/auth/verify-email`
26. `Server` → `SharedApi` — `HTTP 200 SessionView hoặc 400 theo code`
27. `SharedApi` → `UserFeatureApi` — `response`
28. `UserFeatureApi` → `VerifyEmailPage` — `SessionView hoặc ApiError`
29. `Guest / User` → `RegisterPage` — `onGoogleCredential(credential)` · Nhánh `Google`
30. `RegisterPage` → `UserFeatureApi` — `google({credential})`
31. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/google, POST request)`
32. `SharedApi` → `Server` — `POST /api/v1/auth/google`
33. `Server` → `SharedApi` — `CONSENT_REQUIRED, handoff hoặc HTTP 401`
34. `SharedApi` → `UserFeatureApi` — `response`
35. `UserFeatureApi` → `RegisterPage` — `GoogleResult hoặc ApiError`
36. `Guest / User` → `RegisterPage` — `onGoogleConsent()` · Nhánh `Google` → `CONSENT_REQUIRED và người dùng đồng ý`
37. `RegisterPage` → `UserFeatureApi` — `google({registrationContext,policyVersionId})`
38. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/google, POST request)`
39. `SharedApi` → `Server` — `POST /api/v1/auth/google`
40. `Server` → `SharedApi` — `HTTP 2xx SessionView hoặc 400/409/503`
41. `SharedApi` → `UserFeatureApi` — `response`
42. `UserFeatureApi` → `RegisterPage` — `SessionView hoặc ApiError`
43. `Guest / User` → `AccountSetupPage` — `onSubmit(setupForm)` · Nhánh `Nhận phiên EMAIL_VERIFIED`
44. `AccountSetupPage` → `UserFeatureApi` — `completeSetup(setupInput)`
45. `UserFeatureApi` → `SharedApi` — `apiFetch(me/setup, POST input)`
46. `SharedApi` → `Server` — `POST /api/v1/me/setup`
47. `Server` → `SharedApi` — `HTTP 200 SessionUserView hoặc 400/401/403/409`
48. `SharedApi` → `UserFeatureApi` — `response`
49. `UserFeatureApi` → `AccountSetupPage` — `kết quả có verificationLevel hoặc ApiError`
50. `AccountSetupPage` → `AppGate` — `routeFrom(user)` · Nhánh `Nhận phiên EMAIL_VERIFIED` → `200 SETUP_COMPLETED`
51. `AccountSetupPage` → `Guest / User` — `giữ form và hiển thị lỗi tương ứng` · Nhánh `Nhận phiên EMAIL_VERIFIED` → `lỗi`

<!-- sequence-steps:end -->

### Phía server
[![Tạo tài khoản email](diagrams/m01-email-register.svg)](diagrams/m01-email-register.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AuthController` → `AuthService` — `register(request.email,request.password,request.policyVersionId)`
2. `AuthService` → `PolicyService` — `current()`
3. `PolicyService` → `AuthService` — `activeVersion`
4. `AuthService` → `UserRepository` — `findByEmailKey(emailKey)`
5. `UserRepository` → `AuthService` — `found hoặc empty`
6. `AuthService` → `AuthController` — `DomainError với 400/409/503` · Nhánh `Không đồng ý, email đã dùng, dữ liệu sai hoặc tạo mới tạm dừng`
7. `AuthService` → `PasswordEncoder` — `encode(password)` · Nhánh `Đủ điều kiện`
   - Ngữ cảnh: `T1 lưu User, PolicyConsent, MagicLink và yêu cầu gửi`
8. `PasswordEncoder` → `AuthService` — `passwordHash`
9. `AuthService` → `User` — `createEmail(email,passwordHash,now)`
10. `User` → `AuthService` — `User ACTIVE/USER/NONE với username=null`
11. `AuthService` → `UserRepository` — `save(user)`
12. `UserRepository` → `AuthService` — `persistedUser với id`
13. `AuthService` → `PolicyService` — `recordConsent(persistedUser.id,activeVersion.id,now)`
14. `AuthService` → `EmailVerificationService` — `sendVerification(persistedUser.id)`
15. `EmailVerificationService` → `TokenHasher` — `newOpaqueToken()`
16. `TokenHasher` → `EmailVerificationService` — `rawToken`
17. `EmailVerificationService` → `TokenHasher` — `hash(rawToken)`
18. `TokenHasher` → `EmailVerificationService` — `tokenHash`
19. `EmailVerificationService` → `MagicLink` — `newEmailVerification(userId,tokenHash,now)`
20. `MagicLink` → `EmailVerificationService` — `newLink với used=false`
21. `EmailVerificationService` → `MagicLinkRepository` — `save(newLink)`
22. `MagicLinkRepository` → `EmailVerificationService` — `persistedLink với sentAt`
23. `EmailVerificationService` → `EmailDelivery` — `recordVerification(userId,rawToken,now+1h)`
24. `EmailDelivery` → `EmailVerificationService` — `deliveryId`
25. `EmailVerificationService` → `AuthService` — `RegisterResult(EMAIL_PENDING,now+60s)`
26. `AuthService` → `AuthController` — `kết quả sau commit T1`

<!-- sequence-steps:end -->
[![Gửi lại và xác minh link](diagrams/m01-verify-email.svg)](diagrams/m01-verify-email.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AuthController` → `EmailVerificationService` — `resend(userId từ email)` · Nhánh `Gửi lại`
2. `EmailVerificationService` → `UserRepository` — `findForUpdate(userId)`
3. `UserRepository` → `EmailVerificationService` — `account`
4. `EmailVerificationService` → `MagicLinkRepository` — `findLatestForUpdate(userId,EMAIL_VERIFICATION)`
5. `MagicLinkRepository` → `EmailVerificationService` — `previousLink`
6. `EmailVerificationService` → `AuthController` — `429 TOO_MANY_REQUESTS` · Nhánh `Gửi lại` → `Chưa đủ 60 giây`
7. `EmailVerificationService` → `MagicLink` — `invalidate() trên previousLink` · Nhánh `Gửi lại` → `NONE và đủ 60 giây`
8. `EmailVerificationService` → `MagicLinkRepository` — `save(previousLink)`
9. `MagicLinkRepository` → `EmailVerificationService` — `invalidatedLink`
10. `EmailVerificationService` → `EmailVerificationService` — `sendVerification(userId)`
11. `EmailVerificationService` → `AuthController` — `ResendResult sau commit`
12. `AuthController` → `EmailVerificationService` — `verify(rawToken)` · Nhánh `Dùng link`
13. `EmailVerificationService` → `TokenHasher` — `hash(rawToken)`
14. `TokenHasher` → `EmailVerificationService` — `digest`
15. `EmailVerificationService` → `MagicLinkRepository` — `findUserIdByDigest(digest)`
16. `MagicLinkRepository` → `EmailVerificationService` — `userId hoặc empty`
17. `EmailVerificationService` → `UserRepository` — `findForUpdate(userId)` · Nhánh `Dùng link` → `Có userId`
18. `UserRepository` → `EmailVerificationService` — `account`
19. `EmailVerificationService` → `MagicLinkRepository` — `findByTokenForUpdate(digest)`
20. `MagicLinkRepository` → `EmailVerificationService` — `link`
21. `EmailVerificationService` → `AuthController` — `400 với code của link` · Nhánh `Dùng link` → `Link thiếu, quá hạn, sai mục đích, đã dùng hoặc account không còn NONE`
22. `EmailVerificationService` → `MagicLink` — `consume(now) trên link` · Nhánh `Dùng link` → `Link hợp lệ`
23. `MagicLink` → `EmailVerificationService` — `link.used=true`
24. `EmailVerificationService` → `User` — `verifyEmail() trên account`
25. `User` → `EmailVerificationService` — `account.verificationLevel=EMAIL_VERIFIED`
26. `EmailVerificationService` → `MagicLinkRepository` — `save(link)`
27. `MagicLinkRepository` → `EmailVerificationService` — `persistedLink`
28. `EmailVerificationService` → `UserRepository` — `save(account)`
29. `UserRepository` → `EmailVerificationService` — `persistedAccount`
30. `EmailVerificationService` → `AuthController` — `verifiedUser`
31. `AuthController` → `SessionService` — `open(verifiedUser.id,device)`
32. `SessionService` → `LoginSession` — `create(userId,device,refreshHash,accessExpiry,refreshExpiry)`
33. `LoginSession` → `SessionService` — `newSession`
34. `SessionService` → `LoginSessionRepository` — `save(newSession)`
35. `LoginSessionRepository` → `SessionService` — `persistedSession`
36. `SessionService` → `AuthController` — `SessionView dùng persistedSession`
   - Ngữ cảnh: `T2 commit rồi mới trả access token và refresh cookie`

<!-- sequence-steps:end -->
[![Tạo bằng Google hoặc chuyển đăng nhập](diagrams/m01-google-register.svg)](diagrams/m01-google-register.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AuthController` → `AuthService` — `loginWithGoogle(idToken,device)` · Nhánh `Nhận credential`
2. `AuthService` → `GoogleIdTokenVerifier` — `verify(idToken)`
3. `GoogleIdTokenVerifier` → `AuthService` — `verified subject/email hoặc lỗi`
4. `AuthService` → `AuthController` — `401 GOOGLE_TOKEN_INVALID` · Nhánh `Nhận credential` → `Credential không hợp lệ`
5. `AuthService` → `UserRepository` — `findByEmailKey(emailKey)` · Nhánh `Nhận credential` → `Danh tính hợp lệ`
6. `UserRepository` → `AuthService` — `account hoặc empty`
7. `AuthService` → `AuthController` — `chuyển danh tính đã kiểm sang SC-M01-007` · Nhánh `Nhận credential` → `Danh tính hợp lệ` → `Email đã có`
8. `AuthService` → `AuthController` — `CONSENT_REQUIRED(registrationContext)` · Nhánh `Nhận credential` → `Danh tính hợp lệ` → `Email mới`
9. `AuthController` → `AuthService` — `registerWithGoogle(registrationContext,policyVersionId,device)` · Nhánh `Xác nhận đồng ý`
10. `AuthService` → `PolicyService` — `current()`
11. `PolicyService` → `AuthService` — `activeVersion`
12. `AuthService` → `UserRepository` — `findByEmailKey(emailKey từ context)`
13. `UserRepository` → `AuthService` — `account hoặc empty`
14. `AuthService` → `AuthController` — `lỗi hoặc bàn giao Google cho tài khoản vừa tồn tại` · Nhánh `Xác nhận đồng ý` → `Context/dữ liệu sai, tạo mới bị chặn hoặc email đã được tạo`
15. `AuthService` → `User` — `createGoogle(email,googleSubject,now)` · Nhánh `Xác nhận đồng ý` → `T3 tạo tài khoản mới`
16. `User` → `AuthService` — `ACTIVE/USER/EMAIL_VERIFIED, passwordHash=null`
17. `AuthService` → `UserRepository` — `save(user)`
18. `UserRepository` → `AuthService` — `persistedUser`
19. `AuthService` → `PolicyService` — `recordConsent(user.id,activeVersion.id,now)`
20. `AuthService` → `SessionService` — `open(user.id,device)`
21. `SessionService` → `AuthService` — `SessionView`
22. `AuthService` → `AuthController` — `2xx với phiên sau commit`

<!-- sequence-steps:end -->
[![Hoàn tất định danh](diagrams/m01-complete-setup.svg)](diagrams/m01-complete-setup.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AccountController` → `AccountService` — `completeSetup(principal.userId,setupCommand)`
2. `AccountService` → `UserRepository` — `findForUpdate(userId)`
3. `UserRepository` → `AccountService` — `account`
4. `AccountService` → `UserRepository` — `existsByUsernameKey(lowercase(username))`
5. `UserRepository` → `AccountService` — `taken`
6. `AccountService` → `AccountController` — `401/403/400/409, không ghi T4` · Nhánh `Thiếu phiên, sai mức, trường invalid hoặc trùng username`
7. `AccountService` → `User` — `completeSetup(username,trim(displayName)) trên account` · Nhánh `Dữ liệu hợp lệ`
8. `User` → `AccountService` — `User SETUP_COMPLETED và tên đã chuẩn hóa`
9. `AccountService` → `Profile` — `setup(userId,avatarKey,gradeLevel,trim(bio))`
10. `Profile` → `AccountService` — `Profile`
11. `AccountService` → `ProfileRepository` — `save(profile)`
12. `ProfileRepository` → `AccountService` — `persistedProfile`
13. `AccountService` → `UserRepository` — `save(account)`
14. `UserRepository` → `AccountService` — `persistedUser`
15. `AccountService` → `AccountController` — `SessionUserView từ persistedUser và persistedProfile`

<!-- sequence-steps:end -->

## 5.1.4 Trạng thái
Tài khoản email đi từ NONE đến EMAIL_VERIFIED. Tài khoản Google mới bắt đầu ở EMAIL_VERIFIED. Hoàn tất định danh lưu username duy nhất và mở hành trình chính.