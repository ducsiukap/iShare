<!-- [Vietnamese Doc] Chi tiết dùng chung cho tính năng M01 — Đăng ký tài khoản. -->

# M01-00 — Đăng ký tài khoản — chi tiết dùng chung

Tài liệu này gom danh sách luồng đã xác nhận, baseline nguồn, các giai đoạn dùng chung và các biểu đồ chuẩn hóa của tính năng **M01 — Đăng ký tài khoản** để hai biến thể (`M01_email-registration` và `M01_google-registration`) tham chiếu trực tiếp mà không nhân bản định nghĩa.

## Danh sách luồng đã xác nhận

| Luồng | Tác nhân, điểm vào và kết quả | Khác biệt thiết kế | Phạm vi SC/US | Tài liệu chi tiết và báo cáo |
|---|---|---|---|---|
| `M01_email-registration` | Guest (`ACT-001`) vào `/register` (`SCR-M01-01`), tạo tài khoản email (`NONE`), xác minh magic link tại `/register/verify` hoặc `/verify-email?token=` (`SCR-M01-02`, nâng lên `EMAIL_VERIFIED` và mở phiên), rồi chuyển ngữ cảnh `ACT-002` hoàn tất thiết lập hồ sơ tại `/register/setup` (`SCR-M01-03`) → tài khoản `ACTIVE/USER/SETUP_COMPLETED`. | Đi qua 3 bước có màn hình chờ xác minh email (`SCR-M01-02`), phát và xoay vòng `MagicLink` (SHA-256, hạn 1 giờ, giới hạn gửi lại 60 giây đếm từ `magic_links.sent_at`), gửi trực tiếp qua `SmtpMailGateway` sau commit; mọi ghi thuộc `user` (`AuthController`, `MeController`), không qua `workflow`. | `SC-M01-001` (`M1–M8`, `E1–E15`, `E27–E44`); `UC-M01-020`, `UC-M01-001`, `UC-M01-002`, `UC-M01-016`, `UC-M01-003`, `UC-M01-013` | [Phân tích & thiết kế tĩnh](../M01_email-registration/analysis-design.md) · [Chi tiết](../M01_email-registration/detail.md) · [Báo cáo](../M01_email-registration/report.md) |
| `M01_google-registration` | Guest (`ACT-001`) bấm nút Google tại `/register` (`SCR-M01-01`) hoặc `/login` (`SCR-M01-04`), lấy Google ID token (`ACT-004`), xác nhận chính sách hai pha (`SIGNUP_CONSENT_REQUIRED` → `GoogleSignupConsentDialog`) để tạo tài khoản Google (`EMAIL_VERIFIED` + mở phiên, không mật khẩu), rồi hoàn tất bước 3 (`SCR-M01-03`) → `ACTIVE/USER/SETUP_COMPLETED`. Bao gồm nhánh tự liên kết khi email Google trùng tài khoản email sẵn có (`NONE → EMAIL_VERIFIED` hoặc `SETUP_COMPLETED`). | Bỏ qua `MagicLink` và `SCR-M01-02`; xác thực ID token qua `GoogleIdTokenVerifier`; điều phối qua `AccountWorkflowController`/`AccountWorkflowService` vì nhánh tự liên kết phải ghi chéo `Notification` (`GOOGLE_LINKED`) và `NotificationEmail` (`EmailQueueService`, tầng 7) trong cùng giao dịch rồi đẩy SSE sau commit. | `SC-M01-001` (`E16–E26`), `SC-M01-007` (`E68–E79`); `UC-M01-020`, `UC-M01-004`, `UC-M01-015`, `UC-M01-017`, `UC-M01-003`, `UC-M01-013` | [Phân tích & thiết kế tĩnh](../M01_google-registration/analysis-design.md) · [Chi tiết](../M01_google-registration/detail.md) · [Báo cáo](../M01_google-registration/report.md) |

## Nguồn và trạng thái phê duyệt

| Tài liệu | Phiên bản | Ngày | Trạng thái nguồn | Vai trò trong thiết kế M01 |
|---|---|---|---|---|
| `docs/specs/fr/FR-M01.md` | 1.10 | 2026-10-24 | Đã chốt | Luật nghiệp vụ đăng ký email, xác minh email, bước 3, Google, chính sách, cổng đăng nhập, bảo trì/tạm dừng (`FR-M01-01..05`, `FR-M01-15`, `BR-M01-01..11`, `BR-M01-33`, `BR-M01-35`, `BR-M01-37..38`, `BR-M01-42..46`) |
| `docs/specs/fr/FR-M02.md` | 1.6 | 2026-10-24 | Đã chốt | Quy tắc các trường tùy chọn bước 3: `bio` (≤155 ký tự sau trim, mỗi emoji/xuống dòng là 1 ký tự), `gradeLevel` (`10/11/12` hoặc trống), `avatar` (JPEG/PNG/WebP ≤5 MB, lưu gốc, cắt tròn) |
| `docs/specs/us/US-M01.md` | — (skill 2.3) | 2026-11-24 | Chờ duyệt | Hợp đồng `UC-M01-020`, `UC-M01-001..004`, `UC-M01-013`, `UC-M01-015..018` |
| `docs/specs/scenarios/M01/SC-M01.md` | — (skill 1.5) | 2026-11-29 | Đang soạn | Hành vi chi tiết, bộ dữ liệu giả lập, nhánh ngoại lệ `SC-M01-001`, `SC-M01-007`, 8 GAP nguồn (`GAP-SC-M01-001..008`) |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | 0.5 | 2026-12-05 | Bản thiết kế v0.5 — chờ duyệt triển khai | Kiến trúc 4 layer, phân tầng `common`/`user`/`notification`/`workflow`, `RequestGateFilter`/`AccountGate`, mã lỗi tối giản §6.5, DB rate limit §6.10, `SmtpMailGateway`, `CloudinaryFileStorage`, cấu trúc FE §7 |
| `.agents/.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md` | — | 2026-12-05 | Danh sách thay đổi chờ áp | Ràng buộc duy nhất `lower(username)` ở `DB-M01`, `GoogleSignupConsentDialog` ở `SCR-M01-01/04`, chỉ mục DB-backed rate limit |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-M01.md` & `CD-M02.md` | 1.0 (frontmatter; bảng đầu ghi 0.1) | 2026-11-20 | Đã chốt (bảng đầu cần đồng bộ) | Lớp thực thể `User`, `MagicLink`, `LoginSession`, `PolicyVersion`, `PolicyConsent`, `Profile` và mã quan hệ `R-M01-01/03/04/05/09`, `R-M02-01` |
| `.agents/.claude/system_analysis/output/data-model/db/DB-M01.md` & `DB-M02.md` | 1.0 | 2026-11-22 | Đã chốt | Lược đồ bảng `users`, `magic_links`, `login_sessions`, `policy_versions`, `policy_consents`, `profiles` |
| `docs/specs/design/screen-inventory.md` (`1.1`), `handoff/routes.md` (`1.1`), `handoff/UI-KIT.md` (`1.2`), `DESIGN.md` (`1.3`) & artboard `SCR-M01-01..04` | 1.1–1.3 | 2026-12-05 | Đã chốt | Baseline UI hiện hành: màn hình, trạng thái artboard, component `is-*`, nhãn và thông báo hiển thị |
| `source/frontend/src/shared/api.ts`, `shared/auth.ts`, `app/AppGate.tsx`, `features/user/routes.tsx` | Skeleton hiện hành | 2026-12-05 | Đang phát triển | Hợp đồng FE: `apiFetch`, `ApiError`, `onGlobalError`, `refreshOnce`, `loginWithGoogle`, `updateSessionUser`, `AppGate` |

---

## Hợp đồng và giai đoạn dùng chung

### Cổng bảo mật, phiên và cấu hình công khai dùng chung

1. **Tải cấu hình công khai và chính sách hiện hành:** Khi vào `/register` (`SCR-M01-01`), trang gọi `GET /api/v1/config/public` (`PublicConfigController → FeatureSwitchService.snapshot()`) để biết trạng thái `REGISTRATION_PAUSED` và `MAINTENANCE_MODE`, đồng thời gọi `GET /api/v1/policies/current` (`PolicyController → PolicyService.current()`) để lấy `policyVersionId` của phiên bản chính sách hiện hành gắn vào yêu cầu đăng ký (`FR-M01-01.14`, `FR-M01-04.13`).
2. **Bộ lọc `RequestGateFilter` và `AccountGate` (`ARCH-001` §5.7.3):**
   - Với **request ẩn danh** tạo tài khoản (`POST /api/v1/auth/register`), nếu `FeatureSwitchService.isOn(MAINTENANCE_MODE)` bật → `RequestGateFilter` chặn ngay bằng `503 MAINTENANCE` (không gọi controller, không ghi DB — `FR-M01-01.12`). Với `POST /api/v1/auth/google`, vì cùng endpoint phục vụ cả đăng nhập của tài khoản `ADMIN` khi bảo trì (`FR-M01-05.19`), request đi qua filter và được `AuthService` kiểm `MAINTENANCE_MODE` sau khi xác thực ID token (email mới hoặc tài khoản khác `ADMIN` → `503 MAINTENANCE`, không ghi DB).
   - Với **request có JWT** (như `PUT /api/v1/me/setup`, `GET /api/v1/me`), `RequestGateFilter` kiểm theo thứ tự: (1) `MAINTENANCE_MODE` (chặn mọi vai trò ≠ `ADMIN` → `503 MAINTENANCE`); (2) `AccountGateImpl.check(userId, sessionId, path)` kiểm phiên `sid` trong `login_sessions` còn hiệu lực chưa bị thu hồi/hết hạn (nếu không → `401 UNAUTHENTICATED`), đọc vai trò DB hiện hành thay vào `SecurityContext`, kiểm trạng thái tài khoản (`BANNED` → `403 ACCOUNT_BANNED`, `DEACTIVATED`/`DELETED` → `401 UNAUTHENTICATED`); (3) kiểm tiến độ đăng ký: nếu `verificationLevel == NONE` hoặc `EMAIL_VERIFIED` thì trả `ONBOARDING_REQUIRED` kèm `step: "VERIFY_EMAIL" | "SETUP"` cho mọi đường dẫn ngoài allowlist (`GET /me`, `PUT /me/setup`, `POST /auth/register/resend`, `POST /auth/verify-email`, `POST /auth/logout` — `ARCH-001` §5.7.3).
3. **Tự động làm mới access token (`401 TOKEN_EXPIRED`):** `apiFetch` (`source/frontend/src/shared/api.ts`) khi gặp `401` có `code === "TOKEN_EXPIRED"` tự gọi `refreshOnce()` (`POST /api/v1/auth/refresh`, bọc trong `navigator.locks.request("ishare-refresh", ...)`) một lần rồi gửi lại request gốc; nếu refresh thất bại mới phát `UNAUTHENTICATED` cho `AppGate`.
4. **Quy tắc xử lý lỗi tại màn hình trước `AppGate` (`ARCH-001` §6.5 Q5):** Màn hình đăng ký tự xử lý các mã nghiệp vụ cục bộ (`VALIDATION_FAILED`, `EMAIL_TAKEN`, `USERNAME_TAKEN`, `MAGIC_LINK_EXPIRED`, `MAGIC_LINK_USED`, `SIGNUP_CONSENT_REQUIRED`, `PAYLOAD_TOO_LARGE`, `FILE_TYPE_NOT_ALLOWED`, `FILE_TOO_LARGE`, `REGISTRATION_PAUSED`, `RATE_LIMITED` ở nút gửi lại email); `AppGate` chỉ can thiệp mã toàn hệ thống (`MAINTENANCE`, `ACCOUNT_BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`, `UNAUTHENTICATED`).

---

### Giai đoạn dùng chung S1 — Đọc trang Privacy Policy/ToS từ điểm đồng ý (`SCR-M01-09`)

Giai đoạn này dùng chung tại bước 1 đăng ký email (`SC-M01-001/E7`) và trong `GoogleSignupConsentDialog` (`SC-M01-001/E21`). Việc đọc chỉ hiển thị phiên bản chính sách hiện hành, **không** tự ghi `PolicyConsent` (`FR-M01-15.01..09`, `BR-M01-42..46`).

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control đầu vào / đầu ra / gửi | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `SC-M01-001/E7.1–E7.3`, `E21.5–E21.7`: Guest bấm liên kết chính sách tại điểm đồng ý, đọc đủ mục/4 nhóm dữ liệu, rồi quay lại điểm đồng ý mà chưa tự đăng ký | `SCR-M01-09` (`PolicyPage`, `/policy`) mở trong tab mới hoặc điều hướng quay lại | `sub`: liên kết đọc chính sách; `out`: số phiên bản chính sách, nội dung các mục `BR-M01-42`/`BR-M01-43`, mục lục `TableOfContents` | `A10 — readCurrentPolicy()` · đầu vào: không · kết quả: `PolicyVersion` hiện hành (phiên bản có `releasedAt` muộn nhất) · chủ sở hữu: `PolicyVersion` (thực thể trả về trực tiếp) |

| Control và trạng thái bàn giao FE | Component và sự kiện | Dữ liệu hiển thị và trạng thái ẩn | Request hoặc hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| Liên kết đọc chính sách tại `SCR-M01-01` hoặc `GoogleSignupConsentDialog` → `SCR-M01-09` (`default`, `long`) | `Link` (`href="/policy"`, `target="_blank" rel="noopener noreferrer"` khuyến nghị để giữ nguyên trạng thái form / `pendingIdToken` của tab đăng ký — `(đề xuất thiết kế)`); trang `PolicyPage` dùng `TableOfContents` + nội dung chính sách | Hiển thị: `version: string`, `releasedAt: string`, `content: string` (từ `useCurrentPolicy()`). Ẩn: không có trạng thái ghi; `queryKey = ["user", "policy", "current"]` | `GET /api/v1/policies/current` qua `user/api.ts#getCurrentPolicy` (`apiFetch`) | `200 PolicyVersionResponse` → hiển thị phiên bản và nội dung; lỗi mạng/5xx → `ErrorState` với nút thử lại |

| Thao tác | Package, lớp và phương thức cài đặt | Đầu vào và đầu ra có kiểu | Truy vấn repository, thao tác thực thể và trường bị ảnh hưởng | Giao dịch và hành vi lỗi |
|---|---|---|---|---|
| `A10` | `vn.ishare.user.controller.PolicyController#current()` → `vn.ishare.user.service.impl.PolicyServiceImpl#current()` | Đầu vào: không · Đầu ra: `PolicyVersionResponse(long id, String version, String content, Instant releasedAt)` | `PolicyVersionRepository.findTopByOrderByReleasedAtDesc()` → trả về `Optional<PolicyVersion>` (hydration ngầm của JPA); chỉ đọc, không ghi trường nào | `@Transactional(readOnly = true)`; nếu bảng chưa seed phiên bản nào → ném `BusinessException(NOT_FOUND)` (`404`, lỗi vận hành hạ tầng) |

---

### Giai đoạn dùng chung S2 — Thiết lập tài khoản bước 3 (`SCR-M01-03`)

Giai đoạn này dùng chung cho **cả hai biến thể** ngay sau khi tài khoản đạt `ACTIVE / EMAIL_VERIFIED` và có phiên đăng nhập hợp lệ: sau `POST /api/v1/auth/verify-email` của biến thể email (`SC-M01-001/M7–M8`, `E11–E15`, `E27–E38`, `E42–E44`) và sau `POST /api/v1/auth/google` tạo mới hoặc tự liên kết tài khoản `NONE` của biến thể Google (`SC-M01-001/E16.7–E16.8`, `E21–E26`, `SC-M01-007/E68`, `E73–E79`). Công tắc `REGISTRATION_PAUSED` **không** chặn giai đoạn này (`FR-M01-01.09`, `BR-M01-33`).

#### Truy vết phân tích (SC → Màn hình → Control → Thao tác)

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control đầu vào / đầu ra / gửi | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `SC-M01-001/M6→M7`, `E16.6→E16.7`, `FR-M01-03.08/09`, `FR-M01-04.02`: Mở bước 3 có phiên; kiểm mức xác minh (`NONE` đẩy về bước 2; `SETUP_COMPLETED` đẩy về `/`), nạp sẵn `display_name` (từ tên Google nếu đăng ký Google) | `SCR-M01-03` (`AccountSetupPage`, `/register/setup`) | `out`: `StepIndicator` (bước 3 hiện tại), `AvatarUpload` (chữ cái đầu mặc định từ tên hiển thị), giá trị nạp sẵn ô `Tên hiển thị` | `A11 — loadOnboardingProfile()` · đầu vào: `currentUserId` (từ phiên) · kết quả: `{ status, verificationLevel, displayName, email }` · chủ sở hữu: `User` (trả về trạng thái tiến độ và tên gợi ý của chính tài khoản) |
| `SC-M01-001/M7–M8`, `E11–E15`, `E22–E37`: Nhập `username` (bắt buộc), `display_name` (bắt buộc), tùy chọn `bio`, `gradeLevel`, `avatar`; bấm `Hoàn tất` → lưu `User` + `Profile`, nâng `EMAIL_VERIFIED → SETUP_COMPLETED` | `SCR-M01-03` (`AccountSetupPage`) | `in`: `AvatarUpload` (`avatarFile`, nút `Chọn ảnh` / `Gỡ ảnh`), `TextField` (`username`), `TextField` (`displayName`), `TextArea` (`bio` kèm bộ đếm `N/155 ký tự`), `Select` (`gradeLevel`: `Không chọn`/`Lớp 10`/`Lớp 11`/`Lớp 12`); `out`: lỗi cạnh từng ô (`aria-invalid`, `is-field__error`), `InlineAlert` lỗi chung; `sub`: `Button` (`Hoàn tất`) | `A12 — completeAccountSetup(userId, username, displayName, bio, gradeLevel, avatarFile)` · đầu vào: `userId` từ phiên + dữ liệu biểu mẫu · kết quả: `User` cập nhật `username`, `displayName`, `verificationLevel = SETUP_COMPLETED`; `Profile` tạo mới với `bio`, `gradeLevel`, `avatar` (URL Cloudinary hoặc `null`) · chủ sở hữu: Use case `AccountService` (điều phối xuyên hai thực thể `User` và `Profile` + tải ảnh ngoài DB; bất biến chuyển mức thuộc `User`, bất biến hồ sơ thuộc `Profile`) |

#### Truy vết thiết kế FE (`SCR-M01-03`)

> **Đối chiếu artboard `SCR-M01-03--default/validation` với FR/UI-KIT:** Artboard mẫu minh họa `Lớp 11` đang chọn sẵn và chưa vẽ nút `Gỡ ảnh`. Khi chạy thật: (1) `gradeLevel` khởi tạo là `null` (`"Không chọn"`) theo `FR-M01-03.02`, `FR-M02-03.07`; (2) khi người dùng đã chọn tệp ảnh trong `AvatarUpload`, hiển thị thêm nút `Gỡ ảnh` theo đặc tả `UI-KIT.md` §4.4 để cho phép bỏ ảnh lỗi hoặc bỏ qua ảnh tùy chọn (`SC-M01-001/E36.9`, `E37.9`).

| Control và trạng thái bàn giao FE | Component và sự kiện | Dữ liệu hiển thị và trạng thái ẩn | Request hoặc hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| Vào `/register/setup` (`default`) | `AccountSetupPage` (`useEffect` / `useMe()`) | Hiển thị: `StepIndicator(steps=["1. Tài khoản", "2. Xác minh email", "3. Hồ sơ"], current=2)`. Ẩn: `meQuery` (`GET /me`), `session` từ `useSession()` | Nếu chưa có phiên → `RequireAuth` chuyển `/login?next=/register/setup` (`FR-M01-03.09`). Nếu `verificationLevel === "NONE"` → chuyển `/register/verify` (`FR-M01-03.08`). Nếu `SETUP_COMPLETED` → chuyển `/`. Khởi tạo `displayName = me.displayName ?? ""` (nạp sẵn tên Google theo `FR-M01-04.02`) | Hiển thị biểu mẫu bước 3 ở trạng thái `default` |
| Chọn / gỡ ảnh đại diện (`default`, `validation` đề xuất cho lỗi tệp) | `AvatarUpload` (`onChange(file \| null)`) | Hiển thị: xem trước tròn (`avatarPreviewUrl`) hoặc chữ cái đầu của `displayName`, gợi ý `"JPEG, PNG hoặc WebP, tối đa 5 MB"`, lỗi `fieldErrors.avatar`. Ẩn: `avatarFile: File \| null`, `avatarPreviewUrl: string \| null` (thu hồi bằng `URL.revokeObjectURL` khi đổi/unmount) | Gọi `checkUpload(file, ["image"])` (`shared/api.ts`) kiểm trước `image/jpeg`, `image/png`, `image/webp` và `≤ 5 MB` (không nhận GIF — `FR-M02-04.03/04`) | Hợp lệ: cập nhật `avatarFile` và xem trước tròn; lỗi: gán `fieldErrors.avatar`, không lưu tệp lỗi |
| Nhập `Username`, `Tên hiển thị`, `Giới thiệu`, `Lớp/Khối` | `TextField` (`username`, `displayName`), `TextArea` (`bio`), `Select` (`gradeLevel`) | Hiển thị: giá trị từng ô, gợi ý định dạng, bộ đếm `bioGraphemeCount/155 ký tự` (tính bằng `Intl.Segmenter` trên chuỗi đã trim để khớp quy tắc mỗi emoji và mỗi xuống dòng là 1 ký tự — `FR-M02-03.11/13`), lỗi từng ô. Ẩn: `username: string`, `displayName: string`, `bio: string`, `gradeLevel: GradeLevel \| null` (mặc định `null`), `fieldErrors: Record<string, string>` | Cập nhật state cục bộ, xóa lỗi cũ của đúng trường đang sửa | Giữ nguyên dữ liệu đã nhập khi có lỗi (`UI-KIT` QF-08) |
| Bấm `Hoàn tất` (`default` → busy → `/` hoặc `validation`) | `Button(variant="primary", busy=isPending)` (`onClick` / form `onSubmit`) | Ẩn: `submitMutation = useCompleteSetupMutation()`, `isPending: boolean`, `generalError: string \| null` | Kiểm nhanh phía client (thiếu `username`/`displayName`, sai mẫu, `bio > 155`), dựng `FormData` gồm JSON part `data` (`{ username, displayName, bio, gradeLevel }`) + optional file part `avatar`, gọi `PUT /api/v1/me/setup` qua `apiFetch` | `200 MeProfileResponse`: gọi `updateSessionUser({ username, displayName, avatarUrl }, null)` (`shared/auth.ts`), chuyển `/` (`SCR-M14-01`). `400 VALIDATION_FAILED`: gán `errors[]` vào `fieldErrors`. `409 USERNAME_TAKEN`: gán `fieldErrors.username`. `413 PAYLOAD_TOO_LARGE`: gán `fieldErrors.avatar`. `401 TOKEN_EXPIRED`: `apiFetch` tự refresh 1 lần rồi gửi lại. `403 ONBOARDING_REQUIRED (step="VERIFY_EMAIL")`: `AppGate` chuyển `/register/verify`. `503 MAINTENANCE`: `AppGate` hiện `MaintenancePage` |

#### Truy vết thiết kế BE (`PUT /api/v1/me/setup` và `GET /api/v1/me`)

| Thao tác | Package, lớp và phương thức cài đặt | Đầu vào và đầu ra có kiểu | Truy vấn repository, thao tác thực thể và trường bị ảnh hưởng | Giao dịch và hành vi lỗi |
|---|---|---|---|---|
| `A11` | `vn.ishare.user.controller.MeController#me()` → `vn.ishare.user.service.impl.AccountServiceImpl#getCurrentAccount(long userId)` | Đầu vào: `userId` từ `CurrentUser.require().id()` · Đầu ra: `MeResponse(long id, String email, String username, String displayName, String avatarUrl, UserRole role, AccountStatus status, VerificationLevel verificationLevel, boolean isGoogleAccount)` | `UserRepository.findById(userId)`, `ProfileRepository.findByUserId(userId)` (hydration ngầm của JPA); chỉ đọc | `@Transactional(readOnly = true)`; cho phép đi qua cổng ở mọi `GateDecision` (allowlist §5.7.3) |
| `A12` | `vn.ishare.user.controller.MeController#completeSetup(SetupRequest data, MultipartFile avatar)` → `vn.ishare.user.service.impl.AccountServiceImpl#completeSetup(long userId, SetupCommand cmd, MultipartFile avatar)` | Đầu vào: `userId: long`, `cmd: SetupCommand(String username, String displayName, String bio, GradeLevel gradeLevel)`, `avatar: MultipartFile` (nullable) · Đầu ra: `SetupResult(long userId, String username, String displayName, String avatarUrl, String bio, GradeLevel gradeLevel, VerificationLevel verificationLevel)` | 1. Ngoài giao dịch DB: kiểm định danh (`username` 3–20 `[A-Za-z0-9_]`, `displayName` trim 1–50 tập ký tự `BR-M01-06`, `bio` trim ≤155 grapheme, `gradeLevel` thuộc `GradeLevel` hoặc null), kiểm `UserRepository.existsByUsernameLower(username.toLowerCase(Locale.ROOT))`; nếu có `avatar` thì gọi `CloudinaryFileStorage.store(avatar, UploadPolicy.AVATAR, "avatars")` → `StoredFile`.<br>2. Trong `TransactionTemplate`: đọc `User` bằng `UserRepository.findById(userId)` (managed entity), kiểm `status == ACTIVE` và `verificationLevel == EMAIL_VERIFIED`; gọi `user.completeSetup(username, trimmedDisplayName)` (gán `username`, `displayName`, `verificationLevel = SETUP_COMPLETED`); tạo `Profile.create(user, storedUrl, normalizedBio, gradeLevel)` và `ProfileRepository.save(profile)` (hoặc cập nhật nếu đã tồn tại); flush dirty-checking của `User` + INSERT `profiles` khi commit; gọi `AccountGateImpl.evict(userId)` sau commit. | **Không** giữ giao dịch DB khi upload Cloudinary. Nếu bước 2 ném `DataIntegrityViolationException` (đua tranh `lower(username)` song song) hoặc lỗi trạng thái → rollback DB, gọi `CloudinaryFileStorage.delete(storedFile.publicId())` (best-effort compensating cleanup) để không bỏ lại ảnh mồ côi, rồi ném `409 USERNAME_TAKEN` hoặc `403 ONBOARDING_REQUIRED (step="VERIFY_EMAIL")` / `409 CONFLICT`. `400 VALIDATION_FAILED` (kèm `errors[]`) hoặc `413 PAYLOAD_TOO_LARGE` trả về trước khi mở giao dịch DB (no-write rejection). |

#### Bảng thực thi theo thứ tự lời gọi — Giai đoạn S2 (`PUT /api/v1/me/setup`)

| Thứ tự và chủ sở hữu | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| 1. `AccountSetupPage` | `handleSubmit()` đọc state `username`, `displayName`, `bio`, `gradeLevel`, `avatarFile`; gọi `completeSetup(input, avatarFile)` (`user/api.ts`) | Nếu thiếu `username`/`displayName` hoặc sai mẫu client-side → gán `fieldErrors`, dừng không gọi HTTP; nếu có `avatarFile` đã qua `checkUpload`, đóng gói `FormData("data", JSON)` + `FormData("avatar", avatarFile)` | Gọi `apiFetch<SetupResponse>("/me/setup", { method: "PUT", body: form })` |
| 2. `shared/api.ts` | `apiFetch` gắn `Authorization: Bearer <accessToken>` và gửi `PUT /api/v1/me/setup` tới `Server` | Nếu server trả `401 TOKEN_EXPIRED` → gọi `refreshOnce()` (`POST /api/v1/auth/refresh` trong `navigator.locks("ishare-refresh")`) một lần rồi gửi lại `PUT /api/v1/me/setup` | Nhận JSON `200` hoặc ném `ApiError` |
| 3. `RequestGateFilter` | Đọc `FeatureSwitchService.isOn(MAINTENANCE_MODE)` và gọi `AccountGateImpl.check(userId, sessionId, "/api/v1/me/setup")` | `MAINTENANCE_MODE=ON` và `role != ADMIN` → `ProblemWriter.write(503, MAINTENANCE)`. Phiên `sid` đã thu hồi/hết hạn → `401 UNAUTHENTICATED`. Tài khoản `BANNED` → `403 ACCOUNT_BANNED`. Tài khoản `NONE` hoặc `EMAIL_VERIFIED` nằm trong allowlist của `PUT /me/setup` → cho đi tiếp vào controller (để service kiểm chính xác bước `NONE` vs `EMAIL_VERIFIED`) | Chuyển request tới `MeController` hoặc trả lỗi từ filter (không ghi DB) |
| 4. `MeController` | `completeSetup(@RequestPart("data") @Valid SetupRequest req, @RequestPart(value="avatar", required=false) MultipartFile avatar)` đọc `CurrentUser.require().id()` và gọi `accountService.completeSetup(userId, cmd, avatar)` | `@Valid` kiểm cơ bản; mọi ngoại lệ thoát ra khỏi controller được `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ sang RFC 9457 `ProblemDetail` | Chờ `SetupResult` |
| 5. `AccountServiceImpl` (ngoài TX) | Kiểm toàn bộ quy tắc nhập liệu: `username` (`^[A-Za-z0-9_]{3,20}$`), `displayName` trim (`1..50` ký tự, regex `BR-M01-06`), `bio` trim (đếm grapheme `≤155`, toàn khoảng trắng → `null`), `UserRepository.existsByUsernameLower(username.toLowerCase(Locale.ROOT))` | Nếu có lỗi trường → thu thập `List<FieldError>`, ném `BusinessException(VALIDATION_FAILED)` (`400`, no-write). Nếu trùng username (kể cả tài khoản `DELETED`) → ném `BusinessException(USERNAME_TAKEN)` (`409`, no-write) | Tiếp tục bước 6 nếu hợp lệ |
| 6. `AccountServiceImpl` → `CloudinaryFileStorage` (ngoài TX) | Nếu `avatar != null && !avatar.isEmpty()`, gọi `fileStorage.store(avatar, UploadPolicy.AVATAR, "avatars")` (`IMAGE_TYPES`, `maxBytes = 5 MB`) | Sai MIME/magic bytes (kể cả GIF động) → `400 VALIDATION_FAILED` (`field: "avatar"`). Quá `5 MB` → `413 PAYLOAD_TOO_LARGE` (`maxBytes: 5242880`). Không mở TX DB khi chờ Cloudinary | Trả `StoredFile(url, publicId, ...)` |
| 7. `AccountServiceImpl` (`TransactionTemplate`) | `userRepository.findById(userId)` (ORM hydration ngầm thành managed `User`), kiểm `user.getStatus()` và `user.getVerificationLevel()` | Nếu `status != ACTIVE` → ném `403 FORBIDDEN`. Nếu `verificationLevel == NONE` → ném `BusinessException(ONBOARDING_REQUIRED).with("step", "VERIFY_EMAIL")` (`403`). Nếu `verificationLevel == SETUP_COMPLETED` → ném `409 CONFLICT` | Đủ điều kiện `ACTIVE + EMAIL_VERIFIED` |
| 8. `AccountServiceImpl` → `User` & `ProfileRepository` (trong TX) | Gọi `user.completeSetup(cmd.username(), trimmedDisplayName)`; tạo `Profile.create(user, avatarUrl, normalizedBio, cmd.gradeLevel())`; gọi `profileRepository.save(profile)` | `user` đổi `username` (giữ nguyên hoa/thường), `displayName`, `verificationLevel = SETUP_COMPLETED` (dirty-checking flush tự động lúc commit). `profileRepository.save` ghi dòng `profiles(user_id, avatar, bio, grade_level)` | Commit giao dịch DB (`users` UPDATE + `profiles` INSERT cùng nguyên tử) |
| 9. **Ca lỗi cụ thể sau bước 6/8 (đua tranh `USERNAME_TAKEN`)** | Hai request đồng thời chọn `"An_12A1"` và `"an_12a1"`: bước 5 cả hai đều qua, bước 8 giao dịch thứ hai gặp vi phạm chỉ mục duy nhất `lower(username)` → `DataIntegrityViolationException` | Spring rollback toàn bộ TX (`users` giữ `EMAIL_VERIFIED`, chưa tạo `profiles`). Khối `catch` gọi `fileStorage.delete(storedFile.publicId())` (best-effort) rồi ném `BusinessException(USERNAME_TAKEN)` | `ApiExceptionHandler` trả `409 USERNAME_TAKEN`; FE giữ nguyên các ô đã nhập, báo lỗi dưới ô `Username`, tài khoản vẫn ở `EMAIL_VERIFIED` |
| 10. `AccountServiceImpl` (sau commit) → `MeController` → `AccountSetupPage` | Gọi `accountGate.evict(userId)` xóa cache cổng chặn; trả `SetupResult` → `MeController` ánh xạ `200 OK SetupResponse` | FE gọi `updateSessionUser({ username, displayName, avatarUrl }, null)` (`shared/auth.ts`), xóa cache `["user", "me"]`, điều hướng `/` (`SCR-M14-01`). **Mất kết nối sau commit:** DB đã chuyển `SETUP_COMPLETED`, FE báo lỗi mạng tại `AccountSetupPage`; khi người dùng tải lại trang hoặc bấm lại, `GET /me` trả `SETUP_COMPLETED` và tự đưa về `/` | Hoàn tất hành trình đăng ký (`ACTIVE / USER / SETUP_COMPLETED`) |

### GAP dùng chung và phụ thuộc DB/CD chờ cập nhật

| Mã / hạng mục | Nguồn | Trạng thái và xử lý thiết kế |
|---|---|---|
| `GAP-SC-M01-002` | `SC-M01.md` §GAP, `FR-M01-02.02`, `FR-M01-03.09` | **Đang mở ở nguồn nghiệp vụ; xử lý theo `ARCH-001` v0.5 §8.1:** bước 1 đăng ký email chưa mở phiên; mở magic link xác minh (`POST /auth/verify-email`) mới nâng `NONE → EMAIL_VERIFIED` và mở phiên (`accessToken` + cookie `ISHARE_RT`) để đi thẳng sang bước 3 (`PUT /me/setup`). Người dùng quay lại bằng `/login` khi còn `NONE`/`EMAIL_VERIFIED` cũng nhận phiên giới hạn theo allowlist `ONBOARDING_REQUIRED`. |
| `TBD-M01-01 / OPEN-008` | `FR-M01` Phụ lục B.2, `SC-M01.md` §8 | Nội dung pháp lý chi tiết và email liên hệ trên `SCR-M01-09` được hoãn ở nguồn; thiết kế chỉ phụ thuộc thực thể `PolicyVersion(id, version, content, releasedAt)` do Flyway seed. |
| Phụ thuộc DB #1 (chờ cập nhật `DB-M01`) | `downstream-changes.md` §1.3, `BR-M01-05` | Cần bổ sung chỉ mục duy nhất chức năng `CREATE UNIQUE INDEX uq_users_username_lower ON users (lower(username)) WHERE username IS NOT NULL` vào `DB-M01`/`DB-SYS` và migration Flyway để chặn đua tranh username không phân biệt hoa/thường (kể cả tài khoản `DELETED`). |
| Phụ thuộc DB #2 (chờ cập nhật `DB-M01` / Migration chỉ mục) | `ARCH-001` §5.21, §6.10 | Cần bổ sung chỉ mục `magic_links(user_id, purpose, sent_at DESC)` (cho rate limit 60 giây và tìm link mới nhất), `UNIQUE INDEX` trên `magic_links(token)` (bản băm SHA-256), và khuyến nghị `CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email)) WHERE email IS NOT NULL` (`(đề xuất thiết kế)`). |
| Phụ thuộc CD #1 | `CD-M01.md`, `CD-M02.md` | Bảng metadata đầu tài liệu ghi `"Bản nháp / 0.1"` lệch frontmatter `1.0 / Đã chốt` (`downstream-changes.md` §2); không ảnh hưởng cấu trúc thực thể. |

---

## Biểu đồ phân tích dùng chung

Biểu đồ lớp phân tích chuẩn hóa dưới đây bao phủ toàn bộ lớp biên, thao tác và thực thể của hai biến thể đăng ký (`M01_email-registration` và `M01_google-registration`), giữ đúng bội số và mã quan hệ của `CD-M01`/`CD-M02` (không pha tên framework hay kiểu triển khai).

```mermaid
classDiagram
    class RegisterScreen {
        <<boundary>>
        +in email
        +in password
        +in consentChecked
        +out policyLink
        +out registrationPausedNotice
        +out validationErrors
        +sub submitEmailRegister
        +sub clickGoogleSignUp
        +sub openPolicy
    }

    class VerifyEmailScreen {
        <<boundary>>
        +out targetEmail
        +out linkStatusAlert
        +out resendCooldownNotice
        +sub openVerificationLink
        +sub resendVerificationEmail
    }

    class GoogleConsentDialog {
        <<boundary>>
        +out googleEmail
        +in consentChecked
        +out policyLink
        +sub confirmGoogleSignUp
        +sub cancelGoogleSignUp
        +sub openPolicy
    }

    class AccountSetupScreen {
        <<boundary>>
        +in username
        +in displayName
        +in bio
        +in gradeLevel
        +in avatarImage
        +out bioCharCounter
        +out validationErrors
        +sub submitSetup
    }

    class PolicyScreen {
        <<boundary>>
        +out policyVersion
        +out policyContent
    }

    class User {
        <<entity>>
        +email
        +password
        +username
        +displayName
        +role
        +status
        +verificationLevel
        +googleLink
        +createdAt
        +registerByEmail()
        +registerByGoogle()
        +verifyEmail()
        +linkGoogleIdentity()
        +completeSetup()
    }

    class Profile {
        <<entity>>
        +avatar
        +bio
        +gradeLevel
        +createForSetup()
    }

    class MagicLink {
        <<entity>>
        +purpose
        +token
        +sentAt
        +expiresAt
        +isUsed
        +issueVerificationLink()
        +markUsed()
    }

    class LoginSession {
        <<entity>>
        +device
        +accessExpiresAt
        +refreshToken
        +refreshExpiresAt
        +openSession()
    }

    class PolicyVersion {
        <<entity>>
        +version
        +content
        +releasedAt
        +isCurrent
        +readCurrentPolicy()
    }

    class PolicyConsent {
        <<entity>>
        +agreedAt
        +recordConsent()
    }

    class ConfigSwitch {
        <<entity>>
        +name
        +status
        +isRegistrationPaused()
        +isMaintenanceMode()
    }

    class Notification {
        <<entity>>
        +eventType
        +notifyGoogleLinked()
    }

    class NotificationEmail {
        <<entity>>
        +eventType
        +status
        +enqueueGoogleLinkedEmail()
    }

    RegisterScreen ..> VerifyEmailScreen : email variant
    RegisterScreen ..> GoogleConsentDialog : google new email
    RegisterScreen ..> PolicyScreen : openPolicy
    GoogleConsentDialog ..> PolicyScreen : openPolicy
    VerifyEmailScreen ..> AccountSetupScreen : verified
    GoogleConsentDialog ..> AccountSetupScreen : consented

    RegisterScreen ..> User : A01, A05
    RegisterScreen ..> ConfigSwitch : A00
    VerifyEmailScreen ..> MagicLink : A02, A03
    GoogleConsentDialog ..> User : A06
    GoogleConsentDialog ..> PolicyConsent : A06
    AccountSetupScreen ..> User : A11, A12
    AccountSetupScreen ..> Profile : A12
    PolicyScreen ..> PolicyVersion : A10

    User "1" o-- "0..*" MagicLink : R-M01-01
    User "1" o-- "0..*" LoginSession : R-M01-03
    User "1" o-- "0..*" PolicyConsent : R-M01-04
    PolicyVersion "1" o-- "0..*" PolicyConsent : R-M01-05
    User "1" o-- "1" Profile : R-M01-09 / R-M02-01
    User "1" ..> "0..*" Notification : google auto-link
    User "1" ..> "0..*" NotificationEmail : google auto-link
```

[![Biểu đồ lớp phân tích chuẩn hóa cho M01 Đăng ký tài khoản](diagrams/analysis-classes.svg)](diagrams/analysis-classes.svg)

---

## Biểu đồ Client dùng chung (Giai đoạn S2 — Thiết lập tài khoản bước 3)

### Biểu đồ lớp Client cho bước 3 (`SCR-M01-03`)

```mermaid
classDiagram
    class AccountSetupPage {
        <<page>>
        +StepIndicator stepIndicator
        +AvatarUpload avatarUpload
        +TextField usernameField
        +TextField displayNameField
        +TextArea bioField
        +Select gradeLevelSelect
        +InlineAlert generalAlert
        +Button submitButton
        -string username
        -string displayName
        -string bio
        -Nullable~GradeLevel~ gradeLevel
        -Nullable~File~ avatarFile
        -Nullable~string~ avatarPreviewUrl
        -Record~string,string~ fieldErrors
        -Nullable~string~ generalError
        +onAvatarChange(file: Nullable~File~) void
        +onFieldChange(field: string, value: Nullable~string~) void
        +onSubmit() void
    }

    class AvatarUpload {
        <<ui component>>
        +Nullable~string~ src
        +string name
        +number maxSize
        +Nullable~string~ error
        +onChange(file: Nullable~File~) void
    }

    class TextField {
        <<ui component>>
        +string label
        +string value
        +Nullable~string~ hint
        +Nullable~string~ error
        +onChange(value: string) void
    }

    class TextArea {
        <<ui component>>
        +string label
        +string value
        +number maxLength
        +boolean optional
        +Nullable~string~ error
        +onChange(value: string) void
    }

    class Select {
        <<ui component>>
        +string label
        +List~SelectOption~ options
        +string value
        +Nullable~string~ error
        +onChange(value: string) void
    }

    class StepIndicator {
        <<ui component>>
        +List~string~ steps
        +number current
    }

    class UserApi {
        <<feature api>>
        +getMe() Promise~MeResponse~
        +completeSetup(input: SetupInput, avatar: Nullable~File~) Promise~SetupResponse~
        +useMe() UseQueryResult~MeResponse~
        +useCompleteSetupMutation() UseMutationResult
    }

    class SharedApi {
        <<shared api>>
        +apiFetch(path: string, options: RequestOptions) Promise~T~
        +checkUpload(file: File, kinds: List~UploadKind~) Nullable~UploadErrorCode~
        +onGlobalError(listener: GlobalErrorListener) void
    }

    class SharedAuth {
        <<shared auth>>
        -Nullable~string~ accessToken
        -SessionState state
        +useSession() SessionSnapshot
        +refreshOnce() Promise~boolean~
        +updateSessionUser(patch: Partial~SessionUser~, nextStep: Nullable~OnboardingStep~) void
        +clearSession() void
    }

    class AppGate {
        <<app guard>>
        -Gate gate
        +handleGlobalError(error: ApiError) void
    }

    AccountSetupPage *-- StepIndicator
    AccountSetupPage *-- AvatarUpload
    AccountSetupPage *-- TextField
    AccountSetupPage *-- TextArea
    AccountSetupPage *-- Select
    AccountSetupPage --> UserApi : useMe / useCompleteSetupMutation
    AccountSetupPage --> SharedAuth : useSession / updateSessionUser
    AccountSetupPage --> SharedApi : checkUpload
    UserApi --> SharedApi : apiFetch
    SharedApi --> SharedAuth : getToken / refreshOnce
    AppGate ..> SharedApi : onGlobalError
    AppGate --> SharedAuth : clearSession
```

[![Biểu đồ lớp Client dùng chung cho bước 3 Thiết lập tài khoản](diagrams/setup-client-classes.svg)](diagrams/setup-client-classes.svg)

### Sơ đồ tuần tự Client cho bước 3 (`SCR-M01-03`)

```mermaid
sequenceDiagram
    autonumber
    actor User as Chủ tài khoản (ACT-002)
    participant Page as AccountSetupPage
    participant Avatar as AvatarUpload
    participant Api as user/api.ts
    participant Fetch as shared/api.ts (apiFetch)
    participant Auth as shared/auth.ts
    participant Gate as AppGate
    participant Server as Server (/api/v1)

    User->>Page: Mở /register/setup
    Page->>Api: useMe() -> getMe()
    Api->>Fetch: apiFetch("/me", { method: "GET" })
    Fetch->>Server: GET /api/v1/me (Bearer accessToken)
    Server-->>Fetch: 200 MeResponse { verificationLevel, displayName, ... }
    Fetch-->>Page: Trả MeResponse
    alt verificationLevel == NONE
        Page-->>User: Chuyển hướng /register/verify (FR-M01-03.08)
    else verificationLevel == SETUP_COMPLETED
        Page-->>User: Chuyển hướng / (đã hoàn tất)
    else verificationLevel == EMAIL_VERIFIED
        Page-->>User: Hiển thị form bước 3, điền sẵn displayName nếu có (từ Google)
    end

    opt Chủ tài khoản chọn ảnh đại diện tùy chọn
        User->>Avatar: Chọn tệp ảnh avatar
        Avatar->>Fetch: checkUpload(file, ["image"])
        alt Sai định dạng (kể cả GIF) hoặc > 5 MB
            Fetch-->>Avatar: "FILE_TYPE_NOT_ALLOWED" | "FILE_TOO_LARGE"
            Avatar-->>User: Hiện lỗi dưới AvatarUpload, không gắn tệp
        else Hợp lệ (JPEG/PNG/WebP <= 5 MB)
            Fetch-->>Avatar: null
            Avatar->>Page: onChange(file) -> lưu avatarFile, tạo preview tròn
        end
    end

    User->>Page: Nhập username, displayName, tùy chọn bio/gradeLevel rồi bấm "Hoàn tất"
    Page->>Page: Kiểm tra nhanh phía client, đóng gói FormData(data, avatar?)
    Page->>Api: completeSetup(input, avatarFile)
    Api->>Fetch: apiFetch("/me/setup", { method: "PUT", body: formData })
    Fetch->>Server: PUT /api/v1/me/setup (multipart/form-data, Bearer)

    opt Access token hết hạn (401 TOKEN_EXPIRED)
        Server-->>Fetch: 401 ProblemDetail { code: "TOKEN_EXPIRED" }
        Fetch->>Auth: refreshOnce() (navigator.locks "ishare-refresh")
        Auth->>Server: POST /api/v1/auth/refresh (Cookie ISHARE_RT)
        Server-->>Auth: 200 AuthResponse + Set-Cookie mới
        Fetch->>Server: Gửi lại PUT /api/v1/me/setup với accessToken mới
    end

    alt 200 OK (SetupResponse)
        Server-->>Fetch: 200 { username, displayName, avatarUrl, verificationLevel: "SETUP_COMPLETED" }
        Fetch-->>Page: Trả SetupResponse
        Page->>Auth: updateSessionUser({ username, displayName, avatarUrl }, null)
        Page-->>User: Điều hướng sang / (SCR-M14-01)
    else 400 VALIDATION_FAILED
        Server-->>Fetch: 400 ProblemDetail { code: "VALIDATION_FAILED", errors[] }
        Fetch-->>Page: Ném ApiError (handled locally)
        Page-->>User: Hiện lỗi dưới từng ô theo errors[].field, giữ nguyên giá trị đã nhập
    else 409 USERNAME_TAKEN
        Server-->>Fetch: 409 ProblemDetail { code: "USERNAME_TAKEN" }
        Fetch-->>Page: Ném ApiError (handled locally)
        Page-->>User: Hiện lỗi dưới ô Username ("Username đã có người dùng")
    else 413 PAYLOAD_TOO_LARGE
        Server-->>Fetch: 413 ProblemDetail { code: "PAYLOAD_TOO_LARGE", maxBytes }
        Fetch-->>Page: Ném ApiError (handled locally)
        Page-->>User: Hiện lỗi dưới AvatarUpload ("Ảnh tối đa 5 MB")
    else 403 ONBOARDING_REQUIRED / 503 MAINTENANCE / 401 UNAUTHENTICATED
        Server-->>Fetch: 403 / 503 / 401 ProblemDetail
        Fetch->>Gate: emitGlobal(ApiError)
        Gate-->>User: Chuyển /register/verify, MaintenancePage hoặc /login?next=/register/setup
    end
```

[![Sơ đồ tuần tự Client dùng chung cho bước 3 Thiết lập tài khoản](diagrams/setup-client-sequence.svg)](diagrams/setup-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Chủ tài khoản (ACT-002)` → `AccountSetupPage` — `Mở /register/setup`
2. `AccountSetupPage` → `user/api.ts` — `useMe() -> getMe()`
3. `user/api.ts` → `shared/api.ts (apiFetch)` — `apiFetch("/me", { method: "GET" })`
4. `shared/api.ts (apiFetch)` → `Server (/api/v1)` — `GET /api/v1/me (Bearer accessToken)`
5. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `200 MeResponse { verificationLevel, displayName, ... }`
6. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Trả MeResponse`
7. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Chuyển hướng /register/verify (FR-M01-03.08)` · Nhánh `verificationLevel == NONE`
8. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Chuyển hướng / (đã hoàn tất)` · Nhánh `verificationLevel == SETUP_COMPLETED`
9. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiển thị form bước 3, điền sẵn displayName nếu có (từ Google)` · Nhánh `verificationLevel == EMAIL_VERIFIED`
10. `Chủ tài khoản (ACT-002)` → `AvatarUpload` — `Chọn tệp ảnh avatar` · Nhánh `Chủ tài khoản chọn ảnh đại diện tùy chọn`
11. `AvatarUpload` → `shared/api.ts (apiFetch)` — `checkUpload(file, ["image"])`
12. `shared/api.ts (apiFetch)` → `AvatarUpload` — `"FILE_TYPE_NOT_ALLOWED" | "FILE_TOO_LARGE"` · Nhánh `Chủ tài khoản chọn ảnh đại diện tùy chọn` → `Sai định dạng (kể cả GIF) hoặc > 5 MB`
13. `AvatarUpload` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới AvatarUpload, không gắn tệp`
14. `shared/api.ts (apiFetch)` → `AvatarUpload` — `null` · Nhánh `Chủ tài khoản chọn ảnh đại diện tùy chọn` → `Hợp lệ (JPEG/PNG/WebP <= 5 MB)`
15. `AvatarUpload` → `AccountSetupPage` — `onChange(file) -> lưu avatarFile, tạo preview tròn`
16. `Chủ tài khoản (ACT-002)` → `AccountSetupPage` — `Nhập username, displayName, tùy chọn bio/gradeLevel rồi bấm "Hoàn tất"`
17. `AccountSetupPage` → `AccountSetupPage` — `Kiểm tra nhanh phía client, đóng gói FormData(data, avatar?)`
18. `AccountSetupPage` → `user/api.ts` — `completeSetup(input, avatarFile)`
19. `user/api.ts` → `shared/api.ts (apiFetch)` — `apiFetch("/me/setup", { method: "PUT", body: formData })`
20. `shared/api.ts (apiFetch)` → `Server (/api/v1)` — `PUT /api/v1/me/setup (multipart/form-data, Bearer)`
21. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `401 ProblemDetail { code: "TOKEN_EXPIRED" }` · Nhánh `Access token hết hạn (401 TOKEN_EXPIRED)`
22. `shared/api.ts (apiFetch)` → `shared/auth.ts` — `refreshOnce() (navigator.locks "ishare-refresh")`
23. `shared/auth.ts` → `Server (/api/v1)` — `POST /api/v1/auth/refresh (Cookie ISHARE_RT)`
24. `Server (/api/v1)` → `shared/auth.ts` — `200 AuthResponse + Set-Cookie mới`
25. `shared/api.ts (apiFetch)` → `Server (/api/v1)` — `Gửi lại PUT /api/v1/me/setup với accessToken mới`
26. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `200 { username, displayName, avatarUrl, verificationLevel: "SETUP_COMPLETED" }` · Nhánh `200 OK (SetupResponse)`
27. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Trả SetupResponse`
28. `AccountSetupPage` → `shared/auth.ts` — `updateSessionUser({ username, displayName, avatarUrl }, null)`
29. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Điều hướng sang / (SCR-M14-01)`
30. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `400 ProblemDetail { code: "VALIDATION_FAILED", errors[] }` · Nhánh `400 VALIDATION_FAILED`
31. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Ném ApiError (handled locally)`
32. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới từng ô theo errors[].field, giữ nguyên giá trị đã nhập`
33. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `409 ProblemDetail { code: "USERNAME_TAKEN" }` · Nhánh `409 USERNAME_TAKEN`
34. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Ném ApiError (handled locally)`
35. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới ô Username ("Username đã có người dùng")`
36. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `413 ProblemDetail { code: "PAYLOAD_TOO_LARGE", maxBytes }` · Nhánh `413 PAYLOAD_TOO_LARGE`
37. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Ném ApiError (handled locally)`
38. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới AvatarUpload ("Ảnh tối đa 5 MB")`
39. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `403 / 503 / 401 ProblemDetail` · Nhánh `403 ONBOARDING_REQUIRED / 503 MAINTENANCE / 401 UNAUTHENTICATED`
40. `shared/api.ts (apiFetch)` → `AppGate` — `emitGlobal(ApiError)`
41. `AppGate` → `Chủ tài khoản (ACT-002)` — `Chuyển /register/verify, MaintenancePage hoặc /login?next=/register/setup`

<!-- sequence-steps:end -->

---

## Biểu đồ Server dùng chung (Giai đoạn S2 — Thiết lập tài khoản bước 3)

### Sơ đồ tuần tự Server cho `PUT /api/v1/me/setup`

```mermaid
sequenceDiagram
    autonumber
    participant Client as Client (AccountSetupPage)
    participant Filter as RequestGateFilter
    participant Gate as AccountGateImpl
    participant Ctrl as MeController
    participant Svc as AccountServiceImpl
    participant UserRepo as UserRepository
    participant Store as CloudinaryFileStorage
    participant UserEnt as User
    participant ProfRepo as ProfileRepository

    Client->>Filter: PUT /api/v1/me/setup (Bearer JWT, multipart data + avatar?)
    Filter->>Gate: check(userId, sessionId, "/api/v1/me/setup")
    alt Bảo trì (non-ADMIN) / phiên thu hồi / BANNED
        Gate-->>Filter: GateResult (MAINTENANCE / SESSION_REVOKED / BANNED)
        Filter-->>Client: 503 MAINTENANCE / 401 UNAUTHENTICATED / 403 ACCOUNT_BANNED (no write)
    else Cho phép đi vào endpoint allowlist
        Gate-->>Filter: GateResult(ONBOARDING_REQUIRED hoặc ALLOW, currentRole)
        Filter->>Ctrl: Chuyển request tới MeController.completeSetup(req, avatar)
        Ctrl->>Svc: completeSetup(userId, SetupCommand, avatar)

        Note over Svc: Kiểm định danh ngoài giao dịch DB (username, displayName, bio grapheme, gradeLevel)
        Svc->>UserRepo: existsByUsernameLower(username.toLowerCase())
        UserRepo-->>Svc: boolean exists

        alt Dữ liệu sai định dạng hoặc username đã tồn tại
            Note over Ctrl,Svc: Service ném BusinessException, ApiExceptionHandler ánh xạ RFC 9457
            Svc-->>Client: 400 VALIDATION_FAILED (errors[]) hoặc 409 USERNAME_TAKEN (no write)
        else Dữ liệu hợp lệ
            opt Có tệp avatar
                Svc->>Store: store(avatar, UploadPolicy.AVATAR, "avatars")
                alt Sai loại (kể cả GIF) hoặc > 5 MB
                    Store-->>Client: 400 VALIDATION_FAILED / 413 PAYLOAD_TOO_LARGE (no write)
                else Upload thành công
                    Store-->>Svc: StoredFile(url, publicId)
                end
            end

            Note over Svc: Mở giao dịch DB qua TransactionTemplate
            Svc->>UserRepo: findById(userId)
            UserRepo-->>Svc: Optional~User~ (managed entity, ORM hydration ngầm)

            alt status != ACTIVE hoặc verificationLevel == NONE
                opt Đã upload avatar trước đó
                    Svc->>Store: delete(storedFile.publicId)
                end
                Svc-->>Client: 403 ONBOARDING_REQUIRED (step="VERIFY_EMAIL") hoặc 403 FORBIDDEN (rollback)
            else ACTIVE và EMAIL_VERIFIED
                Svc->>UserEnt: completeSetup(username, trimmedDisplayName)
                Note over UserEnt: Đặt username (giữ hoa/thường), displayName, verificationLevel = SETUP_COMPLETED
                Svc->>ProfRepo: save(Profile.create(user, avatarUrl, normalizedBio, gradeLevel))
                ProfRepo-->>Svc: Profile đã lưu

                alt Vi phạm duy nhất lower(username) do đua tranh đồng thời
                    Note over Svc,ProfRepo: DataIntegrityViolationException -> rollback toàn bộ TX
                    opt Đã upload avatar trước đó
                        Svc->>Store: delete(storedFile.publicId)
                    end
                    Svc-->>Client: 409 USERNAME_TAKEN (ApiExceptionHandler)
                else Commit giao dịch thành công (dirty-checking flush User + INSERT Profile)
                    Svc->>Gate: evict(userId)
                    Svc-->>Ctrl: SetupResult
                    Ctrl-->>Client: 200 OK SetupResponse
                end
            end
        end
    end
```

[![Sơ đồ tuần tự Server dùng chung cho bước 3 Thiết lập tài khoản](diagrams/setup-server-sequence.svg)](diagrams/setup-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client (AccountSetupPage)` → `RequestGateFilter` — `PUT /api/v1/me/setup (Bearer JWT, multipart data + avatar?)`
2. `RequestGateFilter` → `AccountGateImpl` — `check(userId, sessionId, "/api/v1/me/setup")`
3. `AccountGateImpl` → `RequestGateFilter` — `GateResult (MAINTENANCE / SESSION_REVOKED / BANNED)` · Nhánh `Bảo trì (non-ADMIN) / phiên thu hồi / BANNED`
4. `RequestGateFilter` → `Client (AccountSetupPage)` — `503 MAINTENANCE / 401 UNAUTHENTICATED / 403 ACCOUNT_BANNED (no write)`
5. `AccountGateImpl` → `RequestGateFilter` — `GateResult(ONBOARDING_REQUIRED hoặc ALLOW, currentRole)` · Nhánh `Cho phép đi vào endpoint allowlist`
6. `RequestGateFilter` → `MeController` — `Chuyển request tới MeController.completeSetup(req, avatar)`
7. `MeController` → `AccountServiceImpl` — `completeSetup(userId, SetupCommand, avatar)`
8. `AccountServiceImpl` → `UserRepository` — `existsByUsernameLower(username.toLowerCase())`
   - Ngữ cảnh: `Kiểm định danh ngoài giao dịch DB (username, displayName, bio grapheme, gradeLevel)`
9. `UserRepository` → `AccountServiceImpl` — `boolean exists`
10. `AccountServiceImpl` → `Client (AccountSetupPage)` — `400 VALIDATION_FAILED (errors[]) hoặc 409 USERNAME_TAKEN (no write)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu sai định dạng hoặc username đã tồn tại`
   - Ngữ cảnh: `Service ném BusinessException, ApiExceptionHandler ánh xạ RFC 9457`
11. `AccountServiceImpl` → `CloudinaryFileStorage` — `store(avatar, UploadPolicy.AVATAR, "avatars")` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `Có tệp avatar`
12. `CloudinaryFileStorage` → `Client (AccountSetupPage)` — `400 VALIDATION_FAILED / 413 PAYLOAD_TOO_LARGE (no write)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `Có tệp avatar` → `Sai loại (kể cả GIF) hoặc > 5 MB`
13. `CloudinaryFileStorage` → `AccountServiceImpl` — `StoredFile(url, publicId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `Có tệp avatar` → `Upload thành công`
14. `AccountServiceImpl` → `UserRepository` — `findById(userId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ`
   - Ngữ cảnh: `Mở giao dịch DB qua TransactionTemplate`
15. `UserRepository` → `AccountServiceImpl` — `Optional~User~ (managed entity, ORM hydration ngầm)`
16. `AccountServiceImpl` → `CloudinaryFileStorage` — `delete(storedFile.publicId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `status != ACTIVE hoặc verificationLevel == NONE` → `Đã upload avatar trước đó`
17. `AccountServiceImpl` → `Client (AccountSetupPage)` — `403 ONBOARDING_REQUIRED (step="VERIFY_EMAIL") hoặc 403 FORBIDDEN (rollback)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `status != ACTIVE hoặc verificationLevel == NONE`
18. `AccountServiceImpl` → `User` — `completeSetup(username, trimmedDisplayName)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED`
19. `AccountServiceImpl` → `ProfileRepository` — `save(Profile.create(user, avatarUrl, normalizedBio, gradeLevel))`
   - Ngữ cảnh: `Đặt username (giữ hoa/thường), displayName, verificationLevel = SETUP_COMPLETED`
20. `ProfileRepository` → `AccountServiceImpl` — `Profile đã lưu`
21. `AccountServiceImpl` → `CloudinaryFileStorage` — `delete(storedFile.publicId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED` → `Vi phạm duy nhất lower(username) do đua tranh đồng thời` → `Đã upload avatar trước đó`
   - Ngữ cảnh: `DataIntegrityViolationException -> rollback toàn bộ TX`
22. `AccountServiceImpl` → `Client (AccountSetupPage)` — `409 USERNAME_TAKEN (ApiExceptionHandler)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED` → `Vi phạm duy nhất lower(username) do đua tranh đồng thời`
23. `AccountServiceImpl` → `AccountGateImpl` — `evict(userId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED` → `Commit giao dịch thành công (dirty-checking flush User + INSERT Profile)`
24. `AccountServiceImpl` → `MeController` — `SetupResult`
25. `MeController` → `Client (AccountSetupPage)` — `200 OK SetupResponse`

<!-- sequence-steps:end -->
