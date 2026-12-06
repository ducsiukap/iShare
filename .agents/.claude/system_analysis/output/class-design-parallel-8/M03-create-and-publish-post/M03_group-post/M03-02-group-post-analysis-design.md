<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh của biến thể "bài trong nhóm". Bản nháp thiết kế, chưa phê duyệt. -->

# M03-02 — Tạo và đăng bài trong nhóm: phân tích và thiết kế tĩnh

**Biến thể đã xác nhận:** B, bài thuộc một nhóm.

**Lý do tách biến thể.** Có thêm module M11 qua SPI `GroupPostPolicy`, cờ GROUP_ENABLED và lựa chọn ẩn danh. Tuyến kết quả phụ thuộc người gửi có là Owner không và công tắc duyệt trước, và có thêm hàng chờ nhóm (`is_awaiting_group_review`). Có thêm các lỗi riêng của nhóm. Người nhận thông báo bị lọc theo ẩn danh và quyền xem nhóm Private.

**Hành trình đầy đủ.**
1. Thành viên mở `/write?group={id}` và soạn bài như biến thể A, có thể chọn ẩn danh.
2. Lưu nháp, rồi gửi.
3. Hệ thống kiểm cổng nhóm, kiểm các điều kiện của M03, rồi chọn tuyến.
4. Kết quả là một trong:
   - Đã đăng;
   - Chờ duyệt trong hàng chờ nhóm;
   - Chờ duyệt trong hàng chờ Mod hệ thống (bài của Owner);
   - Bị từ chối kèm nhóm vi phạm;
   - bị từ chối gửi vào nhóm.

**Truy vết.**
- **SC:** SC-M03-001 (dùng chung); SC-M03-004 E18–E25, E28, E29, E32, E33, cùng các nhánh chung E1–E7, E13/E26, E30; SC-M11-018 M1–M4, E1–E38.
- **US:** UC-M03-004/005, UC-M11-033.
- **FR:** FR-M03-04.05, BR-M03-25, BR-M03-51; FR-M11-12.01–.20; FR-M11-15/16/17; FR-M07-02.11/.22.

**Nguồn và trạng thái:** [M03-00 §2](../M03_common/M03-00-common-detail.md#2-nguồn-phiên-bản-và-trạng-thái). SC-M11-018 Đang soạn, có GAP-SC-M11-006 đang mở (xử lý theo GA-04).

**Liên kết:** [Chi tiết dùng chung](../M03_common/M03-00-common-detail.md) · [Detail triển khai](M03-02-group-post-detail.md) · [Report](M03-02-group-post.md)

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

1. **SC-M11-018 M1:** «gửi bài nháp P18 đã soạn qua M03». Người dùng vào từ SCR-M11-03 (nút Đăng bài trong nhóm), tới SCR-M03-01 `/write?group={id}`. `EditorBoundary`, `AttachmentBoundary` và `PollBoundary` dùng lại như phần chung. `GroupOptionBoundary` hiện tên nhóm và công tắc ẩn danh khi nhóm bật ẩn danh (E12, E15).
2. **SC-M11-018 M2 / SC-M03-004 M1–M2:** tác giả bấm Gửi trên `EditorBoundary`.
3. **SC-M11-018 M4, E1–E14, E24–E34 / SC-M03-004 E18–E24, E28, E29, E32, E33:** server trả kết quả.
   - Đã đăng, hoặc Chờ duyệt (hàng chờ nhóm hoặc hàng chờ hệ thống): client chuyển sang SCR-M03-02 `/p/{id}`.
   - Bị từ chối: `ModerationResultBoundary` hiện trên SCR-M03-01, giống biến thể A.
4. **SC-M11-018 E15–E22, E35–E38 / SC-M03-004 E25:** bị từ chối trước khi ghi. Lỗi hiện trên `EditorBoundary`, kèm tải lại ngữ cảnh nhóm.

### 1.2 Thành phần nhập, xuất và gửi

Phần chung ở [M03-00 §4.2](../M03_common/M03-00-common-detail.md#42-thành-phần-nhập-xuất-và-gửi). Bảng dưới chỉ ghi phần riêng của biến thể.

| SC ID và bước, nguồn US/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| SC-M11-018 M1, FR-M11-12.01 | GroupOptionBoundary | Tên nhóm đích | `out` | A01b: lấy từ `getGroup(groupId)` |
| SC-M11-018 E12, E15, FR-M11-12.07–.09 | GroupOptionBoundary | Công tắc «Đăng ẩn danh» | `in` | Chỉ hiện khi `anonymousAllowed`. Giá trị gửi kèm A05 và kiểm lại ở A06b. |
| SC-M11-018 E20–E22, E35–E38; SC-004 E25 | EditorBoundary | Lỗi cổng nhóm | `out` | Lỗi `FEATURE_DISABLED`, `GROUP_NOT_FOUND`, `GROUP_LOCKED`, `GROUP_POST_FORBIDDEN`, `ANONYMOUS_NOT_ALLOWED` |
| SC-004 E18, E20, E28; SC-M11-018 E2, E3, E6, E8, E10, E14, E23 | EditorBoundary → SCR-M03-02 | Trạng thái «Chờ nhóm duyệt» | `out` | `reviewQueue = GROUP` |
| SC-004 E21, E29; SC-M11-018 E26, E27, E29 | EditorBoundary → SCR-M03-02 | Trạng thái «Chờ duyệt» (hàng chờ hệ thống) | `out` | `reviewQueue = SYSTEM` |
| SC-004 E23; SC-M11-018 E4, E5, E28 | ModerationResultBoundary | Bị từ chối kèm nhóm vi phạm | `out`, `sub` | Như biến thể A (AI từ chối, không phải nhóm từ chối) |

### 1.3 Thao tác và owner

Giữ nguyên A02–A05, A07, A10, A11 của phần chung. Phần riêng:

| Mã và tên logic | Kích hoạt | Input và nguồn | Output hoặc thay đổi trạng thái | Owner logic và lý do |
|---|---|---|---|---|
| A01b `loadGroupContext` | Mở `/write?group={id}` hoặc mở lại nháp có `groupId` | ID nhóm | Tên nhóm, công tắc ẩn danh, duyệt trước, vai trò của người xem | `Group` (M11) là đối tượng trả về. Trình soạn chỉ tiêu thụ. |
| A05b `checkGroupOnDraft` | Trong A05 khi có `groupId` (GA-05) | Người soạn, ID nhóm, lựa chọn ẩn danh | Cho phép lưu, hoặc từ chối mà không ghi | `GroupPostPolicy` do M11 cài đặt, vì quyền thành viên, trạng thái nhóm và công tắc thuộc M11. |
| A06b `checkGroupGate` | Trong A06, trước kiểm tra của M03 (SC-M11-018 M2) | Người gửi, vai trò hệ thống, `post.groupId`, `post.isAnonymous` | Từ chối không ghi, hoặc trả `GroupPostingContext` (Owner, duyệt trước) | Như trên. ADMIN vượt rào cờ Group nhưng không vượt tư cách thành viên, nhóm Bị khóa hay Bị ẩn (SC-M11-018 E32–E34, E38). |
| A06c `decideGroupRoute` | Sau A06b | Owner, duyệt trước, ADMIN, công tắc AI | Owner: ADMIN hoặc AI tắt thì đăng ngay, còn lại quét. Người khác Owner: ADMIN hoặc AI tắt thì đi theo công tắc duyệt trước (hàng chờ nhóm hoặc đăng ngay), còn lại quét. | `Post` chuyển trạng thái. Use case gửi chọn tuyến theo FR-M11-12.06/.14/.16/.19/.20. |
| A08b `applyGroupScan` | Kết quả quét | Vé quét có duyệt trước lúc gửi, `ModerationResult`, Owner hiện tại (GA-04) | Băng HIGH: Bị từ chối. Băng SUSPICIOUS: Owner vào hàng chờ hệ thống, người khác vào hàng chờ nhóm. Băng CLEAN: Owner được đăng, người khác vào hàng chờ nhóm nếu duyệt trước bật, ngược lại được đăng. Lỗi: Owner vào hàng chờ hệ thống, người khác vào hàng chờ nhóm. | `Post` giữ trạng thái. Use case quét đọc `GroupPostPolicy`. |
| A09b `recordGroupEffects` | Kết quả A06c hoặc A08b | Dữ kiện xuất bản (gồm `groupId`, `anonymous`) | Như biến thể A, và M07 lọc người nhận: bài ẩn danh không báo cho người theo dõi (FR-M07-02.22), nhóm Private chỉ báo người có quyền xem (FR-M07-02.11). Vào hàng chờ nhóm không có thông báo (nguồn không nêu). | Workflow điều phối. M07 lọc người nhận. |

### 1.4 Biểu đồ lớp logic

Dùng biểu đồ phân tích chuẩn ở [M03-00 §4.4](../M03_common/M03-00-common-detail.md#44-biểu-đồ-lớp-phân-tích-chuẩn-cho-hai-biến-thể), có `GroupOptionBoundary` và quan hệ `Group "0..1" -- "0..*" Post` với vai trò nhóm đích.

Thêm hai lớp phân tích của M11 tham gia:
- `GroupMember`: vai trò OWNER, GROUP_MOD hoặc MEMBER;
- `Group`: `isPreApprovalOn`, `isAnonymousOn`, `modState`, `isDeleted`.

Mỗi `GroupMember` nối một `User` với một `Group`. Mỗi nhóm có đúng một OWNER (BR-M11-04).

[![Biểu đồ lớp phân tích dùng chung M03](../M03_common/diagrams/M03-00-analysis-classes.svg)](../M03_common/diagrams/M03-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

SCR-M03-01 có thêm khối `GroupPostOptions` ở cột phải: tên nhóm và `Switch` «Đăng ẩn danh» (trạng thái handoff `anonymous`). Khi nhóm tắt ẩn danh, công tắc không hiện. Bản soạn cũ có `anonymous = true` thì được đặt lại `false`, kèm thông báo (SC-M11-018 E15).

### 2.2 Lớp client và thuộc tính

Lớp và thuộc tính chung ở [M03-00 §5.2](../M03_common/M03-00-common-detail.md#52-lớp-client-và-thuộc-tính-tường-minh). Phần dùng ở biến thể này:

| Lớp biên và trang | Thành phần tường minh, kiểu | Bind và điều kiện | Sự kiện, callback và đích |
|---|---|---|---|
| `GroupPostOptions` | `outGroupName: string`, `Switch inAnonymous` | Bind `group.name` và `draft.anonymous`. Switch hiện khi `group.anonymousAllowed`. | `onAnonymousChange(v)` → `PostEditorPage.setDraft({ ...draft, anonymous: v })` |
| `PostEditorPage` | `InlineAlert outPageError` cho lỗi nhóm | `pageError.code` thuộc nhóm lỗi nhóm | Tải lại `getGroup(groupId)`. Với `GROUP_NOT_FOUND` thì chuyển `ErrorPage`. |

| Owner | Thuộc tính ẩn, kiểu | Khởi tạo, nguồn | Cập nhật / reset | Nơi dùng, ánh xạ request |
|---|---|---|---|---|
| `PostEditorPage` | `groupId: number` | Query `?group=` khi tạo mới, `post.groupId` khi mở lại | Không đổi | `PostDraftInput.groupId` (chỉ ở `POST /posts`) |
| `PostEditorPage` | `group: GroupContextView \| null` | `getGroup(groupId)` → `GET /api/v1/groups/{id}` (ARCH §5.12). Lấy `name`, `anonymousAllowed` (`is_anonymous_on`), `myRole`. | Tải lại sau lỗi nhóm | `GroupPostOptions`. Không dùng để chọn tuyến; server chọn. |
| `EditorDraft` | `anonymous: boolean` | `false`, hoặc `post.isAnonymous` | `onAnonymousChange`. Đặt `false` khi `!group.anonymousAllowed`. | `PostDraftInput.anonymous` |

### 2.3 Lớp server, phương thức và truy cập dữ liệu

| Module, package, tầng | Lớp hoặc hợp đồng → triển khai | Trách nhiệm |
|---|---|---|
| post · `vn.ishare.post.service.interfaces` | `GroupPostPolicy` (SPI) | `GroupPostingContext evaluate(long userId, long groupId)` *(đề xuất, C5)*. Các hàm `canView`, `canInteract`… của ARCH giữ nguyên cho luồng đọc. |
| group · `vn.ishare.group.service.impl` | `GroupPostPolicyImpl` | Đọc `Group` (`is_deleted`, `mod_state`, `is_pre_approval_on`, `is_anonymous_on`) và `GroupMember.role` qua repository của M11 |
| post · `vn.ishare.post.service.impl` | `NoGroupPostPolicy` | Dùng khi module nhóm vắng mặt. Trả `availability = UNAVAILABLE`, nên mọi bài nhóm nhận `GROUP_POST_FORBIDDEN`. |
| post | `PostServiceImpl` (thêm nhánh nhóm), `PostScanServiceImpl` (thêm tuyến nhóm) | Như biến thể A, thêm A05b, A06b, A06c, A08b |
| workflow | `ContentWorkflowServiceImpl` | Truyền `SubmitDecision.preApprovalAtSubmit` vào vé quét (GA-04) |
| common | `FeatureSwitchService.isOn(GROUP_ENABLED)` | Rào cờ Group (FR-M11-17) |

| Thao tác | Lớp khai báo và hàm | Input có kiểu, nguồn | Output có kiểu, ý nghĩa | Mục đích, caller, lỗi và ghi |
|---|---|---|---|---|
| A05b, A06b | `GroupPostPolicy.evaluate(long userId, long groupId)` | Từ `PostServiceImpl` | `GroupPostingContext(GroupAvailability availability, boolean member, boolean owner, boolean preApproval, boolean anonymousAllowed)`, với `GroupAvailability = ACTIVE, LOCKED, GONE, UNAVAILABLE` | Chỉ đọc, không ghi |
| A05b, A06b | `PostServiceImpl.requireGroupGate(long actorId, boolean admin, long groupId, boolean anonymous)` (hàm riêng) | — | `GroupPostingContext` | Cờ tắt và không phải ADMIN → `FEATURE_DISABLED` 403. `GONE` → `GROUP_NOT_FOUND` 404. `LOCKED` → `GROUP_LOCKED` 403. `!member` hoặc `UNAVAILABLE` → `GROUP_POST_FORBIDDEN` 403. `anonymous && !anonymousAllowed` → `ANONYMOUS_NOT_ALLOWED` 400. |
| A06c | `PostService.submit(long actorId, long postId)` (nhánh nhóm) | — | `SubmitDecision(…, groupId, anonymous, route, …, preApprovalAtSubmit = ctx.preApproval)` | `PUBLISH_NOW` → `post.publish(null, now)`. `GROUP_QUEUE` → `post.queueForGroupReview(null, now)`. `SCAN` → `post.startScan(now)`. |
| A06c | `Post.queueForGroupReview(Double score, Instant now)` | — | `void` | `publishState = PENDING`, `isAwaitingGroupReview = true`, `isInReviewQueue = false`, `scanScore = score`. Từ DRAFT/REJECTED (tuyến không quét) thì thêm `updatedAt = now`. |
| A08b | `PostScanService.applyNewSubmissionResult(ScanTicket, ModerationResult)` (nhánh nhóm) | `ticket.preApprovalAtSubmit`, có thể `null` ở đường job | `ScanApplication` có `effect = GROUP_QUEUE` khi vào hàng chờ nhóm | Gọi `groupPostPolicy.evaluate(authorId, groupId)` để lấy Owner hiện tại (GA-04). `preApproval = ticket.preApprovalAtSubmit ?? ctx.preApproval`. |
| A09b | `NotificationService.notifyFollowersOfNewPost(NewPostFacts(postId, authorId, groupId, anonymous))` | Khi lần đầu công khai | `void` | M07 bỏ qua nếu `anonymous` (FR-M07-02.22), lọc quyền xem nhóm Private (FR-M07-02.11) |

Mã lỗi riêng: `FEATURE_DISABLED` 403 (mã toàn cục, ARCH §6.5), `GROUP_NOT_FOUND` 404, `GROUP_LOCKED` 403, `GROUP_POST_FORBIDDEN` 403, `ANONYMOUS_NOT_ALLOWED` 400 *(đề xuất)*.

### 2.4 Thực thể và biểu đồ kết quả

| Entity | Trường tham gia thêm | Ghi chú |
|---|---|---|
| `Post` | `groupId` (FK `groups`, chỉ giữ ID theo ARCH §5.4 mục 4), `isAnonymous`, `isAwaitingGroupReview` | `isAnonymous` chỉ được `true` khi nhóm bật ẩn danh lúc lưu và lúc gửi. Danh tính thật luôn được giữ (`authorId`, FR-M11-12.10). |
| `Group` (M11, chỉ đọc) | `isDeleted`, `modState`, `isPreApprovalOn`, `isAnonymousOn` | DB-M11 `groups` |
| `GroupMember` (M11, chỉ đọc) | `role`, `userId`, `groupId` | DB-M11 `group_members` |

Giả định: GA-04 (Owner hiện tại, duyệt trước theo lúc gửi), GA-05 (kiểm cổng nhóm cả khi lưu nháp). SC GAP đang mở: GAP-SC-M11-006.

**Biểu đồ:**
- [Lớp client chuẩn](../M03_common/M03-00-common-detail.md#53-biểu-đồ-lớp-client-chuẩn-dùng-cho-hai-biến-thể)
- [Lớp server của biến thể nhóm](M03-02-group-post-detail.md#3-biểu-đồ-lớp-server)
- [Tuần tự gửi](M03-02-group-post-detail.md#42-server--gửi-bài)
- [Tuần tự quét và áp kết quả](M03-02-group-post-detail.md#43-server--quét-và-áp-kết-quả)
