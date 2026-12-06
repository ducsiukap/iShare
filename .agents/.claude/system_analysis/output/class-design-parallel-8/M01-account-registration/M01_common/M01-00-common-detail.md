<!-- [Vietnamese Doc] Phần dùng chung của tính năng Đăng ký tài khoản (M01), skill designing-class-diagrams. -->

# M01-00 — Đăng ký tài khoản: phần dùng chung

[Vietnamese Doc] — Bản thiết kế chờ duyệt, ngày 2026-12-05. Tài liệu này giữ danh sách luồng đã xác nhận, các giai đoạn dùng chung (kiểm điều kiện tạo tài khoản, điểm đọc chính sách, mở phiên, bước 3 thiết lập tài khoản), sơ đồ phân tích chuẩn, sơ đồ lớp client chuẩn và hai sơ đồ tuần tự của bước 3. Tên lớp, hàm, mã lỗi và payload chưa có trong ARCH-001 là **đề xuất thiết kế**.

## 0. Danh sách luồng đã xác nhận và nguồn

Danh sách luồng được người dùng xác nhận ngày 2026-12-05, kèm các quyết định C1 (một endpoint Google hai pha), D1 (bỏ link "Đổi email"), GAP-SC-M01-008 (bước 1 gửi email sau commit, gửi lại gửi trong giao dịch) và gốc package `vn.ishare`.

| Luồng | Actor, điểm vào và kết quả | Điểm làm thay đổi thiết kế | Bao phủ SC/US | Detail và report |
|---|---|---|---|---|
| M01-01 Đăng ký bằng email | ACT-001 Guest (thành ACT-002 khi có phiên), ACT-005 gửi email. Vào `/register` (SCR-M01-01). Kết thúc: tài khoản ACTIVE/USER/SETUP_COMPLETED, có bản ghi đồng ý. | Bốn lệnh register → resend → verify → setup. Ghi `users` (có mật khẩu băm), `policy_consents`, `magic_links`, `login_sessions`, `profiles`. Gửi email qua SMTP. Phiên chỉ mở khi xác minh. | SC-M01-001 M1–M8, E1–E15, E27–E44. UC-M01-001, 002, 016, 003, 013. | [Phân tích–thiết kế](../M01_email-registration/M01-01-email-registration-analysis-design.md) · [Detail](../M01_email-registration/M01-01-email-registration-detail.md) · [Report](../M01_email-registration/M01-01-email-registration.md) |
| M01-02 Đăng ký bằng Google | ACT-001 Guest (thành ACT-002), ACT-004 Google Identity. Bấm GoogleButton trên SCR-M01-01, hoặc từ SCR-M01-04 khi email Google chưa có tài khoản (SC-M01-007 E56). Kết thúc: tài khoản Google ACTIVE/USER/SETUP_COMPLETED, có `google_link`, không có mật khẩu. | Danh tính ngoài bằng ID token. Một endpoint `POST /auth/google` hai pha: chưa đồng ý thì từ chối và không ghi gì. Không có mật khẩu, magic link hay bước 2. Phiên mở ngay khi tạo. display_name điền sẵn. Email đã có thì chuyển sang hành trình đăng nhập. | SC-M01-001 E16–E26. UC-M01-004, 003, 013. | [Phân tích–thiết kế](../M01_google-registration/M01-02-google-registration-analysis-design.md) · [Detail](../M01_google-registration/M01-02-google-registration-detail.md) · [Report](../M01_google-registration/M01-02-google-registration.md) |

**Ngoài phạm vi.** Tiếp tục đăng ký dở sau khi đăng nhập (SC-M01-007 E6, E20, E57, E106) thuộc tính năng đăng nhập và dùng lại các giai đoạn S3, S4 của tài liệu này. Liên kết Google vào tài khoản email (UC-M01-017, SC-M01-007 E68–E94, GAP-SC-M01-003) và trang chính sách (SC-M01-037) cũng nằm ngoài phạm vi.

| Nguồn (từ repo root) | Phiên bản | Trạng thái |
|---|---|---|
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | 1.10, 2026-10-24 | Đã chốt |
| [docs/specs/fr/FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md) (bio, Lớp/Khối, avatar ở bước 3) | 1.6 | Đã chốt |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | rev 2.3, 2026-11-24 | Chờ duyệt |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | scenarios v1.5, 2026-11-29 | Đang soạn, 8 GAP mở |
| [ARCH-001](../../../architecture/ARCH-001-kien-truc-va-skeleton.md) | v0.4, 2026-12-01 | Chờ duyệt triển khai |
| [ADR-001](../../../adr/ADR-001-chia-module-he-thong.md), [ADR-002](../../../adr/ADR-002-four-layer-backend-modules.md) | 2026-12-01 | Accepted / bốn layer theo chỉ đạo |
| [CD-M01](../../../data-model/cd/CD-M01.md), [DB-M01](../../../data-model/db/DB-M01.md), [CD-M02](../../../data-model/cd/CD-M02.md), [DB-M02](../../../data-model/db/DB-M02.md) | 1.0 | Đã chốt |
| [routes.md](../../../../../../../docs/specs/design/handoff/routes.md), [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md), [flows.md](../../../../../../../docs/specs/design/flows.md) | 1.0 / 1.1 / 1.0 | Đã chốt |
| Bản canvas `docs/resources/design/canvas/giao-dien/project/SCR-M01-0{1,2,3}--*.dc.html` | 2026-12-02 | Bản sao của thiết kế đã chốt. Figma không truy cập được lúc thiết kế |
| Code hiện có: `source/frontend/src/shared/{api,auth}.ts`, `features/user/routes.tsx`. Backend chỉ có skeleton `vn.ishare` | checkout hiện tại | Trang M01 còn là placeholder |

## 1. Các giai đoạn và hợp đồng dùng chung

### 1.1 S1 — Kiểm điều kiện tạo tài khoản

Giai đoạn này áp cho `AuthService.register` (email) và nhánh tạo mới của `AuthService.signInWithGoogle`. Nó không áp cho resend, verify, setup, vì công tắc tạm dừng vẫn cho tài khoản đã qua bước 1 làm tiếp (FR-M01-01.09, BR-M01-33).

| Thứ tự | Lời gọi | Kết quả |
|---|---|---|
| 1 | `SignupGuard.assertSignupOpen()` *(đề xuất)* gọi `FeatureSwitchService.isOn(MAINTENANCE_MODE)` | Đang bật thì `BusinessException(MAINTENANCE)`, trả `503 MAINTENANCE`. Không ghi gì. FR-M01-01.12. |
| 2 | `FeatureSwitchService.isOn(REGISTRATION_PAUSED)` | Đang bật thì `403 REGISTRATION_PAUSED` *(đề xuất)*. Không ghi gì. FR-M01-01.08, FR-M01-04.10. |
| 3 | `PolicyService.requireCurrent(long acceptedPolicyVersionId)` → `PolicyVersionRepository.findTopByOrderByReleasedAtDesc()` | Trả `PolicyVersion` hiện hành. ID gửi lên khác bản hiện hành thì `409 POLICY_VERSION_CHANGED` *(đề xuất)*. Thiếu ID nghĩa là chưa đồng ý: email trả `400 VALIDATION_FAILED` (field `acceptedPolicyVersionId`), Google trả `409 SIGNUP_CONSENT_REQUIRED`. |
| 4 | `User.registerWithEmail(...)` hoặc `User.registerWithGoogle(...)` | Factory gán `role = USER`, `status = ACTIVE`, `createdAt = now`, `isRoot = false`, `totalPoints = 0` (FR-M01-01.02, BR-M01-01). |
| 5 | `PolicyService.recordConsent(User user, PolicyVersion version, Instant now)` → `PolicyConsent.of(user, version, now)` → `PolicyConsentRepository.save` | Ghi thời điểm và phiên bản đồng ý (FR-M01-01.14, FR-M01-04.13). |

Kiểm tra bảo trì ở đây là điều kiện nghiệp vụ của lệnh tạo tài khoản. Ngoài ra `RequestGateFilter` vẫn chặn thao tác của người không phải ADMIN trong khi bảo trì (BR-M01-37). Giả định A-01: cổng áp cho mọi request `/api/v1/**` trừ `/config/public`, `/auth/login`, `/auth/google`, `/auth/refresh`, nên resend, verify, setup cũng nhận `503 MAINTENANCE` khi bảo trì.

### 1.2 S2 — Điểm đọc chính sách (EP-REG-POLICY)

`RegisterPage` và `GoogleSignupConsentDialog` hiển thị liên kết tới `/policy` (FR-M01-01.04). Liên kết mở **tab mới** (`target="_blank"`, `rel="noopener"`). Nhờ đó dữ liệu đang nhập được giữ và người dùng quay về đúng điểm đồng ý (SC-M01-001 E7.3, E21). Việc đọc không ghi nhận đồng ý (SC-M01-037). Phiên bản hiển thị ở ô đồng ý lấy từ `GET /api/v1/policies/current` (`PolicyController.current()` → `PolicyService.current()`), trả `200 { id, version, releasedAt }`.

### 1.3 S4 — Mở phiên và phát token

`SessionService.open(User user, String device, Instant now): IssuedSession` chạy trong giao dịch của bên gọi (`Propagation.MANDATORY`). Nó được gọi từ `EmailVerificationService.verify` (email) và `AuthService.signInWithGoogle` (Google).

| Bước | Lời gọi | Ghi |
|---|---|---|
| 1 | `TokenHasher.newOpaqueToken()` → `raw`, rồi `TokenHasher.hash(raw)` | Không lưu refresh token gốc. |
| 2 | `LoginSession.open(user, device, hash, now)` | `setUser(user)`, `setDevice(device)`, `setAccessExpiresAt(now + 1h)`, `setRefreshToken(hash)`, `setRefreshExpiresAt(now + 30d)` (BR-M01-16, BR-M01-17). |
| 3 | `LoginSessionRepository.save(session)` | Lấy `id` để đặt vào claim `sid`. |
| 4 | `AccessTokenService.issue(user.getId(), user.getRole().name(), session.getId())` → `IssuedToken(token, expiresAt)` | JWT HS256 1 giờ. |
| 5 | Trả `IssuedSession(sessionId, accessToken, accessExpiresAt, rawRefreshToken, refreshExpiresAt)` | Controller gọi `RefreshCookies.issue(rawRefreshToken)` và đặt `Set-Cookie: ISHARE_RT` sau khi service đã commit. |

Body chung của lệnh có phiên là `AuthResponse { accessToken, expiresAt, user: SessionUser, nextStep, prefill }`. `nextStep` là `"SETUP"` khi tài khoản ở EMAIL_VERIFIED. `prefill` chỉ có ở Google (`{ displayName }`), các lệnh khác trả `null`.

### 1.4 S3 — Bước 3 thiết lập tài khoản

Bước 3 là giai đoạn cuối chung của hai biến thể (SC-M01-001 M7–M8, E11–E15, E22–E26, E27–E37). Actor là ACT-002, có phiên hợp lệ và tài khoản ở EMAIL_VERIFIED.

#### 1.4.1 Phân tích

| SC và bước, nguồn | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| M6/E16.6 → M7, FR-M01-02.02, FR-M01-04.01 | AccountSetupForm | Chỉ báo bước | `out` | Bước 3/3. Hai bước đầu đã xong. |
| M7, FR-M01-03.01, BR-M01-05 | AccountSetupForm | username | `in` | Chuỗi 3–20 ký tự a–z, A–Z, 0–9, `_`. Giữ nguyên hoa thường. Gửi vào A07. |
| M7, E16.7, FR-M01-04.02, BR-M01-06 | AccountSetupForm | display_name | `in`, `out` | Google: hiển thị tên lấy từ Google (prefill của A06) và cho sửa. Email: ô trống. Gửi vào A07. |
| E27.7, FR-M01-03.02/03, FR-M02-03.03/04 | AccountSetupForm | bio và bộ đếm | `in`, `out` | Tối đa 155 ký tự sau trim. Bộ đếm hiện số ký tự đã dùng. Bỏ qua được. |
| E27.7, FR-M02-03.06/07 | AccountSetupForm | Lớp/Khối | `in` | Không chọn, 10, 11, 12. |
| E27.7, FR-M02-04.01–.04 | AccountSetupForm | avatar | `in`, `out` | JPEG/PNG/WebP ≤5 MB, có xem trước. Bỏ qua được. |
| M7, E11–E15, E34–E37 | AccountSetupForm | Hoàn tất, lỗi theo ô | `sub`, `out` | Bấm Hoàn tất gọi A07. Lỗi hiện dưới từng ô, dữ liệu đã nhập được giữ. |

| Mã và thao tác logic | Kích hoạt | Input và nguồn | Output hoặc đổi trạng thái | Owner logic và lý do |
|---|---|---|---|---|
| A07 `completeSetup` | Bấm Hoàn tất | Người dùng của phiên; username, display_name, bio, Lớp/Khối, avatar từ form | User: lưu username, display_name đã trim, `verificationLevel` EMAIL_VERIFIED → SETUP_COMPLETED. Profile mới có bio, Lớp/Khối, avatar nếu nhập. | Kết quả là `User` đã hoàn tất, nên User sở hữu bất biến username/display_name và chuyển mức. Profile sở hữu quy tắc trường tùy chọn (M02). Use case RegisterAccount điều phối kiểm trùng username, tải avatar và ghi hai thực thể trong một giao dịch. |

#### 1.4.2 Thiết kế tĩnh

**Bố cục SCR-M01-03 (handoff, trạng thái default/validation).** Khung `CenterLayout` với `PageLayout --center`. Trên cùng là `StepIndicator`, tiếp theo là tiêu đề "Thiết lập hồ sơ" và câu "Username và tên hiển thị là bắt buộc; các mục khác bỏ qua được". Sau đó lần lượt `AvatarUpload` (không bắt buộc), `TextField` Username kèm gợi ý "3–20 ký tự: chữ cái không dấu, chữ số và dấu _", `TextField` Tên hiển thị kèm gợi ý "Tối đa 50 ký tự; trùng tên người khác vẫn được", `TextArea` Giới thiệu với bộ đếm `n/155`, `Select` Lớp/Khối (Không chọn, Lớp 10, 11, 12) và nút Hoàn tất. Trạng thái validation hiện lỗi dưới ô.

| Trang hoặc lớp sở hữu | Thành phần tường minh và kiểu | Dữ liệu và điều kiện | Sự kiện, callback và đích |
|---|---|---|---|
| `AccountSetupPage` (SCR-M01-03, `/register/setup`, guard `auth`) | `StepIndicator steps=["Tài khoản","Xác minh email","Thiết lập hồ sơ"] current=2` | Cố định | — |
| `AccountSetupPage` | `AvatarUpload` (`src?: string`, `name: string`, `maxSize = 5 MB`, `error?: string`) | `src` là URL xem trước của `avatarFile`. `name` là `form.displayName`. | `onChange(f: File \| null)`: `checkUpload(f, ['image'])` lỗi thì đặt `fieldErrors.avatar` và không giữ tệp, hợp lệ thì gán `avatarFile`. |
| `AccountSetupPage` | `TextField` username (`value: string`, `error?: string`) | `form.username`. Lỗi lấy từ `fieldErrors.username`. | `onChange` cập nhật form và xóa lỗi của ô. |
| `AccountSetupPage` | `TextField` displayName | `form.displayName`, khởi tạo từ `prefillDisplayName` (Google) hoặc `""`. | `onChange` cập nhật form. |
| `AccountSetupPage` | `TextArea` bio (`maxLength` hiển thị 155, bộ đếm) | `form.bio`. Đếm sau trim theo grapheme (emoji, xuống dòng là một ký tự, BR-M02-33). | `onChange` cập nhật form. |
| `AccountSetupPage` | `Select<GradeLevel \| "">` | `form.gradeLevel`, mặc định `""` (Không chọn). | `onChange`. |
| `AccountSetupPage` | `Button` Hoàn tất (`loading`) | Khóa khi `mutation.isPending`. | `onSubmit()` → `useCompleteSetupMutation().mutate({ form, avatarFile })`. |

| Owner | Thuộc tính ẩn, kiểu | Khởi tạo và nguồn | Cập nhật hoặc reset | Nơi dùng |
|---|---|---|---|---|
| `AccountSetupPage` | `form: SetupForm { username: string; displayName: string; bio: string; gradeLevel: GradeLevel \| "" }` | Rỗng. `displayName` lấy từ `prefillDisplayName`. | Theo `onChange` của từng ô. Giữ nguyên khi gửi lỗi. | Payload `data` của A07. |
| `AccountSetupPage` | `avatarFile: File \| null` | `null` | Đặt bởi `AvatarUpload.onChange`. Gỡ ảnh thì `null`. | Phần `avatar` của multipart. |
| `AccountSetupPage` | `fieldErrors: FieldErrorMap` (map tên ô → thông điệp) | `{}` | Đặt từ `ApiError.errors[]` (400), từ `USERNAME_TAKEN` (409) cho ô username, từ `PAYLOAD_TOO_LARGE` (413) cho ô avatar, từ `checkUpload`. | Thuộc tính `error` của từng ô. |
| `AccountSetupPage` | `prefillDisplayName: string \| null` | Đọc `sessionStorage["ishare.setupPrefill"]` (try/catch) khi mount. | Xóa sau khi A07 thành công. | Giá trị đầu của `form.displayName`. |
| `useCompleteSetupMutation` (React Query) | `isPending: boolean`, `error: ApiError \| null` | Theo mutation | Theo request | Khóa nút, hiển thị lỗi. |

| Phân tích | Lớp khai báo và hàm | Input có kiểu và nguồn | Output có kiểu | Mục đích, caller, lỗi và ghi |
|---|---|---|---|---|
| A07 HTTP | `vn.ishare.user.controller.MeController.completeSetup(CurrentUser me, SetupRequest data, MultipartFile avatar)` | `me` từ JWT (`CurrentUser.require()`); `data` là part JSON `data`; `avatar` là part `avatar`, có thể vắng | `SetupResponse { user: SessionUser, nextStep: null }`, HTTP 200 | `PUT /api/v1/me/setup`, `multipart/form-data`. Ánh xạ sang `SetupCommand`. |
| A07 | `AccountService.completeSetup(long userId, SetupCommand cmd, MultipartFile avatar): SetupResult` → `AccountServiceImpl` | `userId` từ controller. `SetupCommand(username, displayName, bio, gradeLevel)`. | `SetupResult(UserSummary user)` | Không đặt `@Transactional` ở điểm vào. Kiểm dữ liệu, tải avatar ngoài giao dịch, ghi qua `TransactionTemplate`, dọn ảnh khi rollback. |
| A07 kiểm dữ liệu | `SetupValidator.validate(SetupCommand cmd, MultipartFile avatar): List<FieldError>` *(đề xuất, `vn.ishare.user.service`)* | Như trên | Danh sách lỗi theo ô, rỗng nếu hợp lệ | username `^[A-Za-z0-9_]{3,20}$`. display_name: trim, 1–50 code point sau chuẩn hóa NFC, `^[\p{L}\p{M}\p{Nd} .,\-_'()]+$`. bio: trim, rỗng thì `null`, ≤155 grapheme. gradeLevel ∈ `GRADE_10..12` hoặc `null`. avatar: `UploadPolicy.IMAGE_TYPES`, kiểm magic bytes, ≤5 MB. Có lỗi thì `400 VALIDATION_FAILED` + `errors[]`. Riêng avatar quá 5 MB trả `413 PAYLOAD_TOO_LARGE` + `maxBytes`. |
| A07 tải ảnh | `CloudinaryFileStorage.store(MultipartFile file, UploadPolicy policy, String folder): StoredFile` | `avatar`, `UploadPolicy.AVATAR`, `"avatars"` | `StoredFile(url, publicId, bytes, contentType, originalName)` | Gọi trước giao dịch. Lỗi lưu ảnh thì `503 FILE_STORAGE_UNAVAILABLE` *(đề xuất)*, chưa ghi DB. |
| A07 đọc | `UserRepository.findByIdForUpdate(long id): Optional<User>` | `userId` | User đã khóa `PESSIMISTIC_WRITE` | Không thấy thì `401 UNAUTHENTICATED`. |
| A07 kiểm trùng | `UserRepository.existsByUsernameIgnoreCaseAndIdNot(String username, long id): boolean` | username | `true` nếu trùng, kể cả tài khoản DELETED | Trùng thì `409 USERNAME_TAKEN`. Unique index `lower(username)` chặn đua ghi (lỗi ràng buộc dịch thành cùng mã). |
| A07 entity | `User.completeSetup(String username, String displayName): void` | Đã kiểm | Entity managed đổi | `verificationLevel != EMAIL_VERIFIED` thì `IllegalStateException`. Gán `setUsername(username)`, `setDisplayName(displayName)`, `setVerificationLevel(SETUP_COMPLETED)`. |
| A07 đọc hồ sơ | `ProfileRepository.findByUserId(long userId): Optional<Profile>` | `userId` | Hồ sơ nếu đã có | Thường rỗng vì hồ sơ được tạo ở bước 3 (DB-M02 DD-M02-02). |
| A07 entity | `Profile.createForSetup(User user, String bio, GradeLevel gradeLevel, String avatarUrl): Profile` hoặc `profile.applySetup(bio, gradeLevel, avatarUrl)` | Giá trị đã chuẩn hóa | Profile mới hoặc đã cập nhật | `setUser`, `setBio`, `setGradeLevel`, `setAvatar(storedFile.url hoặc null)`. |
| A07 lưu | `ProfileRepository.save(profile)`; User được flush khi commit | — | — | Hai ghi trong một giao dịch. |
| A07 bù trừ | `CloudinaryFileStorage.delete(String publicId)` | `storedFile.publicId` | `void` | Gọi khi giao dịch ném lỗi sau khi đã tải ảnh. Xóa lỗi thì ghi log ảnh mồ côi. |

**Cổng truy cập của bước 3.** `RequestGateFilter` hỏi `AccountGate.check(userId, path)`. Với tài khoản ACTIVE ở EMAIL_VERIFIED, cổng cho qua `GET /me`, `PUT /me/setup`, `POST /auth/logout`, `GET /policies/current`. Mọi đường khác trả `403 ONBOARDING_REQUIRED` (`step = "SETUP"`). Với tài khoản ở NONE, cổng trả `403 ONBOARDING_REQUIRED` (`step = "VERIFY_EMAIL"`) cho cả `PUT /me/setup` (FR-M01-03.08). Service kiểm lại mức xác minh như một hàng rào thứ hai.

#### 1.4.3 Thứ tự gọi và lỗi

| Thứ tự và owner | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 `MeController` | `completeSetup(me, data, avatar)` → `accountService.completeSetup(me.id(), new SetupCommand(data.username(), data.displayName(), data.bio(), data.gradeLevel()), avatar)` | Không có JWT thì filter trả `401 UNAUTHENTICATED` (SC E33.8), không ghi gì. | — |
| 2 `AccountServiceImpl` | `setupValidator.validate(cmd, avatar)` | Gom mọi lỗi theo ô. Chưa đọc DB, chưa tải ảnh. | `400 VALIDATION_FAILED` (E11–E15, E22–E26, E34–E36) hoặc `413 PAYLOAD_TOO_LARGE` (E37). Không ghi gì. |
| 3 `AccountServiceImpl` | Nếu có avatar: `stored = fileStorage.store(avatar, UploadPolicy.AVATAR, "avatars")` | Ngoài giao dịch. | Lỗi thì `503 FILE_STORAGE_UNAVAILABLE`, không ghi DB. |
| 4 `TransactionTemplate.execute` | `user = userRepository.findByIdForUpdate(userId)` | `status != ACTIVE` thì để `AccountGate` xử lý. `NONE` thì `403 ONBOARDING_REQUIRED step=VERIFY_EMAIL`. `SETUP_COMPLETED` thì `409 SETUP_ALREADY_COMPLETED` *(đề xuất)*. | Rollback, rồi xóa ảnh đã tải. |
| 5 | `userRepository.existsByUsernameIgnoreCaseAndIdNot(cmd.username(), userId)` | `true` thì ném `USERNAME_TAKEN`. | `409 USERNAME_TAKEN` (E13, E24, E30). Rollback, xóa ảnh. |
| 6 | `user.completeSetup(cmd.username(), displayNameTrimmed)` | `username` giữ nguyên hoa thường (FR-M01-03.11). `displayName` đã trim (FR-M01-03.12). Mức → SETUP_COMPLETED. | — |
| 7 | `profile = profileRepository.findByUserId(userId).map(p -> p.applySetup(...)).orElseGet(() -> Profile.createForSetup(user, bioOrNull, gradeOrNull, urlOrNull))` → `profileRepository.save(profile)` | bio đã trim, toàn khoảng trắng thì `null` (FR-M02-03.11/12). | — |
| 8 | Commit | Flush `users`, insert `profiles`. Lỗi unique `lower(username)` thì dịch thành `409 USERNAME_TAKEN`. | Sau commit gọi `accountGate.invalidate(userId)` *(đề xuất trên `AccountGateImpl`)* để bỏ cache cổng. |
| 9 `MeController` | Ánh xạ `SetupResult` | — | `200 { user: { id, username, displayName, avatarUrl, role }, nextStep: null }` |

Ví dụ request (SC-M01-001 E27.7). Phần `data`:

```json
{ "username": "An_12A1", "displayName": "  Minh An  ", "bio": "  Thích Toán 📐  ", "gradeLevel": "GRADE_12" }
```

Phần `avatar` là `an.png`, `image/png`, 1 MB. Phản hồi:

```json
{ "user": { "id": 101, "username": "An_12A1", "displayName": "Minh An", "avatarUrl": "https://res.cloudinary.com/.../an.png", "role": "USER" }, "nextStep": null }
```

Ví dụ lỗi (E12 và E15):

```json
{ "status": 400, "code": "VALIDATION_FAILED", "errors": [ { "field": "username", "message": "USERNAME_INVALID" }, { "field": "displayName", "message": "DISPLAY_NAME_INVALID_CHARS" } ] }
```

## 2. Sơ đồ dùng chung

### 2.1 Sơ đồ lớp phân tích chuẩn

Một sơ đồ dùng cho cả hai biến thể vì các lớp biên và thực thể giống nhau. Ghi chú trên sơ đồ chỉ biến thể sở hữu từng lớp điều khiển. Thao tác A02–A04 thuộc email, A05–A06 thuộc Google, A01 và A07 dùng chung.

```mermaid
classDiagram
    direction LR
    class RegistrationForm {
        <<boundary>>
        outSteps
        inEmail
        inPassword
        inConsent
        subPolicyLink
        subCreateAccount
        subGoogle
        outBanner
        outFieldErrors
    }
    class GoogleConsentDialog {
        <<boundary>>
        outGoogleEmail
        outGoogleName
        inConsent
        subPolicyLink
        subConfirm
        subCancel
        outError
    }
    class VerificationScreen {
        <<boundary>>
        outPendingEmail
        outLinkState
        subResend
        outResendResult
        subGoToLogin
    }
    class AccountSetupForm {
        <<boundary>>
        outSteps
        inOutAvatar
        inUsername
        inOutDisplayName
        inBio
        outBioCount
        inGradeLevel
        subComplete
        outFieldErrors
    }
    class RegisterAccount {
        <<control>>
        +loadCurrentPolicy() A01
        +completeSetup() A07
    }
    class EmailRegistration {
        <<control>>
        +registerWithEmail() A02
        +resendVerification() A03
        +verifyEmail() A04
    }
    class GoogleRegistration {
        <<control>>
        +identifyGoogleUser() A05
        +signUpWithGoogle() A06
    }
    class User {
        email
        password
        username
        displayName
        role
        status
        verificationLevel
        googleLink
        createdAt
    }
    class MagicLink {
        purpose
        token
        sentAt
        isUsed
    }
    class PolicyVersion {
        version
        releasedAt
    }
    class PolicyConsent {
        agreedAt
    }
    class LoginSession {
        device
        accessExpiresAt
        refreshToken
        refreshExpiresAt
    }
    class Profile {
        avatar
        bio
        gradeLevel
    }
    note for EmailRegistration "Chỉ biến thể M01-01 email"
    note for GoogleRegistration "Chỉ biến thể M01-02 Google"
    RegistrationForm ..> RegisterAccount
    RegistrationForm ..> EmailRegistration
    RegistrationForm ..> GoogleRegistration
    RegistrationForm ..> GoogleConsentDialog : mở khi cần đồng ý
    GoogleConsentDialog ..> GoogleRegistration
    RegistrationForm ..> VerificationScreen : sau khi tạo email
    VerificationScreen ..> EmailRegistration
    VerificationScreen ..> AccountSetupForm : xác minh xong
    GoogleRegistration ..> AccountSetupForm : tạo xong
    AccountSetupForm ..> RegisterAccount
    RegisterAccount ..> User
    RegisterAccount ..> Profile
    RegisterAccount ..> PolicyVersion
    EmailRegistration ..> User
    EmailRegistration ..> MagicLink
    EmailRegistration ..> PolicyConsent
    EmailRegistration ..> LoginSession
    GoogleRegistration ..> User
    GoogleRegistration ..> PolicyConsent
    GoogleRegistration ..> LoginSession
    User "1" o-- "0..*" MagicLink
    User "1" o-- "0..*" PolicyConsent
    PolicyConsent "0..*" --> "1" PolicyVersion
    User "1" o-- "0..*" LoginSession
    User "1" o-- "0..1" Profile
```

[![Sơ đồ lớp phân tích dùng chung của tính năng Đăng ký tài khoản](diagrams/M01-00-analysis-classes.svg)](diagrams/M01-00-analysis-classes.svg)

Bội số lấy từ CD-M01 (R-M01-01, 03, 04, 05) và DB-M02 (DD-M02-02). Quan hệ User–Profile là 1–0..1 vì hồ sơ chỉ được tạo ở bước 3.

### 2.2 Sơ đồ lớp client chuẩn

Sơ đồ này dùng chung cho hai biến thể vì chúng có cùng màn hình và cùng hợp đồng. `GoogleLoginButton` và `GoogleSignupConsentDialog` chỉ tham gia biến thể Google. `VerifyEmailPage` chỉ tham gia biến thể email. Tiền tố `in`, `out`, `sub` đánh dấu thành phần nhìn thấy. Các thuộc tính còn lại là props, state hoặc cache. Dấu `?` nghĩa là có thể vắng.

```mermaid
classDiagram
    direction LR
    class RegisterPage {
        <<boundary>>
        -StepIndicator outSteps
        -GoogleLoginButton subGoogle
        -TextField inEmail
        -TextField inPassword
        -Checkbox inConsent
        -Link subPolicyLink
        -Button subCreateAccount
        -Alert outBanner
        -RegisterForm form
        -FieldErrorMap fieldErrors
        -RegisterBanner? banner
        -CurrentPolicy? policy
        +submitRegister()
        +handleGoogleSignedIn(res)
        +handleGoogleError(code)
    }
    class GoogleLoginButton {
        <<boundary>>
        -GoogleButton subGoogle
        -Alert outGoogleError
        -boolean busy
        -string? idToken
        -SignupConsentPrompt? prompt
        -boolean dialogOpen
        -string? dialogError
        +onSignedIn(res)
        +onError(code)
        +requestIdToken()
        +sendIdToken(idToken, acceptedPolicyVersionId)
        +confirmConsent()
    }
    class GoogleSignupConsentDialog {
        <<boundary>>
        -Dialog outDialog
        -string outGoogleEmail
        -string outGoogleName
        -Checkbox inConsent
        -Link subPolicyLink
        -Button subConfirm
        -Button subCancel
        -string? outError
        -boolean checked
        +prompt SignupConsentPrompt
        +busy boolean
        +onConfirm()
        +onCancel()
    }
    class VerifyEmailPage {
        <<boundary>>
        -StepIndicator outSteps
        -string outPendingEmail
        -Alert outLinkState
        -Button subResend
        -Link subGoToLogin
        -string? token
        -VerifyMode mode
        -string? pendingEmail
        -LinkState linkState
        -number? retryAfterSeconds
        -boolean verifyStarted
        +verifyLink(token)
        +resend()
    }
    class AccountSetupPage {
        <<boundary>>
        -StepIndicator outSteps
        -AvatarUpload inOutAvatar
        -TextField inUsername
        -TextField inOutDisplayName
        -TextArea inBio
        -Select inGradeLevel
        -Button subComplete
        -SetupForm form
        -File? avatarFile
        -FieldErrorMap fieldErrors
        -string? prefillDisplayName
        +submitSetup()
    }
    class UserApi {
        <<module>>
        +getCurrentPolicy() CurrentPolicy
        +register(input) RegisterResponse
        +resendVerification(email) ResendResponse
        +verifyEmail(token) AuthResponse
        +completeSetup(form, avatarFile) SetupResponse
    }
    class SharedAuth {
        <<module>>
        +loginWithGoogle(idToken, acceptedPolicyVersionId) AuthResponse
        +acceptAuthResponse(res)
        +updateSessionUser(patch, nextStep)
    }
    class AuthError {
        +number status
        +string code
        +ProblemExtra extra
    }
    class SharedApi {
        <<module>>
        +apiFetch(path, options)
        +checkUpload(file, kinds)
    }
    class AppGate {
        <<boundary>>
        +onGlobalError(error)
    }
    class SignupConsentPrompt {
        +string email
        +string googleName
        +number policyVersionId
        +string policyVersion
    }
    class RegisterForm {
        +string email
        +string password
        +boolean consent
    }
    class SetupForm {
        +string username
        +string displayName
        +string bio
        +GradeLevel gradeLevel
    }
    note for GoogleLoginButton "Chỉ biến thể Google. Dùng lại trên LoginPage"
    note for VerifyEmailPage "Chỉ biến thể email"
    RegisterPage *-- GoogleLoginButton
    RegisterPage *-- RegisterForm
    GoogleLoginButton *-- GoogleSignupConsentDialog
    GoogleLoginButton *-- SignupConsentPrompt
    AccountSetupPage *-- SetupForm
    RegisterPage ..> VerifyEmailPage : điều hướng
    RegisterPage ..> AccountSetupPage : điều hướng
    VerifyEmailPage ..> AccountSetupPage : điều hướng
    RegisterPage ..> UserApi
    VerifyEmailPage ..> UserApi
    AccountSetupPage ..> UserApi
    GoogleLoginButton ..> SharedAuth
    SharedAuth ..> AuthError
    UserApi ..> SharedApi
    UserApi ..> SharedAuth
    SharedApi ..> AppGate : mã lỗi toàn cục
```

[![Sơ đồ lớp client dùng chung của tính năng Đăng ký tài khoản](diagrams/M01-00-client-classes.svg)](diagrams/M01-00-client-classes.svg)

**Đặt mã client.** Trang trong `source/frontend/src/features/user/pages/`. `GoogleLoginButton.tsx` và `GoogleSignupConsentDialog.tsx` trong `features/user/components/`. Hàm và hook trong `features/user/api.ts`, kiểu trong `features/user/types.ts`. Đề xuất sửa `shared/auth.ts` ở hai chỗ: `loginWithGoogle(idToken, acceptedPolicyVersionId?)` thêm tham số thứ hai, và `AuthError` mang thêm `extra` (thuộc tính problem+json) để đọc `email`, `googleName`, `policyVersionId`. `verifyEmail` gọi `apiFetch` rồi `acceptAuthResponse(res)` để lưu token.

### 2.3 Tuần tự client của bước 3

```mermaid
sequenceDiagram
    actor U as Chủ tài khoản
    participant P as AccountSetupPage
    participant A as AvatarUpload
    participant F as UserApi
    participant H as SharedApi
    participant Au as SharedAuth
    participant G as AppGate
    participant S as Server

    U->>P: Mở /register/setup
    Note over P: form.displayName = prefillDisplayName hoặc rỗng
    opt Chọn avatar
        U->>A: Chọn tệp
        A->>P: onChange(file)
        P->>H: checkUpload(file, image)
        alt Sai loại hoặc quá 5 MB
            H-->>P: FILE_TYPE_NOT_ALLOWED hoặc FILE_TOO_LARGE
            Note over P: fieldErrors.avatar, không giữ tệp
        else Hợp lệ
            Note over P: avatarFile = file, hiện xem trước
        end
    end
    U->>P: Nhập username, tên hiển thị, bấm Hoàn tất
    P->>F: completeSetup(form, avatarFile)
    F->>H: apiFetch("/me/setup", PUT, FormData data và avatar)
    H->>S: PUT /api/v1/me/setup
    alt 200
        S-->>H: SetupResponse
        H-->>F: SetupResponse
        F->>Au: updateSessionUser(user, null)
        F-->>P: thành công
        Note over P: Xóa sessionStorage setupPrefill, điều hướng tới /
    else 400 VALIDATION_FAILED
        S-->>H: problem+json errors
        H-->>P: ApiError
        Note over P: fieldErrors theo errors[].field, giữ dữ liệu
    else 409 USERNAME_TAKEN
        S-->>H: problem+json
        H-->>P: ApiError
        Note over P: fieldErrors.username
    else 413 PAYLOAD_TOO_LARGE
        S-->>H: problem+json maxBytes
        H-->>P: ApiError
        Note over P: fieldErrors.avatar
    else 403 ONBOARDING_REQUIRED hoặc 401
        S-->>H: problem+json
        H->>G: onGlobalError(error)
        Note over G: VERIFY_EMAIL về /register/verify, 401 về /login
    end
```

[![Tuần tự client của bước 3 thiết lập tài khoản](diagrams/M01-00-fe-setup-sequence.svg)](diagrams/M01-00-fe-setup-sequence.svg)

### 2.4 Tuần tự server của bước 3

```mermaid
sequenceDiagram
    participant C as MeController
    participant A as AccountServiceImpl
    participant V as SetupValidator
    participant St as CloudinaryFileStorage
    participant T as TransactionTemplate
    participant UR as UserRepository
    participant U as User
    participant PR as ProfileRepository
    participant Pf as Profile

    C->>A: completeSetup(userId, cmd, avatar)
    A->>V: validate(cmd, avatar)
    break Có lỗi theo ô
        A-->>C: BusinessException VALIDATION_FAILED hoặc PAYLOAD_TOO_LARGE
        C-->>C: 400 hoặc 413, không ghi gì
    end
    opt Có avatar
        A->>St: store(avatar, AVATAR, "avatars")
        St-->>A: StoredFile url, publicId
    end
    A->>T: execute(ghi bước 3)
    T->>UR: findByIdForUpdate(userId)
    UR-->>T: User đã khóa
    break Mức NONE hoặc đã SETUP_COMPLETED
        T-->>A: Rollback, 403 ONBOARDING_REQUIRED hoặc 409
        A->>St: delete(publicId) nếu đã tải
    end
    T->>UR: existsByUsernameIgnoreCaseAndIdNot(username, userId)
    break Username trùng, kể cả của DELETED
        T-->>A: Rollback, 409 USERNAME_TAKEN
        A->>St: delete(publicId) nếu đã tải
    end
    T->>U: completeSetup(username, displayNameTrimmed)
    Note over U: setUsername, setDisplayName, setVerificationLevel SETUP_COMPLETED
    T->>PR: findByUserId(userId)
    PR-->>T: rỗng
    T->>Pf: createForSetup(user, bio, gradeLevel, avatarUrl)
    T->>PR: save(profile)
    Note over T,UR: Commit, flush users và insert profiles
    T-->>A: SetupResult
    A-->>C: SetupResult
    C-->>C: 200 SetupResponse
```

[![Tuần tự server của bước 3 thiết lập tài khoản](diagrams/M01-00-be-setup-sequence.svg)](diagrams/M01-00-be-setup-sequence.svg)

## 3. GAP, giả định và kiểm tra của phần chung

| Mã | Giả định hoặc quyết định | Căn cứ | Hành vi bị ảnh hưởng |
|---|---|---|---|
| GAP-SC-M01-002 | Phiên của bước 3: biến thể email mở phiên khi xác minh link thành công, biến thể Google mở phiên khi tạo tài khoản. Bước 1 email không mở phiên. Gửi bước 3 không có phiên thì `401 UNAUTHENTICATED`. | ARCH-001 §8.1 bước 3. Quyết định xác nhận ngày 2026-12-05. | S3, S4. SC-M01-001 E33. |
| A-01 | Cổng bảo trì áp cho mọi request trừ `/config/public`, `/auth/login`, `/auth/google`, `/auth/refresh`. Lệnh tạo tài khoản tự kiểm thêm. | BR-M01-37, FR-M01-01.12, ARCH-001 §5.7.3 | S1, resend, verify, setup. |
| A-02 | Hồ sơ (`profiles`) được tạo ở bước 3, kể cả khi bỏ qua cả ba trường tùy chọn. | DB-M02 DD-M02-02, R-M02-01 | S3. |
| A-03 | Avatar gửi cùng `PUT /me/setup` dạng multipart. Kiểm trước, tải lên Cloudinary trước giao dịch, xóa ảnh khi rollback. | Quyết định C4 đã xác nhận. SC E36–E37. | S3. |
| A-04 | Độ dài tính theo "ký tự" của FR: code point sau chuẩn hóa NFC cho mật khẩu và display_name, grapheme cho bio. | FR-M01 §2.1 "Ký tự", BR-M02-33 | S3, bước 1 email. |
| A-05 | Giá trị điền sẵn display_name (Google) chỉ giữ ở client, trong `sessionStorage["ishare.setupPrefill"]`. Không ghi vào `users` trước bước 3. | FR-M01-04.02, FR-M01-03.01 | S3 biến thể Google. |

| Ca kiểm tra (SC) | Input | HTTP và mã | Dữ liệu lưu và UI |
|---|---|---|---|
| SC-M01-001 M7–M8 | username `An_12A1`, display_name `"  Minh An  "`, bỏ qua tùy chọn | 200 | `users.username = An_12A1`, `display_name = Minh An`, `verification_level = SETUP_COMPLETED`. Một dòng `profiles` với ba trường `null`. Điều hướng `/`. |
| E27.7–E27.8 | Thêm bio `"  Thích Toán 📐  "`, GRADE_12, `an.png` 1 MB | 200 | `profiles.bio = "Thích Toán 📐"`, `grade_level = GRADE_12`, `avatar` là URL Cloudinary. |
| E11, E22 | username hoặc display_name rỗng | 400 `VALIDATION_FAILED` | Không ghi, không tải ảnh. Lỗi dưới ô. Mức vẫn EMAIL_VERIFIED. |
| E12, E23 | `ab`, `a`×21, `an.hoc` | 400 `VALIDATION_FAILED` (username) | Như trên. |
| E13, E24 | `an_12a1` đã có, hoặc `Cuong` khi `cuong` thuộc tài khoản DELETED | 409 `USERNAME_TAKEN` | Rollback. Ảnh đã tải bị xóa. |
| E14, E15, E25, E26 | `"   "`, `A`×51, `An 😊` | 400 `VALIDATION_FAILED` (displayName) | Không ghi. |
| E34, E35, E36 | bio `A`×156, Lớp/Khối 9, `an.gif` | 400 `VALIDATION_FAILED` (bio, gradeLevel, avatar) | Không ghi. Người dùng bỏ trường lỗi rồi gửi lại thì 200. |
| E37 | `an.png` 6 MB | 413 `PAYLOAD_TOO_LARGE` (`maxBytes = 5242880`) | Client chặn trước bằng `checkUpload`. Server vẫn kiểm. |
| E33 | Không có Authorization | 401 `UNAUTHENTICATED` | AppGate xóa phiên, về `/login`. |
| FR-M01-03.08 *(cần kiểm khi triển khai, nguồn: detail §1.4.2)* | Tài khoản NONE gọi `PUT /me/setup` | 403 `ONBOARDING_REQUIRED`, `step=VERIFY_EMAIL` | AppGate điều hướng `/register/verify`. |
| Đua ghi *(chỉ triển khai)* | Hai tài khoản gửi `An_12A1` cùng lúc | Một 200, một 409 | Unique index `lower(username)` bảo đảm. |
