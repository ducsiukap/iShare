# ADR-001: Chia hệ thống iShare thành các module code

**Trạng thái:** Accepted (cách chia module, xác nhận theo yêu cầu ngày 2026-12-01). Cập nhật giao tiếp nội bộ cho ARCH-001 v0.3 theo yêu cầu gọi trực tiếp. Mục 6 ghi các quyết định triển khai còn mở.
**Ngôn ngữ:** Tiếng Việt theo bản ADR gốc.
**Ngày:** 2026-12-01
**Người quyết định:** Phạm Văn Đức, Nguyễn Đức Đạt

---

## 1. Bối cảnh

- BA đã chốt 16 module nghiệp vụ M01–M16 (`module-registry.md`). MoSCoW: Must = M01–M10, M13 (11); Should = M11, M12, M16; Could = M14, M15.
- Stack: Java + Spring Boot, React + Vite (SPA), PostgreSQL + pgvector (DEC-137).
- Realtime dùng SSE với pub/sub in-memory, chỉ chạy 1 server instance (DEC-135). Không deploy ở MS1.
- Team 2 người, mỗi người nhận trọn FE + BE theo module.
- 16 module BA được chia theo góc nhìn nghiệp vụ. Khi chuyển sang code thì gặp ba vấn đề:
  - Một số module quá nhỏ (M02, M15).
  - Một số cặp module gọi qua lại chặt chẽ (M08 ↔ M09).
  - Một số hành vi rải ở nhiều module: upvote, follow, bookmark, @mention, audit log, upload.

Vì vậy cần một cách chia riêng cho code, đạt ba yêu cầu: ranh giới rõ, không có phụ thuộc vòng, và chia việc được cho 2 người.

---

## 2. Quyết định

### 2.1 Kiến trúc

**Modular monolith:** một ứng dụng Spring Boot duy nhất. Package cấp cao nhất chia theo module nghiệp vụ, không chia theo layer (controller/service/repository). Frontend chia `src/features/<module>` dùng cùng tên module với backend.

### 2.2 Danh sách module

| Package | Tên gọi | Nguồn BA | Nội dung chính |
|---|---|---|---|
| `common` | Nền dùng chung | — | Upload Cloudinary; SSE hub (notification + chat); gửi mail qua SMTP (hàng đợi thuộc notification, bảng notification_emails theo DB-SYS); rate limit; đọc config/feature flag/AI toggle; audit log append-only; hàng đợi claim 30 phút; tiện ích thời gian UTC+7; i18n |
| `user` | Tài khoản & Hồ sơ | M01, M02 | Đăng ký, đăng nhập, OAuth, session, account_state, profile. Lưu trạng thái hạn chế (warn level, ban) để module khác đọc |
| `topic` | Chủ đề & Tag | M05 (trừ Trending) | Danh mục Topic, Tag, gán Topic/Tag cho bài, gợi ý Topic (gọi `ai`) |
| `post` | Bài viết & Bình luận | M03, M04 | Post, comment, **upvote post/comment**, poll, attachment, lịch sử sửa, luồng pre-scan |
| `interaction` | Tương tác | Bookmark, Follow (đang rải ở M02, M03, M07) | Bookmark, follow (user/topic; DEC-215) |
| `group` | Nhóm | M11 | Group, thành viên, vai trò, join flow, hàng đợi pre-mod |
| `discovery` | Khám phá | M06, M14, Trending Topic/Tag của M05 | Search, Feed, Trending (Post/Topic/Tag), **gợi ý @mention** |
| `notification` | Thông báo | M07 (trừ Follow) | Thông báo in-app + email |
| `chat` | Nhắn tin | M16 | DM, Group Chat |
| `ai` | AI | M13 | Gọi OpenAI (moderation, embedding, topic suggestion), fallback, `ai_decision_log` |
| `administration` | Quản trị | M08, M09, M10 | Sub-package: `report`, `sanction` (warning/ban), `appeal`, `system` (phân quyền, màn hình config, xem audit log) |
| `statistics` | Thống kê | M12, M15 | Sub-package: `reward` (điểm, badge, leaderboard — mọi user xem) và `dashboard` (chỉ ADMIN) |

**Nguyên tắc cho `common`:** chỉ chứa phần kỹ thuật, không chứa luật nghiệp vụ.

### 2.3 Vị trí các hành vi dùng chung

| Hành vi | Đặt ở | Lý do |
|---|---|---|
| Upvote post/comment | `post` | Luật của upvote phụ thuộc hoàn toàn vào post/comment: FULLY_LOCKED chặn reaction (DEC-033), không được tự vote (DEC-120), sort comment "Top" theo upvote (DEC-042) |
| Bookmark, Follow | `interaction` | Nhiều module cùng đọc: feed, notification, trending, profile |
| Gợi ý @mention | `discovery` | Thứ tự ưu tiên following > cùng group > global (DEC-020) cần đọc follow và group; dùng chung pg_trgm với User search (DEC-053) |
| Trending Post, Topic, Tag | `discovery` | Đều tính điểm xếp hạng định kỳ (DEC-124, DEC-145) |
| Trạng thái hạn chế (warn level, ban) | `administration` ghi, `user` lưu, các module khác đọc từ `user` | `post` chặn đăng bài khi MEDIUM/HEAVY (DEC-079); BANNED vốn đã nằm ở account_state (DEC-018). Lưu ở `user` không làm thay đổi tính riêng tư của warn (DEC-079) |
| Audit log | `common` (ghi), `administration.system` (màn hình xem) | `topic` và `post` cũng ghi khi Mod đổi Topic/Tag hoặc vô hiệu hóa Tag (DEC-146) |
| Hàng đợi claim 30 phút | `common` | Report, appeal (`administration`) và pre-mod (`group`) cùng dùng (DEC-075, DEC-088, DEC-104) |
| Đọc config, AI toggle | `common`; màn hình chỉnh ở `administration.system` | Mọi module đều đọc (DEC-092, DEC-093) |
| Upload Cloudinary | `common` | Avatar, attachment, bằng chứng report/appeal (DEC-021, DEC-035, DEC-073, DEC-084) |

### 2.4 Phân tầng

| Tầng | Module |
|---|---|
| 1 | `common` |
| 2 | `user`, `ai` |
| 3 | `topic` |
| 4 | `post` |
| 5 | `group`, `interaction`, `chat` |
| 6 | `administration` |
| 7 | `discovery`, `notification`, `statistics` |

### 2.5 Quy tắc phụ thuộc

1. Module chỉ gọi trực tiếp module ở **tầng thấp hơn**, qua service public. Không gọi module cùng tầng, không gọi lên tầng trên.
2. Luồng cần cập nhật nhiều module đi qua `workflow` ở phía trên. Controller hoặc job gọi service điều phối, rồi service gọi trực tiếp interface của service phụ trách thao tác, theo ADR-002. Module thấp không gọi ngược lên. Package kỹ thuật này không sở hữu bảng hay nghiệp vụ, và được tạo khi có luồng cần dùng.
3. Không truy cập repository hay bảng của module khác. **Mỗi bảng thuộc đúng 1 module.**
4. Khi module tầng dưới cần hỏi thông tin của tầng trên, module tầng dưới định nghĩa interface và module tầng trên implement (dependency inversion). Hiện quy tắc này áp dụng cho `post` ↔ `group`: `group` gọi `post` để tạo, duyệt và ẩn bài trong nhóm; còn khi `post` cần hỏi quyền (ví dụ quyền xem bài trong group private) thì đi qua interface do `post` định nghĩa và `group` implement.
5. Trang ghép dữ liệu từ nhiều module (ví dụ profile gồm hồ sơ, điểm/badge, follower, bookmark) thì **frontend gọi nhiều API rồi ghép lại**. Backend không gọi chéo nhau chỉ để ghép trang.

### 2.6 Luồng liên module

Các module phối hợp bằng lời gọi service. Ví dụ `workflow` gọi `UpvoteService` lưu upvote, `PointsService` cập nhật điểm, `BadgeService` xét huy hiệu và `UpvoteBatchService` hoặc `NotificationService` lưu thông báo theo kết quả. Các ghi bắt buộc dùng cùng giao dịch. SSE tới trình duyệt sau commit theo DEC-135. Danh sách điểm vào và các service xem [ARCH-001 §5.19](../architecture/ARCH-001-kien-truc-va-skeleton.md#519-điều-phối-các-luồng-liên-module-bằng-lời-gọi-trực-tiếp).

---

## 3. Các phương án đã cân nhắc

| Tiêu chí | A. Giữ 16 module BA (1:1) | **B. Modular monolith, 11 module nghiệp vụ + common (12 package, chọn)** | C. Microservices |
|---|---|---|---|
| Độ phức tạp | Trung bình | Trung bình | Cao |
| Phụ thuộc vòng | Có (M08 ↔ M09; upvote/follow/@mention rải nhiều module) | Không (có phân tầng và điểm điều phối) | Tùy cách chia |
| Hợp với SSE in-memory 1 instance (DEC-135) | Có | Có | Không |
| Phù hợp 2 người, ~3 tháng | Được, nhưng nhiều module vụn | Tốt | Không |
| Truy vết về BA | Trực tiếp | Qua bảng 2.2 | Qua bảng mapping |

**A — Ưu:** khớp nguyên tài liệu BA. **Nhược:** M02, M15 quá nhỏ; appeal đảo ngược trực tiếp warning/ban (DEC-089) khiến M08 và M09 gọi qua lại; các hành vi dùng chung rải nhiều nơi gây phụ thuộc vòng.

**B — Ưu:** ranh giới rõ, không có vòng, chia việc theo module, vẫn truy vết được về BA. **Nhược:** luồng ghi nhiều module cần phối hợp giao dịch rõ ràng; `administration` và `post` khá lớn.

**C — Nhược:** SSE pub/sub in-memory chỉ chạy được 1 instance; MS1 không deploy; chi phí vận hành không xứng với quy mô team.

### Các biến thể đã cân nhắc trong phương án B

| Biến thể | Kết luận | Lý do |
|---|---|---|
| Tách `discovery` thành `search` + `feed` | Không tách | Stakeholder quyết định giữ `discovery` |
| Đặt upvote trong `interaction` | Không | Tạo vòng `post` ↔ `interaction` |
| Đặt gợi ý @mention trong `user` | Không | Tạo vòng `user` ↔ `interaction` / `group` |
| Đặt audit log trong `administration` | Không | `topic` và `post` cũng ghi audit log, sẽ tạo vòng |
| Tên module quản trị: `admin` / `management` / `moderation` | Chọn `administration` | `moderation` nghĩa hẹp, chỉ khớp M08 + M09 |

---

## 4. Hệ quả

**Dễ hơn**
- Chia việc cho 2 người theo module; mỗi module test độc lập được.
- Các module Should/Could (`group`, `chat`, `statistics`) có feature flag riêng (DEC-092), nên bật/tắt độc lập được.
- Theo dõi thứ tự xử lý và lỗi ghi từ một điểm điều phối.

**Khó hơn**
- Khi gom điểm và thông báo vào cùng giao dịch, lỗi ghi bắt buộc làm rollback toàn bộ lệnh.
- Debug một luồng xuyên nhiều module khó hơn gọi trực tiếp.
- `administration` và `post` lớn, phải giữ sub-package gọn gàng.

**Cần xem lại sau**
- Nếu sau MS1 cần chạy nhiều instance, phải thay SSE pub/sub in-memory (DEC-135). Ranh giới module không bị ảnh hưởng.

---

## 5. Việc cần làm

1. [ ] Rà lại data model theo module code: gán mỗi bảng cho đúng 1 module. Chú ý: bảng upvote → `post`; follow, bookmark → `interaction`; trạng thái hạn chế → `user`.
2. [ ] Tạo khung package backend và thư mục `src/features/<module>` ở frontend theo mục 2.2.
3. [ ] Chia module cho 2 người.
4. [ ] Thực hiện các luồng liên module theo ARCH-001 §5.19.

## 6. Điểm chưa chốt

- Có dùng Spring Modulith để kiểm tra ranh giới module hay không.
- Thứ tự triển khai các module (gợi ý: đi theo tầng, Must làm trước Should/Could).
- Cách tổ chức package nội bộ theo [ADR-002](ADR-002-four-layer-backend-modules.md).
- Ngoại lệ đọc SQL tại ARCH-001 mục 5.6. Xem [review và kế hoạch cập nhật](../architecture/ARCH-001-review-and-update-plan.md).

## 7. Addendum 2026-12-05 (ARCH-001 v0.5)

Người dùng chốt Q7 và X1 của [kế hoạch v0.5](../architecture/ARCH-001-v0.5-revision-plan.md). Quy tắc 3 ở mục 2.5 đổi như sau:

- **Đọc:** lớp entity được import xuyên module như dữ liệu dùng chung để đọc (JPQL join, projection, `@ManyToOne` chỉ đọc với `insertable = false, updatable = false`). Vẫn theo chiều phụ thuộc ở mục 2.4: chỉ đọc entity của module tầng thấp hơn.
- **Ghi:** mọi thao tác ghi vào một bảng vẫn chỉ đi qua service của module sở hữu, để luật nghiệp vụ không bị lách. Không dùng repository của module khác, không gọi setter trên entity của module khác. "Mỗi bảng thuộc đúng 1 module" giữ nguyên.
- **SQL chỉ đọc xuyên bảng** (`JdbcClient`) đã duyệt cho `discovery` (tìm kiếm, bảng tin, Trending) và `statistics` (bảng xếp hạng, thống kê Admin). Mỗi class ghi allowlist bảng/cột.

Mục 6 dòng "Ngoại lệ đọc SQL tại ARCH-001 mục 5.6" đã đóng. Kiểm bằng ArchUnit theo ARCH-001 §5.23.
