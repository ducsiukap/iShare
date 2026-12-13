# Kế hoạch — M05: Vô hiệu hóa và kích hoạt lại Tag

[Vietnamese Doc] Chờ người dùng xác nhận phạm vi và các quyết định ở mục 7 trước khi viết code.
Bám sát bộ thiết kế lớp `.agents/.gemini/system_analysis/output/class-design/M05-tag-enable-disable/` (`analysis-design.md`, `detail.md`, `report.md`), đã đối chiếu chéo với tài liệu nguồn (`FR-M05` v1.7, `US-M05`, `SC-M05`, 5 artboard `SCR-M05-04`, `downstream-changes.md`) và hiện trạng codebase `source/backend` + `source/frontend`.

---

## 1. Kết quả đối chiếu thiết kế `M05-tag-enable-disable` với nguồn và code thật

### 1.1 Đối chiếu với tài liệu nguồn (`FR-M05`, `US-M05`, `SC-M05`, `SCR-M05-04`) — **ĐÚNG & ĐỦ nghiệp vụ**

- **FR & BR:** Bao phủ đầy đủ `FR-M05-09.01`–`09.07`, `FR-M05-10.01`–`10.06`, `BR-M05-25` (không sửa/gộp/xóa Tag), `BR-M05-26` (giữ liên kết `post_tags`, ngừng hiện ở nơi công khai), `BR-M05-27` (kích hoạt lại không biến chữ nhập lúc vô hiệu thành Tag), `BR-M05-30`, `BR-M05-31`, `FR-M08-16.02`, `FR-M10-14.01/02/03/09`.
- **UC & SC:** Bao phủ đủ `UC-M05-009`, `UC-M05-010`, `UC-M05-023`, `AUT-M05-003`, `RULE-M05-002`, `NOTE-M05-02` (không tính lại Trending tức thời), `NOTE-M05-05` (lệnh lặp giữ trạng thái) và toàn bộ nhánh `SC-M05-007` (`M1–M2`, `E1–E6`) + `SC-M05-008` (`M1–M2`, `E1–E7`).
- **UI `SCR-M05-04`:** Khớp đúng 5 artboard bàn giao (`default`, `no-result`, `disable-dialog`, `disable-busy`, `disable-error`), cộng thêm 3 trạng thái suy đối xứng hợp lý cho lệnh **Kích hoạt lại** (`enable-dialog`, `enable-busy`, `enable-error`) và `loading` / `list-error`.
- **1 điểm lệch nhỏ nội bộ trong chính bộ thiết kế:** `analysis-design.md` (mục 2.3) có ghi tham số `TagStatus status` tùy chọn ở `listTags`, trong khi `detail.md` và artboard `SCR-M05-04` chỉ có `(query, page, size)`. Khi code bám theo `detail.md` và artboard (`query`, `page`, `size`).

### 1.2 Điểm cần thích nghi từ thiết kế (viết theo ARCH v0.5) sang codebase thực tế

Giữ nguyên 100% kiến trúc lớp, tên lớp và hành vi của `M05-tag-enable-disable/detail.md`; chỉ ánh xạ 6 điểm hạ tầng sau cho khớp đúng code đang chạy:

| # | Thiết kế `M05-tag-enable-disable` (ARCH v0.5) | Codebase thực tế hiện tại | Cách triển khai bám sát |
|---|---|---|---|
| 1 | `ProblemDetail` (RFC 9457) + `code` chuỗi (`VALIDATION_FAILED`, `NOT_FOUND`, `TOKEN_EXPIRED`) | `ApiResponse<T>(int code, String message, T data)` với `code` là mã HTTP số (`ApiExceptionHandler` không trả `ProblemDetail`) | Controller trả `ApiResponse<PageResponse<ModTagItemResponse>>` và `ApiResponse<TagResponse>` (kèm `Cache-Control: no-store`); FE phân nhánh theo `ApiError.status` (`400/401/403/404/500/503`) và `TransportError` (`NETWORK_ERROR`) |
| 2 | `AuditService.moderation(...)` và `AuditService.both(modEntry, adminEntry)` | `AuditCommandService` chỉ có `moderation(ModerationEntry)` và `admin(AdminEntry)` (không có `both`) | `TagServiceImpl` gọi `auditCommandService.moderation(modEntry)`, nếu là `ADMIN` gọi tiếp `auditCommandService.admin(adminEntry)` trong **cùng `@Transactional`** — giữ nguyên hành vi rollback nguyên tử ở bước B9 |
| 3 | `CurrentUser(id, sessionId, role)` với `CurrentUser.require()` và `actor.isAdmin()` | `CurrentUser(long userId, long sid)` không giữ `role`; Spring tự inject `@Parameter(hidden = true) CurrentUser actor` | Controller nhận `CurrentUser actor`; `TagServiceImpl` đọc vai trò DB hiện hành qua `ViewerAccessService.resolveViewer(Optional.of(actor)).role()` (cùng mẫu `ChatAccessServiceImpl`) |
| 4 | `moderation_logs.reason` giả định đã cho `NULL` (`downstream-changes.md` §1.4) | `ModerationEntry` và `ModerationLog` đang chặn `reason == null \|\| reason.isBlank()`, cột DB `nullable = false` | Sửa `ModerationEntry` + `ModerationLog` cho phép lý do trống cho `{DISABLE_TAG, ENABLE_TAG, CHANGE_POST_TOPIC_TAG}` (chốt phương án `""` hay `NULL` ở mục 7) |
| 5 | JPQL `PostTag` dùng `pt.postId` | `PostTag` trong code dùng `@ManyToOne Post post` (`pt.post.id`) và `Post.publishState` (`vn.ishare.post.enums.PublishState`) | `TagPostCountQueryImpl` dùng `select pt.tag.id, count(distinct pt.post.id) from PostTag pt join pt.post p where pt.tag.id in :tagIds and p.publishState <> vn.ishare.post.enums.PublishState.DRAFT group by pt.tag.id` |
| 6 | `TagStateDialog` khóa nút `Đóng` và chặn `Esc` khi `pending = true` | `shared/ui/Dialog.tsx` nhận `open, onClose, title, closeLabel, children, footer` | `TagStateDialog` truyền `onClose={() => { if (!pending) onClose() }}` (chặn đóng bằng Esc/nền/nút Đóng khi `pending = true` mà không cần đổi giao diện `shared/ui/Dialog.tsx`) |

---

## 2. Phạm vi

**Làm (luồng dọc Backend + Frontend theo `M05-tag-enable-disable`):**
1. **Đọc danh mục Tag quản trị (`A01`):** `GET /api/v1/mod/tags?query=&page=0&size=20` → `200 ApiResponse<PageResponse<ModTagItemResponse>>` (gồm cả `ACTIVE` và `DISABLED`, kèm `postCount` không tính bài `DRAFT`, giữ đếm cả khi Tag `DISABLED`).
2. **Vô hiệu hóa Tag (`A03`):** `POST /api/v1/mod/tags/{tagId}/disable` (body tùy chọn `{ reason?: string }`) → `200 ApiResponse<TagResponse>` (`id`, `name`, `status`).
3. **Kích hoạt lại Tag (`A04`):** `POST /api/v1/mod/tags/{tagId}/enable` (body tùy chọn `{ reason?: string }`) → `200 ApiResponse<TagResponse>` (`id`, `name`, `status`).
4. **Nhật ký (`A05`):** Khi `Tag.changeStatus(targetStatus)` trả `true`, ghi `ModerationLog` (`DISABLE_TAG`/`ENABLE_TAG`, `byAi = false`); nếu actor là `ADMIN`, ghi thêm `AdminLog` (`DISABLE_TAG`/`ENABLE_TAG`, `bySystem = false`) trong cùng giao dịch.
5. **Mở rộng `common` audit:** cho phép lý do trống với 3 action miễn lý do (`DISABLE_TAG`, `ENABLE_TAG`, `CHANGE_POST_TOPIC_TAG`), giữ bắt buộc với 9 action chế tài còn lại.
6. **Frontend `SCR-M05-04` (`/mod/tags`):** `ModTagsPage`, `TagStateDialog`, `features/topic/{types.ts, api.ts}`, khóa i18n `topic.modTags.*` trong `shared/vi.json`, đủ trạng thái theo bảng mục 2.1 của `analysis-design.md`.

**Chưa làm (ngoài phạm vi luồng `M05-tag-enable-disable`):**
- `SCR-M05-01` (danh sách Chủ đề/Tag công khai), `SCR-M05-02` (quản trị Chủ đề), `SCR-M05-05` (đổi Chủ đề/Tag của bài), M03 gắn Tag khi đăng bài (`posts.inactive_tag_text`), M06/M14 lọc Tag `ACTIVE` trong tìm kiếm/Trending, M08 xem nhật ký.

---

## 3. Hiện trạng code

| Phần | Có sẵn | Thiếu |
|---|---|---|
| `topic` entity, enum | `Tag`, `PostTag`, `TagStatus (ACTIVE, DISABLED)` | `Tag.changeStatus(TagStatus)`, `TagRepository`, DTO (`TagStatusRequest`, `ModTagItemResponse`, `TagResponse`, `ModTagItemView`, `TagView`), `TagService`, `TagServiceImpl`, `ModTagController` |
| Cổng đếm bài | `PostTag` (`topic.entity`), `Post.publishState` (`post.entity`) | `TagPostCountQuery` (`topic.service.interfaces`), `TagPostCountQueryImpl` (`post.service.impl`) |
| `common` bảo mật & HTTP | `SecurityConfig` (`/api/v1/mod/**` → `MODERATOR`/`ADMIN`), `RequestGateFilter`, `AccountGate`, `ApiResponse`, `PageResponse`, `ApiExceptionHandler` | — |
| `common` audit | `AuditCommandService` (`moderation`, `admin`), `ModerationActionType`/`AdminActionType` (đã có `DISABLE_TAG`, `ENABLE_TAG`), `AdminEntry` (đã cho `reason` nullable) | `ModerationEntry` và `ModerationLog` đang chặn lý do trống |
| `user` | `ViewerAccessService.resolveViewer(Optional<CurrentUser>)` | — |
| Frontend (`topic`) | `features/topic/routes.tsx` (`/mod/tags`, `SCR-M05-04`, `layout: 'console'`, `guard: 'MODERATOR'`), `shared/api.ts`, đủ UI Kit, `vi.json` có `nav.tags` | `ModTagsPage.tsx` đang là `PlaceholderPage`; chưa có `types.ts`, `api.ts`, `TagStateDialog.tsx`, khóa `topic.modTags.*` |

---

## 4. Quy tắc và hợp đồng chi tiết (bám `detail.md`)

- **Chuẩn hóa `query`:** `trim()`, bỏ dấu `#` ở đầu nếu có, `toLowerCase(Locale.ROOT)`; chuỗi rỗng → `null`. Sắp xếp `name ASC`. Kiểm `page >= 0`, `1 <= size <= 100` (sai → `400 VALIDATION_FAILED`).
- **Chuẩn hóa `reason`:** tùy chọn (chấp nhận body rỗng, `{}` hoặc `{ "reason": null }`); `trim()`, rỗng/blank → vắng lý do; không áp trần độ dài ngoài FR (cột DB là `text`).
- **Khóa & giao dịch:** `@Transactional` trên `TagServiceImpl.disable` / `enable`; khóa bi quan `TagRepository.findByIdForUpdate(tagId)` (`PESSIMISTIC_WRITE` → `SELECT ... FOR UPDATE`). Thiếu Tag → `404 NOT_FOUND`.
- **Idempotent (`SC-M05-007/E1`, `SC-M05-008/E1`):** `tag.changeStatus(targetStatus)` trả `false` → không sửa entity, không ghi audit lặp, trả `200 OK` với `TagResponse(id, name, status)`.
- **Bất biến:** không đổi `tags.name`, không xóa `tags`, không đụng `post_tags`, `posts`, `tag_trending_stats`.
- **Xử lý lỗi FE (`ModTagsPage` + `TagStateDialog`):**
  - `200 OK`: `mergeTagRowInCache(tagView)` cập nhật đúng dòng theo `id` và **giữ nguyên `row.postCount`**, đóng dialog, hiện `Toast` (`Đã vô hiệu hóa #name` / `Đã kích hoạt lại #name`).
  - `401` (phiên hết hạn): `apiFetch` tự `refreshOnce()` một lần rồi gửi lại; nếu hết phiên thật, `AppGate` xử lý, giữ nguyên dialog & nháp `reason`.
  - `403`: gọi `refreshOnce()` đồng bộ vai trò mới, đóng dialog, chuyển màn hình lỗi quyền.
  - `404`: đóng dialog, hiện `Toast` báo Tag không tồn tại, `invalidateQueries(['topic', 'mod-tags'])`.
  - `500` / `400` / `NETWORK_ERROR`: dùng `handles` của `apiFetch` tránh toast trùng; **giữ dialog mở và giữ nguyên `reason`**, mở khóa nút, hiện `InlineAlert` (`tone="danger"`): `"Chưa vô hiệu hóa được Tag"` / `"Chưa kích hoạt lại được Tag"` + `"Kiểm tra kết nối rồi thử lại."` (hoặc thông điệp server).

---

## 5. Backend — các gói công việc

| # | Gói | Tệp / lớp theo `detail.md` | Test |
|---|---|---|---|
| B1 | Mở rộng audit `common` | `ModerationEntry`, `ModerationLog` (cho phép lý do trống với `{DISABLE_TAG, ENABLE_TAG, CHANGE_POST_TOPIC_TAG}`) | Unit test: cho phép rỗng với 3 action whitelist; vẫn chặn rỗng với `WARN`, `BAN`, `HIDE_CONTENT`… |
| B2 | Entity, Repository & Port đếm bài | `Tag.changeStatus(TagStatus)`, `TagRepository` (`searchForMod`, `findByIdForUpdate`), `TagPostCountQuery` (`topic.service.interfaces`), `TagPostCountQueryImpl` (`post.service.impl`) | Unit test `Tag.changeStatus`; test query đếm bài ngoài `DRAFT` (kể cả Tag `DISABLED`, trả `0` khi không có bài) |
| B3 | Service & DTO (`topic`) | `ModTagItemView`, `TagView`, `TagService`, `TagServiceImpl` (`listForMod`, `disable`, `enable`, `changeTagStatus`, `normalizeQuery`, `normalizeReason`) | Unit test đủ nhánh `SC-M05-007/008`: Mod có/không lý do, Admin ghi 2 log, idempotent không ghi log lặp, `404`, `403`, rollback khi ghi `AdminLog` ném lỗi |
| B4 | Controller & Tích hợp HTTP | `ModTagController`, `TagStatusRequest`, `ModTagItemResponse`, `TagResponse` | WebMvc / integration test đủ mã `200`, `400`, `401`, `403`, `404`; kiểm tra `ApiResponse` + `PageResponse` + `Cache-Control: no-store` |

---

## 6. Frontend — các gói công việc

| # | Gói | Nội dung theo `detail.md` & `building-frontend` |
|---|---|---|
| F1 | `types.ts`, `api.ts`, i18n | `features/topic/types.ts` (`TagStatus`, `ModTagItem`, `TagView`, `TagStateAction`, `ModTagFilter`, `TagDialogTarget`, `DialogError`), `features/topic/api.ts` (`getModTags`, `disableTag`, `enableTag`, `useModTags`, `useDisableTagMutation`, `useEnableTagMutation`, helper `mergeTagRowInCache` & chuẩn hóa query); thêm khóa `topic.modTags.*` trong `shared/vi.json` bám đúng câu chữ 5 artboard `SCR-M05-04` |
| F2 | `TagStateDialog.tsx` | Component dùng UI Kit (`Dialog`, `TextArea`, `InlineAlert`, `Button`) dùng chung cho `DISABLE` và `ENABLE`; khóa nút/input và chặn đóng khi `pending = true`; giữ nguyên `reason` và hiện `InlineAlert` khi lỗi |
| F3 | `ModTagsPage.tsx` | Thay `PlaceholderPage` bằng màn hình thật (`PageHeader`, `SearchField` debounce 300ms + reset `page = 0`, `DataTable` 4 cột + chân bảng `is-tablefoot`, `StatusLabel`, `Pagination`, `EmptyState`, `ErrorState`, `Skeleton`, `TagStateDialog`, `toastManager`) |
| F4 | Kiểm & nghiệm thu | Vitest cho logic nhánh (`features/topic/api.ts` / `mergeTagRowInCache`, normalize query/reason); chạy `check_frontend.py --feature topic`, `npm run lint`, `npm test`, `npm run build`; kiểm trực quan 2 theme sáng/tối và bàn phím |

---

## 7. Cần bạn quyết trước khi code

1. **Cách xử lý `ModerationEntry` & `ModerationLog` cho lý do trống:**
   - **Phương án A (Đề xuất):** Cho phép `""` (chuỗi rỗng) riêng cho 3 action `{DISABLE_TAG, ENABLE_TAG, CHANGE_POST_TOPIC_TAG}`, giữ cột DB `moderation_logs.reason NOT NULL` (không đổi schema).
   - **Phương án B (theo `downstream-changes.md` §1.4):** Cho phép `null` với 3 action đó và đổi `@Column(nullable = true)` trên `ModerationLog.reason`.
   → Bạn chọn **A** hay **B**?
2. **Lệnh lặp không đổi trạng thái (`NOTE-M05-05`):** Giữ đúng `detail.md` — trả `200 OK` với `TagResponse(id, name, status)` và **không ghi thêm audit log** khi trạng thái không đổi. Đồng ý không?
3. **Tham số lọc trạng thái trên `GET /mod/tags`:** Giữ đúng `detail.md` và artboard `SCR-M05-04` — chỉ có `query`, `page`, `size` (không thêm dropdown lọc trạng thái). Đồng ý không?
4. **Phạm vi đợt này:** Triển khai trọn luồng dọc `M05-tag-enable-disable` (**B1 → B4 → F1 → F4**), chưa đụng phần lọc Tag công khai ở M03/M06/M14. Đồng ý không?

---

## 8. Thứ tự thực hiện và điểm dừng

1. Chốt 4 mục ở mục 7.
2. Thực hiện Backend **B1 → B2 → B3 → B4** → chạy test backend → báo cáo kết quả.
3. Thực hiện Frontend **F1 → F2 → F3 → F4** → chạy `check_frontend.py`, `npm run lint`, `npm test`, `npm run build` → cập nhật `FRONTEND.md`.
4. Rà `COMMON-RULES` Rule 11 trước khi commit.
