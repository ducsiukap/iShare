<!-- [Vietnamese Doc] Summary rút từ M03-02-group-post-detail.md và phần dùng chung M03-00. -->

# 5. Thiết kế cho từng module

## 5.2. Tạo và đăng bài viết trong nhóm (M03 + M11)

Thành viên của nhóm mở trình soạn từ trang nhóm (`/write?group={id}`), soạn bài như bài ngoài nhóm và có thể chọn đăng ẩn danh khi nhóm bật ẩn danh. Khi gửi, hệ thống:
1. kiểm cổng nhóm: cờ Group (ADMIN được vượt), nhóm còn hoạt động, không bị khóa, người gửi là thành viên, lựa chọn ẩn danh hợp lệ;
2. kiểm các điều kiện của M03;
3. định tuyến theo vai trò Owner, công tắc duyệt trước và kết quả quét.

Bài của thành viên khác Owner đi qua cổng duyệt của nhóm. Bài của Owner có điểm nghi ngờ hoặc quét lỗi vào hàng chờ Mod hệ thống. Bài điểm cao bị AI từ chối với mọi vai trò.

[FR-M11-12](../../../../../../../docs/specs/fr/FR-M11.md) · [SC-M03-004](../../../../../../../docs/specs/scenarios/M03/SC-M03.md) · [SC-M11-018](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) · [Phân tích và thiết kế tĩnh](M03-02-group-post-analysis-design.md) · [Detail triển khai](M03-02-group-post-detail.md) · [Phần dùng chung](../M03_common/M03-00-common-detail.md)

### 5.2.2. Biểu đồ lớp

| Phía | Trách nhiệm chính |
|---|---|
| Client | Dùng chung trình soạn với bài ngoài nhóm. `PostEditorPage` giữ thêm `groupId` và ngữ cảnh nhóm lấy từ `features/group/api.ts`. `GroupPostOptions` hiện tên nhóm và công tắc ẩn danh. Lỗi cổng nhóm hiện bằng `InlineAlert` và làm tải lại ngữ cảnh nhóm. |
| Server | `PostServiceImpl` gọi SPI `GroupPostPolicy.evaluate` trước khi kiểm điều kiện M03, rồi chọn tuyến `PUBLISH_NOW`, `GROUP_QUEUE` hoặc `SCAN`. `GroupPostPolicyImpl` của M11 đọc `Group` và `GroupMember`. `NoGroupPostPolicy` từ chối khi module nhóm vắng mặt. `PostScanServiceImpl` định tuyến kết quả quét theo Owner hiện tại và công tắc duyệt trước lúc gửi. `Post` ghi `is_awaiting_group_review` hoặc `is_in_review_queue`. |

`Post` giữ `groupId` và `isAnonymous`. Danh tính thật của tác giả luôn được lưu ở `authorId`. Một `Group` có nhiều `GroupMember`, đúng một Owner. Đề xuất sửa ARCH C5 thêm `GroupPostPolicy.evaluate` trả `GroupPostingContext`. [Hợp đồng hàm](M03-02-group-post-analysis-design.md#23-lớp-server-phương-thức-và-truy-cập-dữ-liệu)

#### Lớp phía client

[![Biểu đồ lớp client của tính năng tạo và đăng bài](../M03_common/diagrams/M03-00-client-classes.svg)](../M03_common/diagrams/M03-00-client-classes.svg)

#### Lớp phía server

[![Biểu đồ lớp server hợp nhất của biến thể trong nhóm](diagrams/M03-02-server-classes.svg)](diagrams/M03-02-server-classes.svg)

Các lớp lưu nháp và tải tệp không đổi so với biến thể ngoài nhóm:

[![Biểu đồ lớp server biến thể ngoài nhóm](../M03_standalone-post/diagrams/M03-01-server-classes.svg)](../M03_standalone-post/diagrams/M03-01-server-classes.svg)

### 5.2.3. Biểu đồ tuần tự

1. **Soạn, tải tệp và lưu nháp** như phần chung. `POST /api/v1/posts` mang thêm `groupId` và `anonymous`. Server kiểm cổng nhóm khi lưu nháp (GA-05).
2. **Gửi.** `POST /api/v1/posts/{id}/submit` kiểm theo thứ tự:
   - đúng tác giả;
   - cờ Group (403 `FEATURE_DISABLED` trừ ADMIN);
   - nhóm Đã xóa hoặc Bị ẩn (404 `GROUP_NOT_FOUND`), Bị khóa (403 `GROUP_LOCKED`), không phải thành viên (403 `GROUP_POST_FORBIDDEN`), ẩn danh khi nhóm tắt ẩn danh (400 `ANONYMOUS_NOT_ALLOWED`);
   - các kiểm tra M03.

   Mọi từ chối ở bước này không ghi gì (SC-M11-018 E15–E22, E35–E38; SC-M03-004 E25).
3. **Không quét** khi người gửi là ADMIN hoặc AI tắt. Owner được Đã đăng. Thành viên khác Owner đi theo duyệt trước: bật thì Chờ duyệt trong hàng chờ nhóm, tắt thì Đã đăng (E24, E32, E33).
4. **Quét sau commit** như bài ngoài nhóm. Giao dịch hai định tuyến:
   - Điểm cao: Bị từ chối, M08 ra cảnh cáo AI.
   - Điểm nghi ngờ hoặc quét lỗi: Owner vào hàng chờ hệ thống, người khác vào hàng chờ nhóm.
   - Điểm sạch: Owner được đăng; người khác vào hàng chờ nhóm khi duyệt trước bật, ngược lại được đăng.

   Owner được xác định tại thời điểm áp kết quả. Duyệt trước lấy theo lúc gửi (GA-04, GAP-SC-M11-006).
5. **Khi đăng,** M07 báo cho người theo dõi trừ khi bài ẩn danh, và chỉ báo người có quyền xem nếu nhóm Private. M13 tạo embedding sau commit. Client chuyển sang `/p/{id}` với `reviewQueue` là `NONE`, `GROUP` hoặc `SYSTEM`.

#### Phía client

[![Tuần tự client soạn, tải tệp và lưu nháp](../M03_common/diagrams/M03-00-client-save-sequence.svg)](../M03_common/diagrams/M03-00-client-save-sequence.svg)

[![Tuần tự client gửi bài và xử lý kết quả](../M03_common/diagrams/M03-00-client-submit-sequence.svg)](../M03_common/diagrams/M03-00-client-submit-sequence.svg)

#### Phía server

Tải tệp tạm và tạo nháp (có nhánh cổng nhóm):

[![Tuần tự server tải tệp tạm](../M03_common/diagrams/M03-00-stage-upload-sequence.svg)](../M03_common/diagrams/M03-00-stage-upload-sequence.svg)

[![Tuần tự server tạo nháp](../M03_common/diagrams/M03-00-save-draft-sequence.svg)](../M03_common/diagrams/M03-00-save-draft-sequence.svg)

Gửi bài vào nhóm:

[![Tuần tự server gửi bài trong nhóm](diagrams/M03-02-submit-sequence.svg)](diagrams/M03-02-submit-sequence.svg)

Quét và định tuyến kết quả:

[![Tuần tự server quét và áp kết quả trong nhóm](diagrams/M03-02-scan-apply-sequence.svg)](diagrams/M03-02-scan-apply-sequence.svg)

Job khôi phục quét:

[![Tuần tự job khôi phục quét](../M03_common/diagrams/M03-00-pending-scan-job-sequence.svg)](../M03_common/diagrams/M03-00-pending-scan-job-sequence.svg)

[Lời gọi và nhánh trong detail](M03-02-group-post-detail.md#2-thứ-tự-thực-thi) · [Ca kiểm tra và quyết định còn mở](M03-02-group-post-detail.md#5-kiểm-tra-và-quyết-định-còn-mở)

Còn chờ quyết định:
- rủi ro duyệt trước ở đường job (thêm cột `pre_approval_at_submit` hay chấp nhận rủi ro);
- GAP-SC-M11-006 khi nhóm hoặc vai trò đổi trong lúc quét;
- đề xuất sửa ARCH C5;
- các đề xuất chung C1, C4, D-PKG, E1.
