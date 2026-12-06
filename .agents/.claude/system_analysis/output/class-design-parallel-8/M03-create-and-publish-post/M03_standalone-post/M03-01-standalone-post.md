<!-- [Vietnamese Doc] Summary rút từ M03-01-standalone-post-detail.md và phần dùng chung M03-00. -->

# 5. Thiết kế cho từng module

## 5.1. Tạo và đăng bài viết ngoài nhóm (M03)

Người dùng đã đăng nhập mở trình soạn, viết bài một loại duy nhất. Bài có tiêu đề, nội dung giàu định dạng có LaTeX, Lớp/Khối, Topic/Tag, và tùy chọn tệp đính kèm cùng một bình chọn. Bài được lưu nháp rồi gửi.

Hệ thống kiểm tra tác giả, mức cảnh cáo, nội dung bắt buộc và giới hạn độ dài. Bài của Admin hoặc bài gửi khi AI tắt được đăng ngay. Các bài khác chuyển Chờ duyệt và được quét qua M13, rồi nhận một trong ba kết quả:
- dưới 0.5: Đã đăng;
- từ 0.5 đến dưới 0.9, hoặc quét lỗi: Chờ duyệt trong hàng chờ Mod hệ thống;
- từ 0.9: Bị từ chối, tác giả thấy nhóm vi phạm, được sửa và gửi lại hoặc khiếu nại.

[FR-M03](../../../../../../../docs/specs/fr/FR-M03.md) · [SC-M03-001, SC-M03-004](../../../../../../../docs/specs/scenarios/M03/SC-M03.md) · [Phân tích và thiết kế tĩnh](M03-01-standalone-post-analysis-design.md) · [Detail triển khai](M03-01-standalone-post-detail.md) · [Phần dùng chung](../M03_common/M03-00-common-detail.md)

### 5.1.2. Biểu đồ lớp

| Phía | Trách nhiệm chính |
|---|---|
| Client | `PostEditorPage` giữ bản soạn, trạng thái gửi và kết quả. `PostEditor` dựng tiêu đề, nội dung, bộ đếm, Lớp/Khối, Topic/Tag. `AttachmentUploader` kiểm tệp và tải tạm. `PollEditor` giữ bình chọn khi còn nháp. `ModerationOutcomeAlert` hiện nhóm vi phạm khi bị từ chối. Mọi lời gọi đi qua `features/post/api.ts` và `apiFetch`/`apiUpload` của `shared/api.ts`. |
| Server | `PostController` nhận lệnh lưu nháp. `AttachmentUploadController` nhận tệp tạm. `ContentWorkflowController` nhận lệnh gửi. `ContentWorkflowServiceImpl` sở hữu hai giao dịch (gửi, rồi áp kết quả quét) và các bước sau commit. `PostServiceImpl` kiểm và chọn tuyến. `PostScanServiceImpl` gọi `AiService` và áp kết quả có chặn kết quả cũ. `Post` sở hữu chuyển trạng thái. M05, M07, M08 và M13 được gọi qua interface của module sở hữu. |

Một `Post` có tối đa một `Poll` (2–10 `PollOption`) và tối đa 13 `PostAttachment`. Tệp được tải trước vào `StagedUpload`. Lệnh lưu chép tệp sang `PostAttachment` cùng giao dịch, nhờ đó một nháp có thể chỉ gồm một tệp (SC-M03-001 E4). Đây là đề xuất sửa ARCH/DB C1. [Hợp đồng hàm](M03-01-standalone-post-analysis-design.md#23-lớp-server-phương-thức-và-truy-cập-dữ-liệu) · [Gán trường](M03-01-standalone-post-detail.md#22-server--giao-dịch-1-gửi-và-chọn-tuyến)

#### Lớp phía client

[![Biểu đồ lớp client của tính năng tạo và đăng bài](../M03_common/diagrams/M03-00-client-classes.svg)](../M03_common/diagrams/M03-00-client-classes.svg)

#### Lớp phía server

[![Biểu đồ lớp server hợp nhất của biến thể ngoài nhóm](diagrams/M03-01-server-classes.svg)](diagrams/M03-01-server-classes.svg)

### 5.1.3. Biểu đồ tuần tự

1. **Soạn và tải tệp.** Client đếm ký tự và từ để cảnh báo ngay. Mỗi tệp được kiểm loại, dung lượng và số lượng, rồi tải tạm qua `POST /api/v1/attachments` (SC-M03-001 E6–E13).
2. **Lưu nháp.** `POST /api/v1/posts` hoặc `PUT /api/v1/posts/{id}` mang tiêu đề, nội dung, Lớp/Khối, Topic/Tag, poll và `attachments { keep, add }`. Server kiểm hạn chế cảnh cáo (chỉ với nháp mới), nháp không trống, giới hạn độ dài và quy tắc poll. Bài, poll, tệp, phân loại và mention được ghi trong một giao dịch (M6, E1–E22).
3. **Gửi.** Client lưu trước nếu còn thay đổi, rồi gọi `POST /api/v1/posts/{id}/submit`. Server khóa bài và kiểm tác giả, trạng thái, cảnh cáo, nội dung, độ dài và 1–3 Topic. Mọi lỗi ở bước này không ghi gì (SC-M03-004 E1–E7). Admin hoặc AI tắt: đăng ngay và ghi thông báo trong cùng giao dịch (E8–E10, E31). Còn lại: commit PENDING.
4. **Quét sau commit.** Workflow gọi M13 ngoài giao dịch: timeout 5 giây, thử lại một lần sau 2 giây. Giao dịch thứ hai khóa bài, chỉ áp khi mã lần gửi khớp, và đăng, đưa vào hàng chờ Mod hoặc tự từ chối theo băng điểm (M4, E11–E17). Khi tự từ chối, M08 ra cảnh cáo AI và M07 lưu một thông báo gộp. Khi đăng, M07 báo cho người theo dõi và người được nhắc ở lần công khai đầu tiên. M13 tạo embedding sau commit.
5. **Phản hồi.** 200 trả trạng thái cuối, kể cả khi bị AI từ chối. Client chuyển sang `/p/{id}` nếu Đã đăng hoặc Chờ duyệt. Nếu Bị từ chối, client ở lại trình soạn với nhóm vi phạm, nút sửa và gửi lại, và liên kết khiếu nại M09 (E12, E13, E26, E27). Nếu tiến trình bị ngắt giữa hai giao dịch, `PendingScanJob` hoàn tất việc quét.

#### Phía client

[![Tuần tự client soạn, tải tệp và lưu nháp](../M03_common/diagrams/M03-00-client-save-sequence.svg)](../M03_common/diagrams/M03-00-client-save-sequence.svg)

[![Tuần tự client gửi bài và xử lý kết quả](../M03_common/diagrams/M03-00-client-submit-sequence.svg)](../M03_common/diagrams/M03-00-client-submit-sequence.svg)

#### Phía server

Tải tệp tạm và tạo nháp:

[![Tuần tự server tải tệp tạm](../M03_common/diagrams/M03-00-stage-upload-sequence.svg)](../M03_common/diagrams/M03-00-stage-upload-sequence.svg)

[![Tuần tự server tạo nháp](../M03_common/diagrams/M03-00-save-draft-sequence.svg)](../M03_common/diagrams/M03-00-save-draft-sequence.svg)

Gửi bài và chọn tuyến:

[![Tuần tự server gửi bài ngoài nhóm](diagrams/M03-01-submit-sequence.svg)](diagrams/M03-01-submit-sequence.svg)

Quét, áp kết quả và hiệu ứng:

[![Tuần tự server quét và áp kết quả ngoài nhóm](diagrams/M03-01-scan-apply-sequence.svg)](diagrams/M03-01-scan-apply-sequence.svg)

Job khôi phục quét:

[![Tuần tự job khôi phục quét](../M03_common/diagrams/M03-00-pending-scan-job-sequence.svg)](../M03_common/diagrams/M03-00-pending-scan-job-sequence.svg)

[Lời gọi, setter và lỗi trong detail](M03-01-standalone-post-detail.md#2-thực-thi-theo-thứ-tự-gọi) · [Ca kiểm tra và quyết định còn mở](M03-01-standalone-post-detail.md#5-kiểm-tra-và-quyết-định-còn-mở)

Đề xuất sửa nguồn còn chờ duyệt:
- C1: tải tệp tạm và bảng `post_attachment_uploads`.
- C4: `AiService.scan` nhận cả ảnh.
- D-PKG: gốc `vn.ishare`.
- E1: thống nhất mã lỗi tệp.

Các giả định GA-01, GA-02, GA-03 và GA-06 đã được chấp nhận. [Quyết định chung](../M03_common/M03-00-common-detail.md#3-quyết-định-chung-và-đề-xuất-sửa-nguồn)
