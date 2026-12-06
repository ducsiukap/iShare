# Thay đổi cần làm ở tài liệu và code ngoài ARCH (theo ARCH-001 v0.5)

| Mục | Giá trị |
|---|---|
| Ngày | 2026-12-05 |
| Nguồn | [ARCH-001 v0.5](../ARCH-001-kien-truc-va-skeleton.md), [kế hoạch v0.5](../ARCH-001-v0.5-revision-plan.md) mục 3 (A–F, H) |
| Phạm vi | Chỉ liệt kê. Chưa sửa DB-Mxx, CD-Mxx, FR, SC, routes/UI-KIT hay code. Mỗi tài liệu sửa theo skill của nó (`designing-database`, `designing-entity-classes`, `designing-ui`) |

Cột "Nguồn" ghi dòng kế hoạch (ví dụ H20) và FR. Tên cột là đề xuất; người sửa DB chốt tên theo quy ước của DB-Mxx.

## 1. Cơ sở dữ liệu (DB-Mxx, rồi DB-SYS và DB-CODE-MODULES)

### 1.1 Cột mới

| Tài liệu | Bảng.cột | Kiểu, null | Lý do | Nguồn |
|---|---|---|---|---|
| DB-M03 | `posts.rescan_requested_at` | `timestamptz`, null | Trạng thái "cần quét lại" để `PostScanJob` chọn bài PUBLISHED đã sửa hoặc bài Tự ẩn đã sửa vừa hiện lại; null = không cần | H20; BR-M03-26, FR-M03-05 |
| DB-M03 | `posts.inactive_tag_text` | `text[]`, null | Lưu tên Tag bị vô hiệu hóa mà tác giả nhập, hiện như chữ thường trên bài tới khi sửa (giả định theo BR-M05-27) | Kế hoạch 3.H "Quyết định thay cho câu hỏi nghiệp vụ"; FR-M05-03.09 |
| DB-M05 | `topic_suggestions.content_hash` | `varchar(64)`, không null | Băm tiêu đề + chữ lúc gợi ý; `recordFeedback` chỉ ghi khi hash khớp (gợi ý từ nội dung chưa lưu) | H25; FR-M05-02.01/09/12/13 |
| DB-M01 | `users.deletion_warning_sent_at` | `timestamptz`, null | Bảo đảm email cảnh báo 24 giờ trước khi xóa chỉ gửi một lần khi `AccountLifecycleJob` chạy mỗi phút; xóa khi kích hoạt lại | H5; BR-M01-32, FR-M01-12.05 |
| DB-M08 | `user_warning_statuses.ban_ends_at` | `timestamptz`, null | Bản sao mốc hết ban tạm trong dữ liệu do `user` sở hữu, để cổng chặn (tầng 2) so mốc lúc đọc mà không đọc `bans` (tầng 6); null khi không bị ban hoặc ban vĩnh viễn | H4; FR-M01-05.17, ARCH §5.8 `changeStatus` |
| DB-M08 | `warnings.target_role`, `bans.target_role` | `varchar(30)`, không null | Vai trò người bị xử lý lúc ra biện pháp; nguồn cho `appeals.role_at_action` (Mod bị ban mất vai trò nhưng khiếu nại vẫn chỉ Admin xét). Với gỡ bài: lưu vai trò tác giả lúc gỡ ở bản ghi của lệnh gỡ (người sửa DB-M08 chọn bảng) | H41; FR-M09-03.08, BR-M09-12 |
| DB-M08 | `report_cases.is_ban_requested` (nếu DB-M08 chưa có cột tương đương) | `boolean`, không null, mặc định false | Cờ "yêu cầu ban" khi cảnh cáo người đang HEAVY (cả cảnh cáo tay và AI); hàng chờ hiện dấu | H42, H43, F-administration; FR-M08-14.11 |

### 1.2 Bảng mới

| Tài liệu | Bảng | Cột chính | Lý do | Nguồn |
|---|---|---|---|---|
| DB-M03 | `post_attachment_uploads` | `id`, `uploader_id` (FK users), `public_id`, `url`, `file_name`, `file_size`, `kind`, `format`, `created_at`, `used_at` (null) | Tải tệp tạm trước khi lưu bài; lưu bài mang `attachments {keep[], add[uploadId]}`; job dọn tệp chưa dùng quá 24 giờ | E5, ARCH §6.8; SC-M03-001 E4/E7 |

### 1.3 Ràng buộc và chỉ mục

| Tài liệu | Ràng buộc / chỉ mục | Lý do | Nguồn |
|---|---|---|---|
| DB-M01 | Duy nhất `lower(username)` | Username duy nhất không phân biệt hoa thường | Kế hoạch G; BR-M01-05 |
| DB-M08 | Duy nhất một phần `bans(banned_user_id) WHERE status = 'ACTIVE'` | Mỗi tài khoản nhiều nhất một ban ACTIVE | Kế hoạch G; BR-M08-52 |
| DB-M08 | Duy nhất một phần `report_cases(target_type, target_id) WHERE status = 'OPEN'` | Hai báo cáo đồng thời không mở hai vụ | H44; FR-M08-01.03/04 |
| DB-M08 | Duy nhất `reports(report_case_id, reporter_id)` (trừ mục do AI tạo) | Một người một báo cáo trong một vụ | H44; FR-M08-01.16 |
| DB-M09 | Duy nhất theo biện pháp: `appeals(warning_id)`, `appeals(ban_id)`, `appeals(report_case_id)` (đã ghi "Duy nhất" ở R-M09-05..07 — kiểm có ràng buộc thật); khiếu nại gộp bài bị AI từ chối chiếm cả khóa bài (`post_id` + `rejected_at`) và khóa cảnh cáo AI | Một khiếu nại cho mỗi biện pháp, kể cả khiếu nại gộp | H21, H44; FR-M09-01.14, 01.21 |
| DB-M16 | Duy nhất một phần `chat_join_requests(conversation_id, user_id) WHERE status = 'PENDING'` | Một yêu cầu chờ mỗi người | H44; FR-M16-16.05/06 |
| DB-M11 | Duy nhất một phần `group_join_requests(group_id, user_id) WHERE status = 'PENDING'` | Như trên cho nhóm | H44; FR-M11-04.09 |
| DB-M12 | Duy nhất `earned_badges(user_id, badge_id)` | Chèn `ON CONFLICT DO NOTHING`, không trao trùng | H57; BR-M12-12 |
| DB-M12 | Duy nhất `earned_titles(user_id, week)` | `LeaderboardJob` chạy lại không trao trùng | H56; BR-M12-24 |
| DB-M10 | Duy nhất `banner_dismissals(banner_id, user_id)` (nếu chưa có) | Đóng banner lặp lại không tạo dòng trùng | H48 |
| Migration chỉ mục (ARCH §5.21) | Chỉ mục chọn việc của job: `posts` PENDING chưa vào hàng chờ; `posts(rescan_requested_at) WHERE rescan_requested_at IS NOT NULL`; `posts(needs_embedding) WHERE needs_embedding`; `users(deactivation_ends_at) WHERE status = 'DEACTIVATED'`; `user_warning_statuses(probation_ends_at)`; `bans(ends_at) WHERE status = 'ACTIVE'`; `messages(conversation_id, sender_id, sent_at)`; `groups(creator_id, created_at)` | Job mỗi phút/5 giây và giới hạn đếm từ DB phải dùng chỉ mục | §5.20, E4, H50 |

### 1.4 Nullability

| Tài liệu | Cột | Đổi | Lý do | Nguồn |
|---|---|---|---|---|
| DB-M08 | `moderation_logs.reason` | Cho phép null | Lý do là tùy chọn khi vô hiệu hóa/kích hoạt Tag và khi Mod đổi Chủ đề/Tag | Kế hoạch G; FR-M05-10.06, FR-M05-11.07 |

### 1.5 Đồng bộ khác

| Tài liệu | Thay đổi | Nguồn |
|---|---|---|
| DB-CODE-MODULES 0.1 | Giữ `moderation_logs` ở `common` cho khớp ARCH Phụ lục A; thêm `post_attachment_uploads` → `post`; package gốc `vn.ishare` | B5, A3 |
| DB-SYS | Gộp mọi thay đổi trên sau khi DB-Mxx được duyệt | — |

## 2. Thiết kế lớp (CD-Mxx, rồi CD-SYS và CD-CODE-MODULES)

| Tài liệu | Thay đổi | Nguồn |
|---|---|---|
| CD-M03 | `Post.rescanRequestedAt`, `Post.inactiveTagText`; lớp `PostAttachmentUpload` | H20, 3.H giả định, E5 |
| CD-M05 | `TopicSuggestion.contentHash` | H25 |
| CD-M01 | `User.deletionWarningSentAt` | H5 |
| CD-M08 | `UserWarningStatus.banEndsAt`; `Warning.targetRole`, `Ban.targetRole`; cờ yêu cầu ban của `ReportCase` nếu chưa có | H4, H41, H42 |
| CD-M04/05/06/08/14/16 | Bảng đầu tài liệu ghi "Bản nháp 0.1" lệch front matter 1.0 → sửa bảng đầu | Kế hoạch G |
| CD-CODE-MODULES | Package gốc `vn.ishare` | A3 |

## 3. Code: `source/backend/build.gradle`

| Thay đổi | Lý do | Nguồn |
|---|---|---|
| Bỏ `spring-boot-starter-rabbitmq` | Không dùng message broker (một instance, DEC-135) | Q2, A5 |
| Bỏ `spring-boot-starter-security-oauth2-client` | Google dùng ID token kiểm ở backend, không cần OAuth2 client kiểu chuyển hướng | A5, ARCH §9 #7 |
| Thêm `spring-boot-starter-flyway` và `org.flywaydb:flyway-database-postgresql` | Lược đồ do Flyway quản lý, JPA `validate` | ARCH §4.1, §5.4 mục 1 |
| Chốt: Java toolchain 25 (code) hay 21 (ARCH v0.4); giữ hay bỏ Lombok, MapStruct (ARCH §4.1 ghi không dùng) | Code và ARCH lệch; chưa có quyết định của người dùng | ARCH §10 A-10 |

Làm ở nhánh code, không ở nhánh docs này.

## 4. Bàn giao UI (`docs/specs/design/`, skill `designing-ui`)

Gồm danh sách ở mục 5 của kế hoạch v0.5 và các mục mới dưới đây.

| Màn hình / tệp | Thay đổi | Nguồn |
|---|---|---|
| `routes.md` | Thêm `/p/:id/review` (`PostReviewPage`, tác giả xem chỉ đọc bài của mình khi mở từ thông báo/khiếu nại) và `/mod/users/:id` (`ModUserSanctionsPage`) | H22, H39; ARCH §10 A-12 |
| SCR-M01-01/04 | Hộp thoại đồng ý chính sách cho đăng ký Google (`GoogleSignupConsentDialog`) | F-user |
| SCR-M01-05 | Ba câu theo `outcome` của quên mật khẩu (chung, tài khoản Google, tài khoản đang vô hiệu hóa) | H12 |
| SCR-SHARED-05 | Lý do ban, thời gian còn lại, mã ban, nút khiếu nại chỉ khi `canAppeal`, nút OK đăng xuất | H3 |
| SCR-M03-01/02 | Trạng thái "Đang kiểm duyệt" sau khi gửi tới khi có kết quả | C1 |
| SCR-M03-02 | Menu Mod: chọn mức khóa (Không khóa, Khóa bình luận, Khóa toàn bộ) | H23 |
| SCR-M03-04 | Thêm lựa chọn cho poll đang mở | H24 |
| SCR-M04-01 | Dấu "[Bình luận đã bị xóa]", dòng trích dẫn "trả lời [bình luận đã bị xóa]" | H29 |
| SCR-M13-01 | Trạng thái chờ tới 25 giây; "Hệ thống đang bận" khi `AI_UNAVAILABLE` | H32 |
| SCR-M05-01/PostEditor | Tag bị vô hiệu hóa hiện như chữ thường trong ô Tag và trên bài | 3.H giả định |
| SCR-M08-03/04 | Mỗi biện pháp là một lệnh riêng trong vụ; bước ban khi `BAN_REQUIRED`; dấu "yêu cầu ban", "người khác đang giữ" ở hàng chờ | F-administration, H42, H43 |
| `/mod/users/:id` (mới) | Trạng thái ban, danh sách cảnh cáo, gỡ ban, bỏ cảnh cáo AI, tìm theo username | H39 |
| SCR-M11-03 | Nút mở khóa nhóm cho Mod/Admin khi nhóm Bị khóa; trang xem link mời nhóm Private (tên, mô tả) | H38, H39 |
| SCR-M16-04 | Link mời, chuyển quyền Admin nhóm chat, hộp chọn người nhận quyền khi Admin rời | H53 |
| SCR-M12-01 | Cuộn 20 dòng; dòng tài khoản đã xóa hiện mờ; dấu Ngôi sao tuần chỉ ở tab Tuần | H58 |
| SCR-M14-01 | "Có bài mới" tải mọi bài mới hơn bài đầu và chèn lên đầu | H62 |
| SCR-M10-06 | Bộ lọc người làm và loại thao tác | H49 |
| SCR-M07-01 | Nút chấp nhận/từ chối đề xuất vai trò ẩn khi đã chọn hoặc hết hạn | H47 |
