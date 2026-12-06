# ARCH-001 v0.5 — Kế hoạch sửa kiến trúc

| Mục | Giá trị |
|---|---|
| Ngày | 2026-12-05 |
| Trạng thái | Đã duyệt (Q1–Q7, X1–X3). Đã áp dụng mục 3 (A–F, H) vào ARCH-001 v0.5 và addendum ADR-001/ADR-002. Việc ngoài ARCH ở [downstream-changes.md](review-v0.5/downstream-changes.md) |
| Ngôn ngữ | Tiếng Việt, theo ngôn ngữ của ARCH-001 |
| Áp dụng cho | [ARCH-001 v0.4](ARCH-001-kien-truc-va-skeleton.md), [ADR-001](../adr/ADR-001-chia-module-he-thong.md), [ADR-002](../adr/ADR-002-four-layer-backend-modules.md) |
| Nguồn phát hiện | Lần chạy thử skill `designing-class-diagrams` trên 8 luồng (M01, M03, M04, M05, M06, M08, M14, M16): báo cáo đọc nguồn của cả 8 agent và thiết kế chi tiết của M01, M03, M08 trong `../class-design-parallel-8/` |

Nguyên tắc: FR và SC thắng ARCH khi lệch nhau. ARCH giữ mức hợp đồng và quy ước, không thành đặc tả từng endpoint. Mỗi thay đổi dưới đây ghi mục ARCH bị sửa và nguồn.

## 1. Quyết định đã chốt (người dùng, 2026-12-05)

| # | Quyết định | Hệ quả trong ARCH |
|---|---|---|
| Q1 | Build bằng **Gradle**, Spring Boot **theo code** (4.2.0), package gốc **`vn.ishare`** | §4.1, §5.1, §5.3 (cây mẫu), §5.4 mục 6, §5.22 (lệnh chạy), §11, Phụ lục A/B, ADR-002 (cây mẫu) |
| Q2 | **Bỏ RabbitMQ** khỏi `build.gradle` | ARCH đã ghi "không dùng message broker"; chỉ sửa code |
| Q3 | Việc chạy lâu (gọi AI) **chuyển sang job**, không giữ request chờ | §5.5, §5.11, §5.19, §5.20, §8.2, §9 #9 — xem mục 3.C |
| Q4 | Mã lỗi **chỉ thêm khi thật sự cần** (frontend phải xử lý khác đi). Còn lại dùng mã chung | §6.5 thêm quy tắc chọn mã |
| Q5 | Frontend: **màn hình xử lý lỗi trước**, lỗi không được xử lý mới rơi xuống `AppGate` | §6.5, §7.3, §7.4 |
| Q6 | Giới hạn tần suất FR đã chốt: **đếm từ DB** khi DB có sẵn dữ liệu; còn lại đếm trong bộ nhớ | §5.7.5, §6.10, §10 A-07 |
| Q7 | **Lớp entity được import trực tiếp xuyên module** (coi như dữ liệu dùng chung). SQL chỉ đọc xuyên module được duyệt | §5.1, §5.3, §5.4 mục 2 và 4, §5.6, §5.23, §9 #3, ADR-001 quy tắc 3, ADR-002 |

## 2. Chi tiết quyết định (2026-12-05)

| # | Nội dung | Chốt |
|---|---|---|
| X1 | Phạm vi của Q7. ARCH v0.4 cấm import entity xuyên module (§5.4 mục 4, §5.23): mọi lần đọc đi qua service của module sở hữu, trả record | Module khác được **import entity và đọc** (JPQL join, projection, `@ManyToOne` chỉ đọc). **Ghi** vào bảng vẫn chỉ qua service của module sở hữu, để luật nghiệp vụ không bị lách |
| X2 | Chu kỳ job (FR không quy định thời gian; FR-M13 chỉ quy định 5 giây chờ mỗi lần gọi AI và 1 lần thử lại sau 2 giây) | `PostScanJob` 5 giây (tác giả đang chờ; gồm cả quét lại khi sửa bài theo BR-M03-26). `CommentScanJob` 30 giây (bình luận đã hiện, FR-M08-08.02 cấm quét lúc đăng). `EmbeddingJob` 1 phút (chỉ ảnh hưởng tìm ngữ nghĩa bài mới). Mọi job `fixedDelay`, một instance, truy vấn chọn việc có chỉ mục |
| X3 | Sửa lỗi quyền Mod/Admin bị trễ tới 1 giờ (mục 3.D) | Đồng ý: đọc vai trò hiện tại từ DB ở cổng chặn cho `/mod/**`, `/admin/**` |

Lần rà soát ARCH theo toàn bộ FR (16 module) đã xong; 68 dòng của `review-v0.5/ARCH-FR-review-G1..G4.md` và các ghi chú nhỏ đã gộp, bỏ trùng thành mục 3.H.

## 3. Danh sách thay đổi

### A. Công nghệ và nền tảng

| # | Mục ARCH | Hiện tại | Sửa thành | Nguồn |
|---|---|---|---|---|
| A1 | §4.1 Build | Maven, "Gradle cũng được" | Gradle (Kotlin hay Groovy theo code hiện có) | Q1 |
| A2 | §4.1, §10 A-08 | Spring Boot 4.1.x, cân nhắc 4.2 | 4.2.0 theo `source/backend/build.gradle`; đóng A-08 | Q1 |
| A3 | §5.1, §5.3, §5.4, Phụ lục A/B, ADR-002 | `com.ishare.*` | `vn.ishare.*` | Q1 |
| A4 | §5.22 | `mvn spring-boot:run` | `./gradlew bootRun` | Q1 |
| A5 | Code `build.gradle` | Có `starter-rabbitmq`, `starter-security-oauth2-client` | Bỏ cả hai. Google dùng ID token (§9 #7), không cần OAuth2 client kiểu chuyển hướng | Q2, báo cáo M01 C5 |

### B. Ranh giới module và dữ liệu

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| B1 | §5.1, §5.4 mục 2 và 4 | Entity import được xuyên module để đọc. Ghi chỉ qua service của module sở hữu (theo X1) | Q7 |
| B2 | §5.6, §9 #3 | Đổi từ "đề xuất" thành "đã chốt": các class SQL chỉ đọc của `discovery` và `statistics` | Q7, A9 |
| B3 | §5.23 ArchUnit | Bỏ luật "không truy cập entity của module khác". Giữ luật "không truy cập repository của module khác để ghi" và luật không vòng phụ thuộc giữa service | Q7 |
| B4 | ADR-001 quy tắc 3, ADR-002 | Ghi addendum cho Q7 | Q7 |
| B5 | §5.7, Phụ lục A | Giữ `moderation_logs` ở `common`. Sửa DB-CODE-MODULES 0.1 cho khớp | M08 C7 |

### C. Tác vụ nền và giao dịch (Q3)

Mô hình mới: request chỉ ghi trạng thái "cần làm" rồi trả về. Job đọc trạng thái đó, gọi AI ngoài giao dịch, rồi áp kết quả trong giao dịch riêng có kiểm trạng thái để chạy lặp an toàn. Vẫn không dùng event hay `@Async` (ADR-002).

| # | Việc | Hiện tại | Sửa thành | Nguồn |
|---|---|---|---|---|
| C1 | Quét bài khi gửi | Quét ngay trong request, chờ tới khoảng 12 giây. `PendingScanJob` 1 phút chỉ là lưới an toàn | `submit` lưu PENDING rồi trả ngay. `PostScanJob` (theo X2) quét và áp kết quả, gọi `AiFindingsService` và M07, rồi đẩy SSE `post.scan-completed` cho tác giả. Admin được miễn quét hoặc AI tắt thì vẫn đăng ngay trong request | Q3; SC-M03-004; M03 C3 |
| C2 | Quét bình luận theo tốc độ | `onReply`/`scanThread` có thể chạy trong request | Request chỉ lưu bình luận, hiện ngay. `CommentScanJob` chọn các luồng vượt ngưỡng chưa quét | Q3; FR-M04-02.02; M04 C-01 |
| C3 | Embedding sau đăng | Gọi trực tiếp sau commit + `EmbeddingRetryJob` 10 phút | Chỉ đánh dấu `needs_embedding`. `EmbeddingJob` chạy theo chu kỳ ngắn. Bỏ lời gọi sau commit | Q3 |
| C4 | Giữ đồng bộ | — | Gợi ý Topic (người dùng bấm và chờ, có thời gian chờ) và embedding câu truy vấn khi tìm kiếm giữ đồng bộ, vì kết quả cần ngay trên màn hình | FR-M05-02, FR-M06 |
| C5 | §5.5 đoạn "Sau commit", §8.2, §9 #9, §5.20 | Viết lại theo C1–C4, cập nhật bảng job | Q3 |

### D. Bảo mật và phân quyền

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| D1 | §5.7.3, §6.7 | `AccountGate.check` trả thêm **vai trò hiện tại** từ DB (đã có cache ngắn theo userId; xóa cache khi đổi vai trò như khi đổi trạng thái). Với `/mod/**` và `/admin/**`, `RequestGateFilter` xét quyền theo vai trò này, không theo claim trong JWT. Lệch thì trả 403 và frontend gọi refresh để lấy token mới. `CurrentUser.role` lấy từ kết quả gate | BR-M10-08; M05 mâu thuẫn 4; X3 |
| D2 | §5.7.3 | Cổng bảo trì áp cả request chưa đăng nhập tạo tài khoản (`/auth/register`, `/auth/google`) | FR-M01-01.12; M01 C2 |

### E. Hợp đồng HTTP chung và frontend

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| E1 | §6.5 | Quy tắc chọn mã: dùng mã chung (`VALIDATION_FAILED`, `NOT_FOUND`, `FORBIDDEN`, `CONFLICT`, `RATE_LIMITED`) trừ khi frontend phải làm khác. Mỗi mã riêng ghi lý do frontend cần | Q4 |
| E2 | §6.5, §7.3 `apiFetch`, §7.4 `AppGate` | Thứ tự xử lý lỗi: `TOKEN_EXPIRED` (refresh) → màn hình gọi tự xử lý (`onError` của mutation hoặc query) → `AppGate` cho mã toàn hệ thống (bảo trì, bị ban, onboarding, chính sách). `UNAUTHENTICATED` trong mutation không tự chuyển trang, để màn hình giữ bản nháp | Q5; M04 C-03; M06 mâu thuẫn 6 |
| E3 | §5.7.1, §6.5 `FEATURE_DISABLED` | Cổng cờ có ngoại lệ ADMIN cho Chat và Group. Câu thông báo theo ngữ cảnh ("Hệ thống đang bận…" cho chat) | FR-M16-15; M16 mâu thuẫn 2 |
| E4 | §5.7.5, §6.10, §10 A-07 | Tách hai loại giới hạn: (a) giới hạn nghiệp vụ đếm từ DB: chat 30 tin/60 giây theo (người gửi, cuộc) trên `messages.sent_at`; gửi lại email 60 giây trên `magic_links.sent_at`; (b) giới hạn chống lạm dụng trong bộ nhớ: tìm kiếm, gợi ý Topic. Đóng A-07 phần chat | Q6; FR-M16-05.05; M01, M16 |
| E5 | §6.8 Upload | Thêm tải tệp tạm `POST /api/v1/attachments` trả `uploadId`. Lưu bài mang `attachments {keep[], add[uploadId]}`. Bỏ `POST /posts/{id}/attachments` | SC-M03-001 E4, E7; M03 C1 |
| E6 | §6.9 SSE | Thêm `post.scan-completed` (C1). Thêm `pushRecalled` vào `ChatRealtime` | C1; M16 mâu thuẫn 5 |

### F. Theo module

| Module | Mục | Thay đổi | Nguồn |
|---|---|---|---|
| user | §5.8, §6.6, §7.5.1 | `/auth/google` hai pha: email mới chưa đồng ý → `SIGNUP_CONSENT_REQUIRED`, không ghi gì; gửi lại kèm `acceptedPolicyVersionId` thì tạo tài khoản. Thêm `GoogleSignupConsentDialog` | FR-M01-04.07/12/13; M01 C1 (đã chốt) |
| user | §5.8 | `resend(userId)` → `resend(email)` (bước 1 chưa có phiên) | M01 C3 |
| user | §5.8 | `PUT /me/setup` nhận multipart có avatar tùy chọn | SC-M01-001 E36/E37; M01 C4 |
| post | §5.9, §5.11 | `AiService.scan` nhận tiêu đề, chữ, poll và ảnh (không gửi tài liệu) | FR-M13-02.01; M03 C4 |
| post | §5.11 | `GroupPostPolicy` thêm `evaluate()` trả ngữ cảnh đăng bài và `canComment()` | M03 C5; M04 A-10 |
| post | §5.11 | `submit`, `create` (bình luận) trả record kết quả thay vì `void`/`long` | M03; M04 C-02 |
| post | §5.11 | Sửa `delete` bình luận: xóa mềm theo FR-M04-05, không "xóa hẳn" | M04 C-04 |
| post | §5.11, §7.5.3 | `PostDetail` thêm `commentPermission` | M04 A-05 |
| post | §5.11 | Thêm `resolveFlag(...)` (FLAGGED → NORMAL/HIDDEN) và `restoreAiHiddenComment(...)`; bỏ tham số `ViolationCategory` khỏi lệnh ẩn của Mod | M08 C4, C12 |
| topic | §5.10, §7.5.2 | `enable(actorId, tagId, reason)`; Admin ghi qua `AuditService.both`; lệnh trả view của Tag | FR-M05-10.06; FR-M10-14; M05 mâu thuẫn 1–3 |
| chat | §5.14 | Sửa câu "chỉ thành viên ACTIVE": người gửi là thành viên hiện tại; 1-1 chỉ chặn khi người kia DELETED | SC-M16-004 E6/E8 |
| administration | §5.15.1, §7.5.7, §8.4 | Mỗi biện pháp là một lệnh riêng, commit khi vụ còn mở (`content-hide`, `flag-review`, `warnings`, `bans`, `group-moderation`). `conclude` chỉ nhận kết luận và lý do. Thông báo chi tiết cho người bị báo cáo gửi lúc kết luận, không lúc ẩn | SC-M08-004; M08 C1, C6 (đã chốt) |
| administration | §5.15.2 | Cảnh cáo khi người bị xử lý đã HEAVY: commit cờ "yêu cầu ban" của vụ rồi trả 409, không tự ban | FR-M08-10.10, FR-M08-14.11; M08 C2 |
| administration | §5.15.1 | `targetConcentration(reporterId, target)` theo cặp; xem chi tiết vụ thì làm mới mốc giữ của người giữ; hàng chờ dùng `PageResponse` | BR-M08-19; FR-M08-03.08; M08 C3, C5, C13 |
| administration | §5.8, §5.12 | `AccountService.getWarningStatusForUpdate`; `GroupRef` thêm `ownerId` | M08 C9, C11 |
| discovery | §5.16, §7.5.8 | `suggest(q, viewer)`: khớp mọi vị trí, bỏ dấu, gần đúng; thành viên thấy nhóm Private của mình | BR-M06-09/25 |
| discovery | §5.16 | Lần tìm đầu: một lệnh trả lô bài đầu và tên thực thể, tính **một** lượt; cuộn dùng cursor, không tính lượt. Guest luôn full-text; trần 120 chỉ khi có chữ; HEAVY × 0,5 chỉ khi sắp Liên quan. Cursor tìm kiếm chốt danh sách id ứng viên | SC-M06-002/003 |
| discovery | §5.9, §5.16 | `embedQuery(q)` không ghi `ai_decision_logs`, không lưu truy vấn | FR-M13-08.01; RULE-M06-002 |
| discovery | §5.16, §6.1 | Đường dẫn Trending thống nhất `/trending/posts|topics|tags`; Topic/Tag phân trang 20; thêm bộ nhớ đệm snapshot ghim theo `computedAt` cho một lượt xem; ghi luật hòa điểm; thứ hạng tính lúc đọc | FR-M14-02.10; SC-M14-001/002; DB-M14 DD-M14-02 |

### H. Phát hiện khi rà theo FR

Gộp từ `review-v0.5/ARCH-FR-review-G1..G4.md` (G1 17, G2 17, G3 20, G4 14 dòng) và ghi chú nhỏ. Cột "Nguồn" ghi FR chính và dòng review (ví dụ G3-11). Dòng trùng đã nhập: thời hạn job (G1-1/2, G3-11), cổng chặn (G1-4/5/7 với D1, D2), khiếu nại bài bị AI từ chối (G2-2, G3-6), đọc nội dung theo ngữ cảnh kiểm duyệt (G2-3, G3-5), cổng cờ tính năng (G3-3, G4-1 với E3), quy tắc hiển thị (G1-9a, G4-4).

**Chung: cổng chặn, job, quy tắc hiển thị, cờ tính năng**

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| H1 | §5.7.3, §6.6 | `AccountGate.check(userId, sessionId, path)` kiểm thêm phiên (`sid`) còn hiệu lực; phiên thu hồi/hết hạn → 401 `UNAUTHENTICATED`. Cache ngắn theo userId, xóa khi `revoke*`, đổi trạng thái, đổi vai trò (nhập D1) | FR-M01-09.03, 10.02; G1-4 |
| H2 | §5.7.3, §5.8 | Bảo trì: ngoài D2, `login`, `loginWithGoogle` (tài khoản có sẵn), `rotate`, `reset`, `reactivate` ném `MAINTENANCE` sau khi xác thực nếu vai trò ≠ ADMIN | FR-M01-05.19; G1-5 |
| H3 | §5.7.3, §5.15.3, §7.4 | Bảng allowlist theo `GateDecision` (BANNED, ONBOARDING_REQUIRED, POLICY_CONSENT_REQUIRED). Thêm `GET /me/ban` (`administration.appeal`) trả lý do, loại, `endsAt`, `appealDeadline`, `canAppeal` cho `BannedPage` | FR-M01-05.05–09, 16.03; G1-6, G1-7, G3-7 |
| H4 | §5.15.2, §5.20, §5.7.3 | `SanctionExpiryJob` 1 phút. Kiểm lúc đọc: gate coi ban tạm `ends_at ≤ now` là hết hiệu lực; `UserRestriction` coi `probation_ends_at ≤ now` là đã giảm mức | FR-M01-05.17, FR-M08-12; G1-2, G3-11 |
| H5 | §5.8, §5.20 | `AccountLifecycleJob` 1 phút theo `deactivation_ends_at`; cảnh báo 24 giờ trước, gửi một lần (cột mốc đã cảnh báo); `reactivate` và cổng đăng nhập tự so `deactivation_ends_at` với `now` | FR-M01-12.01/05, 11.05; G1-1 |
| H6 | §5.19 Account, §5.20 | Thứ tự xóa tài khoản trong `AccountWorkflowService.deleteExpired` (một giao dịch): `markDeleted` (PII, phiên, magic link, mã) → `FollowService.removeAllOf` → `BookmarkService.removeAllOf` + `removeByPostAuthor` → `OwnerSuccessionService`; sau commit xóa ảnh Cloudinary. `PostPurgeJob` gọi `BookmarkService.removeByPost` | FR-M01-12.02/08, FR-M02-07.06; G1-3 |
| H7 | §5.8, §5.11 | Bài ẩn khi tác giả DEACTIVATED **hoặc** DELETED. `UserQueryService.publicAuthor(summary, viewer)` thay tên/avatar ở backend; Mod/Admin thấy tác giả DEACTIVATED thật | FR-M01-13, BR-M01-41; G1-9 |
| H8 | §5.11, §5.16 (mới `VisiblePostSql`, `FollowingScopeSql`) | Một đoạn SQL dùng chung cho Search/Feed/Trending; đọc bảng nhóm trực tiếp, không qua SPI, không phụ thuộc GROUP_ENABLED. Phạm vi từng tab. Snapshot chỉ ghim id + thứ tự, lọc lại mỗi trang | FR-M14-04, FR-M06-02; G4-4 |
| H9 | §5.5, §5.7.1, §5.11, §5.12, §5.17, §8.3 | Mở rộng E3 cho Chat, Group, Gamification. `requireOn` chỉ ở điểm vào người dùng (controller group; điểm chạm bài nhóm; upvote; `/leaderboards`), bỏ qua khi vai trò hiện tại là ADMIN. Không đặt cờ trong service gọi từ `administration`/`workflow`/job. Bỏ `NoGroupPostPolicy`. Điểm, huy hiệu, `LeaderboardJob`, `/users/{u}/rewards` không chịu cờ | FR-M11-17, FR-M12-08; G3-3, G4-1 |
| H10 | §5.20 | `PostPurgeJob` mỗi giờ; `restore` và tab "Đã xóa" dùng `deleted_at + 7×24h > now`, không dựa cờ | FR-M03-16; G2-9 |

**user, interaction, notification**

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| H11 | §5.8 | `updateProfile(userId, ProfileUpdate)` gồm `username`; PATCH: vắng = không đổi, `gradeLevel: null` = bỏ chọn | FR-M01-03.15, FR-M02-03; G1-8 |
| H12 | §5.8 | `ResetRequestOutcome requestReset(email)` → `SENT_OR_UNKNOWN`, `GOOGLE_ACCOUNT`, `DEACTIVATED`; 200 kèm `outcome` | FR-M01-09.13–15; G1-10 |
| H13 | §5.8 | `login` với DEACTIVATED: từ chối, giữ trạng thái, trả gợi ý `/reactivate`. Gửi lại mã kích hoạt 60 giây đếm từ `reactivation_codes.sent_at` (nhóm DB của E4) | FR-M01-05.04, 11.09; G1 ghi chú |
| H14 | §5.13 | `listMine` trả `CursorPage<BookmarkItem{postId, savedAt, post \| null}>` | FR-M02-07; G1-11 |
| H15 | §5.13 | `counts`, `followers`, `following` chỉ tính ACTIVE; hồ sơ DEACTIVATED/DELETED → `NOT_FOUND` | FR-M02-02, BR-M02-27; G1-12 |
| H16 | §5.18 | Cửa sổ gộp upvote = `occurred_at + 5 phút`, không kéo dài; sắp theo `last_updated_at`, cursor `(last_updated_at, id)` | FR-M07-02.03/04; G1-13 |
| H17 | §5.18, §5.19 Chat | Đọc trạng thái tắt: `GET /posts/{id}/mute`, `GET /me/notification-settings`, `ConversationView.muted`. Rời/bị xóa khỏi nhóm chat → `MuteService.unmuteConversation` cùng giao dịch | FR-M07-09; G1-17 |
| H18 | §5.14, §5.18, §6.9 | `ChatQueryService.unreadConversationCount`; `GET /notifications/chat-unread-count` không chịu cờ CHAT; `notification.chat` mang `unreadConversations` | FR-M16-07.10, 15.07; G3-13 |
| H19 | §5.18 | Luật chung của `notify`: không báo người gây sự kiện, không báo DELETED, vẫn báo BANNED/DEACTIVATED; NEW_FOLLOWER một lần mỗi cặp | FR-M07-02.25–27, 01.10; G1 ghi chú |

**post, topic, ai**

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| H20 | §5.11, §5.20 | Quét lại khi sửa: cột `posts.rescan_requested_at`; `update` bài PUBLISHED và `unhide` khi `is_edited_while_hidden` đặt cột (trừ Admin, AI tắt). `PostScanJob` chọn cả bài này; áp kết quả có kiểm `rescan_requested_at`/`updated_at`; ≥ 0.5 → FLAGGED + `AiFindingsService`; lỗi/AI_OFF giữ nguyên; luôn xóa cột | FR-M03-05, BR-M03-26; G2-1 |
| H21 | §5.11, §5.15.3 | Khiếu nại bài bị AI tự từ chối: `AppealTarget.POST_AI_REJECTION`; `PostModerationService.publishAfterAppeal(postId, rejectedAt)` chỉ áp khi bài còn REJECTED đúng lần đó; áp `GroupPostPolicy.evaluate` như kết quả sạch, không quét lại; workflow chạy luồng xuất bản | BR-M03-46, FR-M09-08.12; G2-2, G3-6 |
| H22 | §5.11, §5.15, §7.5.3 | Đọc theo ngữ cảnh: `PostQueryService.getForModeration(kind, id)` chỉ `administration` gọi sau khi kiểm vụ/khiếu nại; `/mod/reports/{id}`, `/mod/appeals/{id}`, `/appeals/{id}` nhúng nội dung. Tác giả xem bài của mình ở trạng thái bất kỳ qua `GET /posts/{id}/review` (`PostReviewPage`). `getDetail` trả 404 với bài xóa hẳn và với Mod/Admin mở thẳng bài DRAFT/REJECTED/HIDDEN/DELETED | FR-M03-07, FR-M08-04, FR-M09-06; G2-3, G3-5 |
| H23 | §5.11, §7.5.3 | `PostModerationService.setLockLevel(actorId, postId, level)` + `PUT /mod/posts/{id}/lock`; tác giả gặp `locked_by = MOD` → `POST_LOCKED` | FR-M03-14; G2-4 |
| H24 | §5.11, §5.19 | `PollService.addOption` + `POST /polls/{id}/options`; `close` đi qua `ContentWorkflowService.closePoll` để gửi POLL_ENDED | FR-M03-09; G2-5 |
| H25 | §5.10, §7.5.2 | `POST /posts/{id}/topic-suggestions {title, contentText}`; lưu `content_hash`; `recordFeedback(postId, finalTopicIds, hash)` khi `submit` và khi `update` bài đã gửi; bỏ `markSuggestionOutdated` | FR-M05-02; G2-6 |
| H26 | §5.11 | `update` ghi `post_revisions` cho REJECTED, PUBLISHED, HIDDEN; PENDING, DELETED, `mod_state = HIDDEN` → `POST_NOT_EDITABLE` | FR-M03-11; G2-7 |
| H27 | §5.11 | `softDelete` lưu trạng thái trước, xóa cờ hàng chờ/người giữ; `restore` kiểm hạn và `mod_state ≠ HIDDEN`, PENDING → DRAFT; áp kết quả quét bỏ qua bài đã xóa | FR-M03-15/16; G2-8 |
| H28 | §8.2 | `AI_OFF` lúc job chạy với bài PENDING = như lỗi: vào hàng chờ Mod/nhóm, không tự đăng | BR-M03-21; G2-10 |
| H29 | §5.11, §5.7.2 | `CommentView.placeholder` (gốc đã xóa/ẩn còn trả lời hiển thị), `repliedTo` dựng lúc đọc; cursor Top `(score, time, id)` | FR-M04-01; G2-11 |
| H30 | §5.11 | `PostDraft.poll` chỉ khi DRAFT; `vote` tập rỗng = bỏ phiếu, so `expires_at`, chặn FULLY_LOCKED, kiểm `canView`/`canInteract` | FR-M03-08; G2-12 |
| H31 | §5.9 | Chỉ ghi `ai_decision_logs` cho quét, embedding bài, gợi ý Topic; một bản ghi mỗi lời gọi logic; không ghi khi `AI_OFF`; quét luồng ghi mỗi bình luận một bản ghi | FR-M13-08; G2-13 |
| H32 | §5.9, §5.11, §6.5 | Tóm tắt đồng bộ; `summarize(postId, title, contentText)`, bản lưu 24 giờ; kiểm `canView`, đăng nhập, ≥ 300 từ; AI tắt/lỗi → 503 `AI_UNAVAILABLE`; `PostDetail.summarizable` | FR-M13-06/07; G2-14 |
| H33 | §5.11 | `submit` cũng kiểm `canCreatePost()` | FR-M03-04.10; G2-15 |
| H34 | §5.10 | `changeByModerator(..., reason)`; Admin ghi `AuditService.both` | FR-M05-11.07; G2-16 |
| H35 | §5.11, §5.20 | `CommentScanJob` chỉ gửi bình luận chưa quét với nội dung hiện tại, chưa xóa, NORMAL, tác giả khác ADMIN. Bước áp kết quả trừ điểm cùng giao dịch khi AI ẩn ≥ 0.9; 0.5–< 0.9 (ẩn + mục AI) chỉ trừ khi Mod kết luận giữ ẩn vì vi phạm | BR-M04-12, FR-M12-02.20–22; G2-17, G4-12 |
| H36 | §5.11 | `UpvoteService.toggle`: bình luận xét khóa của bài cha; FULLY_LOCKED chặn cả rút; kiểm `canView` và bình luận còn hiển thị | FR-M12-01.10–12; G4-13 |
| H37 | §5.20 | `EmbeddingJob` bỏ lượt khi `isAiOn(AI_SEARCH)` sai, giữ `needs_embedding` | BR-M10-16; G1 ghi chú |

**administration, group**

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| H38 | §5.11 SPI, §5.12 | Nghĩa từng hàm `GroupPostPolicy`: `canView` false khi nhóm xóa/HIDDEN; `canInteract(viewer, group, action)` (LOCKED chặn COMMENT/UPVOTE/POLL_VOTE, cho BOOKMARK/REPORT); `canSeeAnonymousAuthor` gồm MODERATOR+; thêm `canEditOwnContent`. `GET /group-invites/{code}` | FR-M11-16, FR-M08-18; G3-15 |
| H39 | §5.15, §7.5.7 | Thao tác trực tiếp: `POST /mod/users/{id}/unban`, `/mod/warnings/{id}/remove`, `/mod/groups/{id}/unlock`; `ModUserSanctionsPage` `/mod/users/:id` | FR-M08-15, 11; G3-4 |
| H40 | §5.15.3 | Hạn khiếu nại cảnh cáo = `issued_at + probationFor(level_after)`, cố định; nhánh `POST_AI_REJECTION`; API trả `appealDeadline`, `appealable` | FR-M09-01.13, BR-M09-04; G3-7 |
| H41 | §5.15.3 | Bỏ "chuyển Admin". `AppealAccess.canHandle(viewer, appeal)` theo người ra biện pháp và `role_at_action`; dùng ở queue, claim, chi tiết, conclude; lọc theo loại | FR-M09-03, 05 (bỏ); G3-8 |
| H42 | §5.15.1 | `AiFindingsService.apply(ScanFinding)` theo bảng (điểm, loại, vai trò tác giả, mức cảnh cáo): mục AI vào vụ, `warnByAi`, đánh dấu yêu cầu ban, mục cho Admin khi tác giả là Mod | FR-M08-09, 14.11; G3-9 |
| H43 | §5.15.1 | `queue`, `claim`, chi tiết ẩn vụ của chính người xem; vụ nhắm Mod chỉ Admin; `CaseRow.heldByOther`, `banRequested` | FR-M08-02/03; G3-10 |
| H44 | §5.7.8, §5.15, §5.14, §5.12 | Chỉ mục duy nhất một phần cho các luật "chỉ một" (vụ OPEN, báo cáo theo vụ, khiếu nại theo biện pháp, yêu cầu PENDING chat/nhóm); khóa dòng `conversations` khi thêm người; vi phạm → 409 `CONFLICT` | FR-M08-01, FR-M09-01, FR-M16-08; G3-12 |
| H45 | §5.15.2 | `overturn` có điều kiện; "đi kèm cùng lần gỡ" = cùng `case_id` hoặc cùng `post_id` + `rejected_at`; bỏ qua nếu có khiếu nại riêng bị từ chối; không hiện lại bình luận | FR-M09-08; G3-16 |
| H46 | §5.15.4 | Nhật ký Mod luôn lọc `actor = mình`; thao tác Mod khác chỉ xem qua chi tiết khiếu nại | FR-M08-17; G3-20 |
| H47 | §5.15.4 | Đề xuất: kiểm người nhận, chuyển đề xuất PENDING cùng loại sang EXPIRED, hết hạn 7 ngày tính lúc đọc/ghi (không job); `notification` được đọc `Proposal` (Q7) | FR-M10-02/03, BR-M10-07; G1-14 |
| H48 | §5.15.4 | Sửa banner xóa `banner_dismissals` của banner đó; Guest lưu đã đóng ở `localStorage` | FR-M10-13.07/08; G1-15 |
| H49 | §5.15.4, §5.8 | `GET /admin/logs?actor=&action=`; `search` dùng bộ khớp unaccent + trigram; `UserAdminView.isRoot` | FR-M10-15, 01; G1-16 |
| H50 | §5.12, §5.7.5 | Tạo nhóm 5/24 giờ trượt đếm từ `groups` (kể cả đã xóa) → bỏ khỏi giới hạn trong bộ nhớ | FR-M11-01, BR-M11-03; G3-14 |
| H51 | §5.12 | `updateSettings` sang "vào ngay" nhận mọi yêu cầu chờ, trả danh sách để workflow báo; `block` chuyển yêu cầu chờ sang REJECTED | FR-M11-02.14, 07.03; G3-18 |

**chat**

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| H52 | §5.14, §5.20 | `GroupChatAdminService.releaseApproval`; `ChatAdminRecoveryJob` (1 giờ, chạy cả khi CHAT tắt) bắt 3 nguồn "Admin nhóm chat không thể khôi phục"; không tự chuyển quyền | FR-M16-17, 13.03; G3-1 |
| H53 | §5.14, §7.5.6 | `transferAdmin`; `addMember` → `ADDED \| PENDING`; `inviteCode` trong `GET /conversations/{id}`; `requestJoinByLink` → `JOINED \| PENDING`; Admin rời khi còn người → 409 `CHAT_ADMIN_TRANSFER_REQUIRED` | FR-M16-08, 13, 16; G3-2 |
| H54 | §5.14 | Thành viên cũ: `inbox`, `history`, số chưa đọc cắt theo `left_at`; `readOnly`; SSE chỉ tới thành viên hiện tại | FR-M16-03, 04.10; G3-17 |
| H55 | §5.14, §8.5 | `markRead` không lùi mốc; `send` đưa mốc người gửi tới tin vừa gửi; frontend bỏ popup khi đang mở đúng cuộc | FR-M16-07, 04.09; G3-19 |

**statistics, discovery**

| # | Mục ARCH | Sửa thành | Nguồn |
|---|---|---|---|
| H56 | §5.17, §5.8 | `LeaderboardJob`: công thức điểm chu kỳ, loại HEAVY/BANNED/DEACTIVATED/DELETED khi tính, `RANK()`, chốt kỳ vừa kết thúc theo `expectedStart`, một giao dịch, cron `0 0 * * * *`; `earned_titles` duy nhất (user, week). `isHiddenFromLeaderboard` thêm DEACTIVATED | FR-M12-04/05; G4-2 |
| H57 | §5.17, §5.19 | Mọi lệnh tăng `total_points` gọi `checkThresholds` với tổng mới; `int addPoints` (RETURNING); `earned_badges` duy nhất, `ON CONFLICT DO NOTHING` | FR-M12-03; G4-3 |
| H58 | §5.17, §7.5.9 | `get(period, grade?, cursor)` 20 dòng; lọc Lớp/Khối đánh lại hạng; ẩn người bị loại sau chốt không đánh lại; DELETED hiện mờ | FR-M12-06; G4-6 |
| H59 | §5.17 | `RewardView{totalPoints, badges, weeklyStar}`; DELETED → huy hiệu rỗng | FR-M12-03.06, 05.12; G4-7 |
| H60 | §5.7.6, §5.17 | `StatPeriod` biên khoảng, đơn vị cột, cột trống = 0 | FR-M15-01..03; G4-9 |
| H61 | §5.17 | Bảng nguồn từng chỉ số thống kê (gỡ ban = `moderation_logs` UNBAN…) | FR-M15; G4-10 |
| H62 | §5.16, §7.5.8 | Feed: cursor keyset `(published_at, id)`; `GET /feed/new-count?tab=&after=` và `GET /feed?tab=&after=` (trần 200) | FR-M14-08; G4-5 |
| H63 | §5.16 | Công thức tìm kiếm: liên quan ngữ nghĩa `(cos+1)/2`, full-text = tỷ lệ từ khớp (không `ts_rank`), tương tác log chuẩn hóa min–max trong tập ứng viên, luật hòa, `q` rỗng | FR-M06-02/04; G4-8 |
| H64 | §5.16 | Phạm vi Trending: `VisiblePostSql` ∩ (không nhóm ∪ nhóm Public); Tag không ACTIVE không điểm; chỉ ghi điểm > 0 | BR-M05-29, FR-M14-03; G4-11 |
| H65 | §5.16, §7.5.1 | `excerpt` 150 ký tự do backend cắt; đăng xuất xóa lịch sử tìm kiếm | BR-M06-18, 20; G4-14 |

**Quyết định thay cho câu hỏi nghiệp vụ (G2 Q1).** FR-M05-03.09 và BR-M05-27 cho thấy một cách hiểu rõ: ví dụ của BR-M05-27 ghi bài Y "vẫn hiện '#abc' như văn bản **cho tới khi được sửa**", kể cả sau khi Tag được kích hoạt lại. Câu này chỉ đúng nếu phần chữ được lưu cùng bài. Giả định: lưu tên các Tag bị vô hiệu hóa mà tác giả nhập vào cột `posts.inactive_tag_text`, hiện như chữ thường trên bài, không thành Tag; lần sửa bài sau tính lại từ ô Tag. Ghi ở ARCH §5.10 và `downstream-changes.md`.

### G. Tài liệu và code ngoài ARCH cần đồng bộ

Chi tiết từng thay đổi (cột, bảng, chỉ mục, nullability, lý do, nguồn) ở [review-v0.5/downstream-changes.md](review-v0.5/downstream-changes.md).

| Đối tượng | Thay đổi |
|---|---|
| ADR-002 | Package mẫu `vn.ishare`; addendum Q7; ghi rõ "việc chạy lâu dùng job" (Q3) — **đã làm** |
| ADR-001 | Addendum quy tắc 3 theo Q7 — **đã làm** |
| DB-M01, M03, M05, M07, M08, M09, M10, M11, M12, M16 | Theo `downstream-changes.md` |
| CD-M04/05/06/08/14/16 | Bảng đầu tài liệu ghi "Bản nháp 0.1" lệch front matter 1.0 → sửa bảng đầu |
| `source/backend/build.gradle` | A5 (bỏ RabbitMQ, OAuth2 client) và đối chiếu Java 25, Lombok, MapStruct, Flyway (ARCH §10 A-10) — làm ở nhánh code |
| Bàn giao UI (`docs/specs/design/`) | Danh sách ở mục 5 và `downstream-changes.md`, làm bằng skill `designing-ui` |

## 4. Giới hạn của lần rà soát

Các phát hiện đến từ 8 luồng. Các module chưa được thiết kế chi tiết (M02, M07, M09, M10, M11, M12, M13, M15) có thể còn chỗ ARCH lệch FR/SC mà lần này chưa thấy. Đề xuất: sau khi sửa v0.5, chạy skill cho các luồng chính của những module đó, hoặc đối chiếu nhanh từng mục §5 với FR tương ứng.

## 5. Sửa bàn giao UI (đi kèm, không thuộc ARCH)

`screen-inventory.md` dựa trên US 2026-11-02 và SC 2026-11-11, cũ hơn SC v1.5 (2026-11-29). Các chỗ đã biết:

| Màn hình | Sửa |
|---|---|
| SCR-M01-01/04 | Thêm hộp thoại đồng ý chính sách cho đăng ký Google |
| SCR-M01-02 | Bỏ link "Đổi email" |
| SCR-M03-01 | Sửa câu "warned: … không lưu, gửi được" theo FR-M03-04.10 |
| SCR-M03-01/02 | Trạng thái "Đang kiểm duyệt" sau khi gửi (theo C1) |
| SCR-M05-04 | Hộp thoại nhập lý do (tùy chọn), trạng thái đang xử lý và lỗi; định nghĩa cột "Số bài" |
| SCR-M14-01 | Component cho dòng Trending Topic/Tag |
| SCR-M16-02 | Artboard `banned` không khóa ô soạn; "đã bị thu hồi" thay "đã được thu hồi"; `MessageBubble` hiện trạng thái Đã gửi/Đã xem và avatar người đọc; bỏ tin hệ thống không có căn cứ FR |
| UI-KIT | `CommentComposer`/`Comment`: thống nhất props với code (`blockedReason`, `onSubmit`) |

## 6. Trình tự thực hiện

1. Người dùng duyệt kế hoạch này và trả lời X1–X3.
2. Sửa ADR-002, ADR-001 (addendum) và các mục chung của ARCH: §4, §5.1–5.7, §5.20, §5.22, §5.23, §6, §9, §10, §11. Nâng ARCH lên v0.5.
3. Sửa các mục module §5.8–5.19, §7.5, §8.
4. Đồng bộ DB/CD (mục 3.G).
5. Chạy tiếp skill `designing-class-diagrams` cho M04, M05, M06, M14, M16 theo ARCH v0.5. Cập nhật thiết kế M03 (đổi luồng quét sang job theo C1) và rà lại M01, M08 nếu chạm thay đổi.
6. Sửa bàn giao UI (mục 5) bằng skill `designing-ui`.
7. Sửa `build.gradle` ở nhánh code.

Bước 2 và 3 đã xong (ARCH v0.5, 2026-12-05).

## 7. Câu hỏi nghiệp vụ còn lại

Không có. Câu hỏi duy nhất từ lần rà (G2 Q1, phần chữ của Tag bị vô hiệu hóa) đã được quyết theo cách hiểu FR nêu rõ, ghi là giả định ở mục 3.H. Người dùng có thể đảo giả định này nếu ý định khác.
