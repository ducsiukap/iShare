<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh cho biến thể Bài viết trong nhóm (M03_group-post). -->

# Tạo, lưu nháp, gửi đăng và sửa bài viết trong nhóm — Kết quả phân tích và thiết kế tĩnh

- **Biến thể đã chốt:** `M03_group-post` — Tạo, lưu nháp, gửi đăng (hoặc gửi lại bài bị từ chối) và sửa/quét lại bài viết **thuộc một nhóm Public hoặc Private** (`group_id != null`).
- **Lý do tách biến thể:** So với bài ngoài nhóm (`M03_non-group-post`), bài trong nhóm thay đổi cấu trúc thiết kế ở 5 điểm then chốt:
  1. Chịu cổng cờ tính năng `GROUP_ENABLED` tại điểm vào người dùng với ngoại lệ `ADMIN` (`FR-M11-17.01/03/08`, `ARCH-001 §5.5`).
  2. Phụ thuộc giao diện đảo chiều (SPI) `post.service.interfaces.GroupPostPolicy` do module `group` (tầng 5) cài đặt cho module `post` (tầng 4) để kiểm tư cách thành viên, trạng thái nhóm (`NORMAL` / `LOCKED` / `HIDDEN` / `isDeleted`), quyền đăng ẩn danh (`isAnonymousOn`), công tắc duyệt trước (`isPreApprovalOn`) và vai trò `OWNER` (`ARCH-001 §5.1, §5.11, §5.12`).
  3. Hỗ trợ tùy chọn đăng ẩn danh (`isAnonymous`) theo từng bài khi nhóm bật `isAnonymousOn` (`FR-M11-12.07..10`, `BR-M11-16/17`).
  4. Áp ma trận đích xuất bản 2 nhánh của M11: bài của `ADMIN` không phải `OWNER` vẫn chịu `isPreApprovalOn` của nhóm (`FR-M11-12.06`); bài thành viên điểm `[0.5, 0.9)` hoặc lỗi AI vào **hàng chờ duyệt của nhóm** (`is_awaiting_group_review = true`), riêng bài của **`OWNER`** điểm `[0.5, 0.9)` hoặc lỗi AI vào **hàng chờ Mod hệ thống** (`is_in_review_queue = true`) (`FR-M11-12.18`, `BR-M03-25`).
  5. Ràng buộc quyền sửa bài sau khi rời nhóm (`FR-M11-10.08/09`: Public vẫn sửa được, Private không sửa được) và lọc người nhận `FOLLOWED_USER_NEW_POST` (không gửi cho bài ẩn danh; với nhóm Private chỉ gửi cho follower là thành viên nhóm — `DEC-215`, `BR-M11-14`).
- **Hành trình đầy đủ:** Thành viên (`ACT-002` / `ACT-003`) từ trang nhóm `SCR-M11-03` (`/g/:id`) bấm "Đăng bài trong nhóm" → mở trình soạn `SCR-M03-01` (`/write?group={id}`) hoặc mở sửa `/p/:id/edit` → soạn nội dung, tải tệp tạm, cấu hình poll (khi nháp), chọn Chủ đề/Tag & tùy chọn "Đăng ẩn danh" (nếu nhóm bật) → lưu nháp / gửi đăng / lưu sửa → chuyển sang `SCR-M03-02` (`/p/:id`) ở trạng thái `Đang kiểm duyệt` (`PENDING_SCAN`), `Chờ duyệt` (hàng nhóm), hoặc `Đã đăng` → nhận kết quả `PostScanJob` qua SSE `post.scan-completed`.
- **Mã yêu cầu liên quan:** `FR-M03-01..05`, `FR-M03-11`, `BR-M03-25`, `BR-M03-51`; `FR-M11-10.08/09`, `FR-M11-12.01..20`, `FR-M11-13.11/12`, `FR-M11-15.05`, `FR-M11-16.01..04`, `FR-M11-17.01..08`, `BR-M11-01/14/16..22/24/27..29/40`; `FR-M05-01..03`; `UC-M03-001..005`, `UC-M03-011` (`US-M03` v2.3 — *Chờ duyệt*); `SC-M03-004` (E18–E25, E28–E29, E32–E33), `SC-M03-001` & `SC-M03-011` trong ngữ cảnh nhóm (`SC-M03` v1.5 — *Đang soạn*).
- **Tài liệu liên kết:** [Chi tiết dùng chung](../M03_common/detail.md) · [Chi tiết triển khai](detail.md) · [Báo cáo thiết kế](report.md).

---

## 1. Kết quả phân tích

### 1.1. Trình tự màn hình và lớp biên logic

1. **Khởi phát từ trang nhóm (`SCR-M11-03` → `GroupPageBoundary`):**
   - Thành viên mở `/g/:id`. Khi nhóm hoạt động bình thường (`modState = NORMAL`, `!isDeleted`) và người xem là thành viên, nút "Đăng bài trong nhóm" hiển thị. Khi nhóm `LOCKED` (`SCR-M11-03--locked`), hiển thị `InlineAlert` "Nhóm đang bị khóa" và ẩn/khóa nút đăng bài (`FR-M11-16.04`). Khi cờ `GROUP_ENABLED` tắt với người dùng khác Admin (`SCR-M11-03--error`), hiển thị `ErrorState` "Hệ thống đang bận, vui lòng thử lại sau" (`FR-M11-17.08`).
   - Bấm "Đăng bài trong nhóm" điều hướng sang `/write?group={id}`.
2. **Trình soạn bài trong nhóm (`SCR-M03-01` → `PostEditorBoundary`, tái sử dụng):**
   - Nạp thêm ngữ cảnh nhóm `group` (tên nhóm, `privacy`, `isAnonymousOn`, `isPreApprovalOn`, `modState`, vai trò thành viên).
   - Hiển thị dòng ngữ cảnh `"Đăng trong nhóm {groupName}"` dưới tiêu đề trang (`SCR-M03-01--anonymous`).
   - Nếu `group.isAnonymousOn == true` và `publishState == DRAFT`: hiển thị công tắc `"Đăng ẩn danh"` kèm giải thích `"Người xem thấy 'Ẩn danh' thay cho tên bạn. Owner, Group Mod của nhóm và Mod, Admin của iShare vẫn thấy danh tính thật."` (`BR-M11-16/17`). Nếu `isAnonymousOn == false`: ẩn hoàn toàn công tắc.
   - Mọi thao tác chung (tiêu đề, Tiptap + LaTeX, tải tệp tạm `POST /attachments`, gợi ý Chủ đề AI, Tag, poll nháp) tái sử dụng [M03_common/detail.md §2](../M03_common/detail.md#2-các-giai-đoạn-và-hợp-đồng-dùng-chung).
3. **Lưu nháp, Gửi bài / Gửi lại, Sửa bài đã gửi trong nhóm (`SC-M03-004` E18–E25, E28–E29, E32–E33; `SC-M03-011`):**
   - Bấm "Lưu nháp": gắn `groupId` và `isAnonymous` (nếu nhóm bật); kiểm tư cách thành viên, nhóm chưa bị khóa/ẩn/xóa, cảnh cáo `MEDIUM`/`HEAVY`.
   - Bấm "Gửi bài" / "Gửi lại":
     - Nếu `ADMIN` hoặc AI tắt lúc gửi: áp cổng duyệt nhóm ngay (`OWNER` hoặc `!isPreApprovalOn` → `PUBLISHED`; thành viên/Admin khác `OWNER` khi `isPreApprovalOn` bật → `PENDING` vào hàng chờ nhóm `isAwaitingGroupReview = true`).
     - Nếu người dùng khác `ADMIN` và AI bật: commit `PENDING` (`PENDING_SCAN`) → chuyển sang **`PostDetailBoundary`** (`SCR-M03-02` `scanning`) chờ `PostScanJob` xử lý và đẩy SSE `post.scan-completed`.
   - Bấm "Lưu thay đổi" (sửa bài đã gửi trong nhóm): kiểm `GroupPostPolicy.canEditOwnContent(actorId, groupId)` (rời nhóm Public vẫn sửa được; rời nhóm Private bị từ chối — `FR-M11-10.08/09`), ghi `PostRevision`, đặt `rescan_requested_at` nếu `PUBLISHED` + khác Admin + AI bật.
4. **Trang chi tiết bài nhóm (`SCR-M03-02` → `PostDetailBoundary`, tái sử dụng):**
   - Hiển thị thêm liên kết `"trong {groupName}"`, tên `"Ẩn danh"` (hoặc tên thật cho tác giả / Owner / Group Mod / Mod / Admin hệ thống — `BR-M11-17`), và các trạng thái `scanning`, `pending` (chờ nhóm duyệt hoặc chờ Mod hệ thống nếu là Owner nghi ngờ), `rejected-ai` (khiếu nại được qua M09 — `FR-M11-13.12`), `rejected` (từ chối cấp nhóm — **không** hiện nút Khiếu nại vì quyết định nhóm là cuối cùng — `FR-M11-13.07`, `BR-M11-21`), `flagged`, `default`.

### 1.2. Đầu vào, đầu ra và nút gửi đặc thù của biến thể nhóm

*(Các control soạn thảo chung — tiêu đề, Tiptap, Lớp/Khối, `AttachmentUploader`, `PollEditor`, `TopicPicker`, `TagField`, nút Lưu nháp/Gửi bài/Lưu thay đổi — giữ nguyên như [M03_non-group-post/analysis-design.md §1.2](../M03_non-group-post/analysis-design.md#12-đầu-vào-đầu-ra-và-nút-gửi-trên-lớp-biên); bảng dưới tập trung vào các control phát sinh hoặc đổi hành vi ở biến thể nhóm).*

| Mã SC và bước / nhánh, nguồn US/FR | Lớp biên logic | Thành phần hoặc thuộc tính | Vai trò (`in`, `out`, `sub`) | Dữ liệu hiển thị hoặc thao tác kích hoạt |
|---|---|---|---|---|
| `FR-M11-12.01`, `FR-M11-16.04`, `FR-M11-17.08` (`SCR-M11-03`) | `GroupPageBoundary` | Nút "Đăng bài trong nhóm", `InlineAlert` nhóm bị khóa, `ErrorState` hệ thống bận | `out`, `sub` | Bấm "Đăng bài trong nhóm" mở `/write?group={id}` (kích hoạt `G01`); ẩn/tắt khi không phải thành viên hoặc nhóm `LOCKED`. |
| `FR-M11-12.01` (`SCR-M03-01--anonymous`) | `PostEditorBoundary` | Dòng ngữ cảnh `"Đăng trong nhóm {groupName}"` | `out` | Nạp từ `G01`; xác nhận bài sẽ gắn với `groupId`, không đổi được sang nhóm khác. |
| `FR-M11-12.07..10`, `BR-M11-16/17` (`SCR-M03-01--anonymous`) | `PostEditorBoundary` | Công tắc `"Đăng ẩn danh"` (`Switch`) + dòng giải thích ẩn danh | `in`, `out` | Chỉ hiển thị khi `group.isAnonymousOn == true` và `publishState == DRAFT`; giá trị `isAnonymous` gửi vào `G02`/`G03`. |
| `SC-M03-004` E18–E25, E28–E29, E32–E33 (`FR-M11-12`) | `PostEditorBoundary` | Nút "Gửi bài" / "Gửi lại" | `sub` | Kích hoạt `G04 submitGroupPost`; bị chặn nếu cờ `GROUP_ENABLED` tắt (khác ADMIN), mất tư cách thành viên (`E25`), hoặc nhóm bị khóa/ẩn/xóa. |
| `SC-M03-004` E18, E20–E24, E28–E29, E32–E33 (`FR-M11-13.07/12`) | `PostDetailBoundary` | `StatusLabel` & `InlineAlert` trạng thái bài nhóm (`Đang kiểm duyệt`, `Chờ nhóm duyệt`, `Chờ Mod duyệt`, `Bị từ chối`), hiển thị tác giả / `Ẩn danh`, nút "Khiếu nại" | `out`, `sub` | Nạp từ `G06` & làm mới từ SSE `post.scan-completed` (`G05`); chỉ hiện nút "Khiếu nại" khi `violationCategory != null` (AI tự từ chối), **ẩn** khi bị nhóm từ chối (`BR-M11-21`). |

### 1.3. Thao tác dẫn xuất và chủ sở hữu logic

| Mã thao tác và tên logic | Kích hoạt | Đầu vào và nguồn | Đầu ra hoặc thay đổi trạng thái nghiệp vụ | Chủ sở hữu logic và lý do |
|---|---|---|---|---|
| `G01 loadGroupEditorContext` | Mở `/write?group={id}` hoặc `/p/:id/edit` (bài có `groupId`) | `actorId`, `actorRole`, `groupId`, `postId?` | Kiểm cờ `GROUP_ENABLED` (ngoại lệ ADMIN); nạp thông tin `Group` + `GroupMember` (`canPost`, `isAnonymousOn`, `isPreApprovalOn`, `isOwner`, `modState`) cùng dữ liệu soạn chung (`A01`). | `Group` (sở hữu cấu hình nhóm & thành viên `GroupMember`), kết hợp `Post` nếu sửa. |
| `G02 createGroupDraftPost` | Bấm "Lưu nháp" trong `/write?group={id}` | `actorId`, `actorRole`, `groupId`, `PostDraft` (gồm `isAnonymous`) | Kiểm cờ `GROUP_ENABLED` (trừ ADMIN), `canCreatePost()`, `GroupPostPolicy.evaluate` (phải là thành viên, nhóm chưa khóa/ẩn/xóa; nếu `isAnonymous=true` thì `isAnonymousOn` phải bật); tạo `Post` gắn `group_id` + tệp/poll/Topic/Tag (`A04` mở rộng). | `Post` (tạo bài gắn `group_id`) phối hợp kiểm tra bất biến nhóm qua `Group` (`GroupPostPolicy`). |
| `G03 updateGroupPost` | Bấm "Lưu nháp" / "Lưu thay đổi" trên bài nhóm | `actorId`, `actorRole`, `postId`, `PostDraft` | Kiểm cờ `GROUP_ENABLED` (trừ ADMIN), đúng tác giả, `GroupPostPolicy.canEditOwnContent(actorId, groupId)` (Public rời nhóm vẫn sửa được; Private rời nhóm bị từ chối; nhóm khóa/ẩn bị từ chối); ghi `PostRevision` nếu đã gửi, cập nhật `Post`, đặt `rescanRequestedAt` nếu `PUBLISHED` + khác Admin + AI bật. | `Post` (bất biến sửa bài & lịch sử) phối hợp chính sách nhóm qua `Group` (`GroupPostPolicy`). |
| `G04 submitGroupPost` | Bấm "Gửi bài" (`DRAFT`) hoặc "Gửi lại" (`REJECTED`) trên bài nhóm | `actorId`, `actorRole`, `postId` | Kiểm cờ `GROUP_ENABLED` (trừ ADMIN), `canCreatePost()`, `GroupPostPolicy.evaluate(actorId, groupId)` (`canPost`, `isOwner`, `isPreApprovalOn`, `privacy`), điều kiện bài gửi + 1–3 Topic, ghi feedback gợi ý Topic. Nếu `ADMIN` hoặc AI tắt → áp ngay cổng nhóm (`OWNER` hoặc `!isPreApprovalOn` → `PUBLISHED`; ngược lại → `PENDING` + `isAwaitingGroupReview = true`). Nếu khác `ADMIN` & AI bật → `PENDING` (`PENDING_SCAN`) chờ `G05`. | `CreateAndPublishGroupPostUseCase` (điều phối xuyên thực thể `Post`, `Group`/`GroupMember`, `TopicSuggestionFeedback`, `Notification` theo ma trận M11). |
| `G05 scanAndApplyGroupPost` | `PostScanJob` (5 giây) nhặt bài nhóm `PENDING` chưa vào hàng chờ hoặc `PUBLISHED` có `rescanRequestedAt` | `postId`, snapshot, `ScanInput` | **Không** kiểm cờ `GROUP_ENABLED` (job nền — `ARCH-001 §5.5`). Gọi AI ngoài TX; trong TX kiểm lại snapshot + gọi `GroupPostPolicy.evaluate`; áp ma trận M11 (`>= 0.9` → `REJECTED`; `[0.5, 0.9)` hoặc lỗi/`AI_OFF` → `OWNER` vào `isInReviewQueue = true`, thành viên khác vào `isAwaitingGroupReview = true`; `< 0.5` → `OWNER` hoặc `!isPreApprovalOn` thì `PUBLISHED`, ngược lại `isAwaitingGroupReview = true`); đẩy SSE `post.scan-completed` sau commit. | `PostScanCoordinator` (điều phối `Post`, `GroupPostPolicy`, `AiDecisionLog`, `AiFindingsService`, `Notification`). |
| `G06 viewGroupPostAfterSubmit` | Mở `/p/:id` hoặc làm mới sau SSE | `actorId`, `actorRole`, `postId` | Kiểm `GROUP_ENABLED` (trừ ADMIN), quyền xem bài nhóm (tác giả luôn xem được bài của mình trừ khi nhóm bị ẩn/xóa — `FR-M11-15.05, 16.01`), ẩn/hiện danh tính tác giả ẩn danh theo `canSeeAnonymousAuthor`, phân biệt cờ `isAwaitingGroupReview` vs `isInReviewQueue`. | `Post` phối hợp `Group` (`GroupPostPolicy`). |

### 1.4. Biểu đồ lớp phân tích

Cấu trúc thực thể và quan hệ (`R-M03-01..06`, `R-M05-01..11`, `R-M11-02/03/08`, `R-M13-01`) dùng chung sơ đồ lớp phân tích chuẩn tại **[M03_common/detail.md §3](../M03_common/detail.md#3-biểu-đồ-lớp-phân-tích-chung)** (kích hoạt đầy đủ `GroupPageBoundary`, `Group`, `GroupMember` và thuộc tính `Post.isAnonymous`, `Post.isAwaitingGroupReview`).

[![Biểu đồ lớp phân tích chung (bao gồm phần bài viết trong nhóm)](../M03_common/diagrams/analysis-classes.svg)](../M03_common/diagrams/analysis-classes.svg)

---

## 2. Kết quả thiết kế tĩnh

### 2.1. Bố cục màn hình và đối chiếu bàn giao UI

- **Màn hình điểm vào:** **`SCR-M11-03`** (`GroupPage`, `/g/:id`) — nút `Button --primary` `"Đăng bài trong nhóm"` ở đầu trang (ẩn với người ngoài nhóm / Guest, ẩn hoặc khóa khi nhóm `LOCKED` — `SCR-M11-03--locked`; trạng thái `SCR-M11-03--error` khi cờ `GROUP_ENABLED` tắt với câu `"Hệ thống đang bận, vui lòng thử lại sau"`).
- **Trình soạn bài nhóm:** **`SCR-M03-01`** (`PostEditorPage`, `/write?group={id}` hoặc `/p/:id/edit` với bài có `groupId`) — giữ toàn bộ bố cục 3 cột đã nêu ở biến thể ngoài nhóm và bổ sung:
  1. Dòng ngữ cảnh `"Đăng trong nhóm {groupName}"` ngay dưới `PageHeader` (`SCR-M03-01--anonymous--desktop.dc.html`).
  2. Khối `Switch` `"Đăng ẩn danh"` + mô tả trong `SectionCard` **Gửi bài** ở cột phải, chỉ hiện khi `groupContext.anonymousAllowed === true` và `publishState === 'DRAFT'`.
- **Chi tiết bài nhóm:** **`SCR-M03-02`** (`PostDetailPage`, `/p/:id`) — artboard `SCR-M03-02--anonymous`, `scanning`, `pending`, `rejected`, `rejected-ai`, `flagged`, `forbidden`, `not-found`:
  - Trạng thái `pending` phân biệt copy `InlineAlert` giữa bài chờ nhóm duyệt (`isAwaitingGroupReview === true`: chờ Owner/Group Mod duyệt) và bài của Owner đang chờ Mod hệ thống (`isInReviewQueue === true`) *(đề xuất mở rộng copy từ artboard `pending`)*.
  - Trạng thái `rejected` do nhóm từ chối (`rejectionReason != null && violationCategory == null`): chỉ hiện nút `"Sửa bài"`, **không** hiện nút `"Khiếu nại"` (`BR-M11-21`).

### 2.2. Lớp client cụ thể và thuộc tính (bổ sung cho biến thể nhóm)

#### Bảng 2.2a — Thành phần / thuộc tính hiển thị bổ sung

| Lớp biên và trang / cha cụ thể | Thành phần hoặc thuộc tính hiển thị, kiểu | Ràng buộc dữ liệu và điều kiện hiển thị | Sự kiện, callback và đích xử lý |
|---|---|---|---|
| `GroupPageBoundary` → `GroupPage` | `writeInGroupBtn: Button`, `lockedAlert: InlineAlert`, `busyError: ErrorState` | Hiện `writeInGroupBtn` khi `group.isMember && group.modState === 'NORMAL'`; nhóm `LOCKED` hiện `lockedAlert` (`SCR-M11-03--locked`); nhận `403 FEATURE_DISABLED` hiện `busyError` (`SCR-M11-03--error`). | `onClick` `writeInGroupBtn` → `navigate('/write?group=' + group.id)`. |
| `PostEditorBoundary` → `PostEditorPage` | `groupBannerName: string \| null` | Hiện dòng `"Đăng trong nhóm {groupBannerName}"` khi `groupId != null` (`SCR-M03-01--anonymous`). | Liên kết mở lại `/g/{groupId}` (cảnh báo mất thay đổi nếu `isDirty`). |
| `PostEditorBoundary` → `PostEditorPage` | `anonymousSwitch: Switch` (`checked: isAnonymous`, label `"Đăng ẩn danh"`) | Chỉ hiện khi `groupContext?.anonymousAllowed === true && publishState === 'DRAFT'`. Với bài đã gửi đang sửa, hiển thị nhãn chỉ đọc nếu bài vốn ẩn danh (`BR-M11-16`). | `onCheckedChange(v)` → cập nhật `isAnonymous = v`, `isDirty = true`. |
| `PostDetailBoundary` → `PostDetailPage` | `groupLink: Link`, `authorDisplay: PublicAuthor`, `queueNotice: InlineAlert`, `appealBtn: Button` | `authorDisplay` hiện `"Ẩn danh"` (avatar trung tính `is-avatar--muted`) khi `post.anonymous && !post.canSeeRealAuthor`; `appealBtn` chỉ hiện khi `publishState === 'REJECTED' && violationCategory != null`. | Nghe SSE `post.scan-completed` → làm mới `['post', postId]`. |

#### Bảng 2.2b — Thuộc tính và trạng thái ẩn bổ sung

| Chủ sở hữu | Thuộc tính ẩn, kiểu và tùy chọn | Giá trị khởi tạo và nguồn | Cập nhật hoặc reset | Nơi tiêu thụ, lan truyền hoặc ánh xạ request |
|---|---|---|---|---|
| `PostEditorPage` | `groupId: number \| null` | `Number(searchParams.get('group'))` tại `/write?group={id}` hoặc `post.groupId` tại `/p/:id/edit`. | Bất biến trong suốt vòng đời trang soạn. | Gửi trong `CreatePostRequest.groupId`, truyền cho `useGroup(groupId)` và `getMentionSuggestions(q, groupId)` (`ARCH-001 §7.5.8`). |
| `PostEditorPage` | `groupContext: GroupEditorContext \| null` (`{ id, name, privacy, modState, isMember, anonymousAllowed, preApprovalOn, isOwner }`) | Nạp từ `groupApi.getGroup(groupId)`. | Làm mới khi reload; nếu `403 FEATURE_DISABLED` → hiện `ErrorState` "Hệ thống đang bận"; nếu `404` / `!isMember` / `modState === 'LOCKED'` → khóa form / `ErrorState`. | Điều khiển hiển thị `groupBannerName`, `anonymousSwitch`, và cảnh báo nhóm bị khóa. |
| `PostEditorPage` | `isAnonymous: boolean` | `false` khi tạo mới; `post.anonymous` khi nạp bài cũ. | Đổi qua `anonymousSwitch` (chỉ khi `DRAFT` và `anonymousAllowed`); reset về `false` nếu `anonymousAllowed` chuyển `false` lúc đang soạn mới. | Gửi trong `CreatePostRequest.isAnonymous` / `UpdatePostRequest.isAnonymous`. |
| `PostDetailPage` | `reviewQueueKind: 'NONE' \| 'GROUP' \| 'SYSTEM'` | Suy từ `post.awaitingGroupReview` và `post.inReviewQueue`. | Cập nhật lại mỗi lần refetch sau SSE `post.scan-completed`. | Chọn nội dung `InlineAlert` chính xác cho trạng thái `pending` vs `scanning`. |

### 2.3. Lớp server, phương thức và truy cập dữ liệu

#### Bảng 2.3a — Lớp bổ sung / tham gia đặc thù của biến thể nhóm

*(Ngoài toàn bộ các lớp `common`, `user`, `ai`, `topic`, `post`, `administration`, `interaction`, `notification`, `workflow` đã liệt kê ở [M03_non-group-post/analysis-design.md §2.3](../M03_non-group-post/analysis-design.md#23-lớp-server-phương-thức-và-truy-cập-dữ-liệu), biến thể nhóm kích hoạt thêm các lớp sau — giữ đúng chiều phụ thuộc `group → post` và đảo chiều SPI theo `ARCH-001 §5.2, §5.5, §5.12`):*

| Module, package và layer | Lớp hoặc hợp đồng, chủ sở hữu triển khai | Trách nhiệm |
|---|---|---|
| `common` · `vn.ishare.common.service.interfaces` / `impl` | `FeatureSwitchService.requireOn(ConfigSwitchName.GROUP_ENABLED, CurrentUser)` | Chặn thao tác người dùng chạm bài nhóm khi cờ `GROUP_ENABLED` tắt (ném `403 FEATURE_DISABLED`), **bỏ qua khi `currentUser.isAdmin()`** (`FR-M11-17.01/03/08`). |
| `post` · `vn.ishare.post.service.interfaces` | `GroupPostPolicy` *(SPI interface do `post` sở hữu)* | Định nghĩa hợp đồng kiểm quyền nhóm mà `post` cần: `evaluate(userId, groupId)`, `canView(viewerId, groupId)`, `canEditOwnContent(userId, groupId)`, `canSeeAnonymousAuthor(viewerId, groupId)`. |
| `group` · `vn.ishare.group.service.impl` | `GroupPostPolicyImpl` *(triển khai `GroupPostPolicy`, luôn có mặt, không kiểm cờ `GROUP_ENABLED`)* | Đọc `GroupRepository` và `GroupMemberRepository` để đánh giá tư cách thành viên, `OWNER`, `isPreApprovalOn`, `isAnonymousOn`, `privacy`, `modState`, `isDeleted`. |
| `group` · `vn.ishare.group.controller` & `service` | `GroupController`, `GroupServiceImpl` / `GroupQueryServiceImpl` | Cung cấp `GET /api/v1/groups/{id}` (kiểm `GROUP_ENABLED` tại controller) để FE dựng ngữ cảnh trang nhóm và trình soạn bài nhóm; cung cấp `GroupQueryService.isMember` cho `workflow` lọc follower nhóm Private. |
| `group` · `vn.ishare.group.repository` | `GroupRepository`, `GroupMemberRepository` | Spring Data JPA: `findById(groupId)`, `findByGroupIdAndUserId(groupId, userId)`, `existsByGroupIdAndUserId(groupId, userId)`. |

#### Bảng 2.3b — Ánh xạ thao tác nhóm sang phương thức Server & truy cập dữ liệu

| Thao tác phân tích | Lớp khai báo và phương thức | Đầu vào có kiểu và nguồn | Đầu ra có kiểu và ý nghĩa | Mục đích, nơi gọi và lỗi / ghi dữ liệu liên quan |
|---|---|---|---|---|
| `G01` | `GroupController.getGroup(CurrentUser, long groupId)` → `FeatureSwitchService.requireOn(GROUP_ENABLED, user)` → `GroupService.getDetail(viewerId, groupId)` | `groupId` (path/query), `currentUser` | `GroupView` (gồm `name`, `privacy`, `modState`, `anonymousOn`, `preApprovalOn`, `myRole`) | Nạp ngữ cảnh cho `GroupPage` và `PostEditorPage`. Cờ tắt (khác ADMIN) → `403 FEATURE_DISABLED`; nhóm Private không phải thành viên hoặc bị ẩn/xóa → `404 NOT_FOUND`. |
| `G02` | `PostController.createDraft(CurrentUser, CreatePostRequest)` → nếu `req.groupId() != null` gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, user)` → `PostService.createDraft(authorId, draft)` | `currentUser`, `PostDraft(groupId != null, isAnonymous, ...)` | `PostDraftResponse` (`201 Created`) | Trong `PostService.createDraft`: gọi `GroupPostPolicy.evaluate(authorId, groupId)`. `!canPost` (không phải thành viên) → `403 FORBIDDEN` (Public) / `404 NOT_FOUND` (Private); `groupLocked` → `403 GROUP_LOCKED`; `isAnonymous && !anonymousAllowed` → `400 VALIDATION_FAILED`. Lưu `Post(groupId, isAnonymous, ...)`. |
| `G03` | `ContentWorkflowController.updatePost(CurrentUser, long postId, UpdatePostRequest)` → `ContentWorkflowService.updatePost(...)` → `PostService.update(...)` | `currentUser`, `postId`, `PostDraft` | `PostDraftResponse` (`200 OK`) | Sau khi tải `Post`, nếu `post.groupId != null` kiểm `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` và `GroupPostPolicy.canEditOwnContent(actorId, post.groupId)`. Nhóm Private đã rời → `404`/`403`; nhóm `LOCKED` → `403 GROUP_LOCKED`. Với bài `DRAFT`, kiểm lại `isAnonymous` theo `evaluate`. Ghi `PostRevision` nếu `publishState != DRAFT`; đặt `rescan_requested_at` nếu `PUBLISHED` + khác Admin + AI bật. |
| `G04` | `ContentWorkflowController.submitPost(CurrentUser, long postId)` → `ContentWorkflowService.submitPost(currentUser, postId)` → `PostService.submit(currentUser, postId)` | `currentUser`, `postId` | `SubmitPostResponse(postId, publishState, outcome = PENDING_SCAN \| QUEUED_GROUP_REVIEW \| PUBLISHED, publishedAt)` | Kiểm `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` khi `post.groupId != null`. Trong TX gọi `GroupPostPolicy.evaluate(authorId, groupId)` (`E25` không còn là thành viên → `403`/`404`; nhóm `LOCKED` → `403 GROUP_LOCKED`). Nếu `isAdmin() \|\| !isAiOn(AI_MODERATION)`: `isOwner \|\| !preApprovalOn` → `Post.publish(null, now)` + thông báo xuất bản (lọc ẩn danh & quyền xem Private); `!isOwner && preApprovalOn` → `Post.enterGroupReviewQueue(null)` (`PENDING`, `isAwaitingGroupReview = true`). Nếu khác Admin & AI bật → `Post.markPendingScan(now)` → trả `PENDING_SCAN`. |
| `G05` | `PostScanJob.runOnce()` → `PostScanService.callAi` (ngoài TX) → `ContentWorkflowService.applyScan` (trong TX) → `pushScanCompleted` (sau commit) | `ScanTask`, `ScanCall` | `ScanApplied` + SSE `post.scan-completed` | **Không** kiểm `GROUP_ENABLED`. Trong TX gọi `GroupPostPolicy.evaluate(post.authorId, post.groupId)`: áp ma trận M11 (`HIGH` → `REJECTED` + `AiFindingsService`; `SUSPICIOUS`/`FAILED`/`AI_OFF` → `isOwner` vào `isInReviewQueue = true`, thành viên khác vào `isAwaitingGroupReview = true`; `CLEAN` → `isOwner \|\| !preApprovalOn` vào `PUBLISHED`, ngược lại `isAwaitingGroupReview = true`). Nếu `!canPost` (nhóm bị khóa/ẩn/xóa hoặc rời nhóm lúc đang quét) → thu hồi về `DRAFT` an toàn *(đề xuất thiết kế)*. |
| `G06` | `PostController.getPost(CurrentUser, long postId)` → `PostQueryService.getDetail(postId, viewerId)` | `postId`, `viewerId` | `PostDetailResponse` (`200 OK`) | Nếu `post.groupId != null`: kiểm `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` (ngoại lệ ADMIN); gọi `GroupPostPolicy.canView` và `canSeeAnonymousAuthor` để ẩn/hiện danh tính tác giả thật. |

### 2.4. Thực thể, ánh xạ CD/DB và phụ thuộc chờ cập nhật

Ngoài toàn bộ bảng và cột đã ánh xạ ở [M03_non-group-post/analysis-design.md §2.4](../M03_non-group-post/analysis-design.md#24-thực-thể-ánh-xạ-cddb-và-phụ-thuộc-chờ-cập-nhật), biến thể nhóm ánh xạ bổ sung:

| Thực thể (CD) | Bảng DB (DB-M03 / DB-M11) | Cột chính dùng trong luồng nhóm | Trạng thái ánh xạ & phụ thuộc |
|---|---|---|---|
| `Post` (`CD-M03`) | `posts` (`DB-M03`) | `group_id` (`FK groups(id)`, `R-M03-06`/`R-M11-08`), `is_anonymous` (`boolean`, NOT NULL), `is_awaiting_group_review` (`boolean`, NOT NULL), `is_in_review_queue` (`boolean`, NOT NULL), `is_removed_from_group` (`boolean`, NOT NULL), `last_holder_action_at`, `group_holder_id` (`R-M11-09`, đề nghị từ `DB-M11 §7.2`). | `posts.group_id`, `is_anonymous`, `is_awaiting_group_review` đã có trong `DB-M03` v1.0; xác nhận `posts.group_holder_id` đồng bộ ở `DB-SYS` / Flyway `V1`. |
| `Group` (`CD-M11`) | `groups` (`DB-M11`) | `id`, `name`, `privacy` (`PUBLIC`/`PRIVATE`), `is_pre_approval_on`, `is_anonymous_on`, `mod_state` (`NORMAL`/`LOCKED`/`HIDDEN`), `is_deleted`. | Đã chốt trong `DB-M11` v1.0. |
| `GroupMember` (`CD-M11`) | `group_members` (`DB-M11`) | `id`, `group_id` (`R-M11-03`), `user_id` (`R-M11-02`), `role` (`OWNER`/`GROUP_MOD`/`MEMBER`), `joined_at`. | Đã chốt trong `DB-M11` v1.0. |

**Sơ đồ thiết kế tham chiếu:**
- Biểu đồ lớp Client chuẩn: [M03_common/diagrams/client-classes.svg](../M03_common/diagrams/client-classes.svg)
- Biểu đồ lớp Server hợp nhất cho biến thể nhóm: [detail.md §1.3](detail.md#13-biểu-đồ-lớp-phía-server-hợp-nhất-biến-thể-trong-nhóm) (`diagrams/server-classes.svg`)
