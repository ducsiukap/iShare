# Phân tích và thiết kế — Tạo và đăng bài viết

## 1. Phân tích

### 1.1 Ranh giới và biến thể
[FR-M03](../../../../../../docs/specs/fr/FR-M03.md) · [US-M03](../../../../../../docs/specs/us/US-M03.md) · [SC-M03](../../../../../../docs/specs/scenarios/M03/SC-M03.md) · [ARCH-001](../../architecture/ARCH-001-kien-truc-va-skeleton.md) ? [CD-M03](../../data-model/cd/CD-M03.md) ? [DB-M03](../../data-model/db/DB-M03.md) ? [Danh m?c m?n h?nh](../../../../../../docs/specs/design/screen-inventory.md). FR v1.10 ?? ch?t. SC-M03-001 đi từ editor đến bản nháp. SC-M03-004 tiếp tục đến hiển thị kết quả gửi: công khai, chuyển Mod/nhóm hoặc AI từ chối. SC-M03-006 và M11 tiếp nhận kiểm duyệt của actor khác; SC-M03-004 E27 bàn giao M09 khi tác giả chọn khiếu nại. Tách chính sách ngoài nhóm, Owner và thành viên khác Owner tại quyết định, chia sẻ editor, lưu nháp và pipeline check/scan/apply.

### 1.2 Dẫn xuất lớp giao diện

| Bước và màn hình | Lớp/ vùng | in | out | sub | State ẩn |
|---|---|---|---|---|---|
| SC-M03-001 M1–M3, SCR-M03-01 | PostEditorPage / PostEditor | title, body, lớp, mentions | số từ, lỗi | sửa nội dung | groupId, doc state, dirty |
| SC-M03-001 E15–E20 | PollEditor | lựa chọn, hạn và chế độ poll | trạng thái hợp lệ | thêm/sửa poll | draft poll, field errors |
| SC-M03-001 E7–E14 | AttachmentPicker | tệp và lựa chọn xóa | file metadata, lỗi upload | thêm/bỏ, lưu sau khi có ID | draftId, file queue |
| SC-M03-004 M1–M2 | TopicPicker, TagField | topic, tags | danh sách gợi ý và lỗi | chọn phân loại, gửi | topicIds, tags chuẩn hóa, revision |
| SC-M03-004 M3–M4 | PostEditorPage | kết quả server | Đã đăng, Chờ duyệt hoặc Từ chối | mở bài, sửa và gửi lại | pending, reasonCategory, reviewQueue |

### 1.3 Dẫn xuất thông điệp và lớp nghiệp vụ

| Nguồn | Lớp nhận | Input → Output |
|---|---|---|
| SC-M03-001 M6 | PostServiceImpl | createDraft(authorId,draft) → id; update(...) giữ author/time; poll/tệp/phân loại lưu cùng bất biến nháp. |
| SC-M03-004 M2 | PostServiceImpl | submit(authorId,id) → điều kiện quyền, ticket hoặc lỗi; dữ liệu cần quét tách khỏi transaction. |
| SC-M03-004 M3/E14–E17 | PostScanService | ticket → điểm và category hoặc hết retry. |
| SC-M03-004 M4/E18–E33 | InitialPostReviewPolicy và Post | context + scan → đích; hành vi domain cập nhật trạng thái/cờ/mốc. |
| SC-M03-004 sau ghi | ContentWorkflowServiceImpl | applied state → người nhận/AI findings và event công bố phù hợp. |

### 1.4 Mô hình khái niệm

```mermaid
classDiagram
class TacGia {
  mucHanChe
}
class BaiViet {
  tieuDe
  noiDung
  trangThai
}
class Nhom {
  yeuCauDuyetTruoc
}
class TepDinhKem {
  loai
  dungLuong
}
class BinhChon {
  hanDong
}
class ChuDe {
  ten
}
class KetQuaQuet {
  diemCaoNhat
  nhomViPham
}
class HangDuyet {
  phamVi
}
TacGia "1" --> "*" BaiViet : soan va gui
BaiViet "*" --> "0..1" Nhom : thuoc
BaiViet "1" *-- "*" TepDinhKem
BaiViet "1" *-- "0..1" BinhChon
BaiViet "*" --> "*" ChuDe
BaiViet "1" --> "*" KetQuaQuet
BaiViet "*" --> "0..1" HangDuyet : khi can duyet
```

![Khái niệm bài, tệp, chủ đề và hàng duyệt](diagrams/m03-analysis.svg)

## 2. Thiết kế

1. Chọn thành phần editor theo các nhóm input và chỉ có page sở hữu draftId, toàn bộ form và vòng đời lưu/gửi. Bộ hiển thị lấy trạng thái server thay vì tính đích từ class người dùng ở client.
2. T1 tạo/sửa nháp với entity factory và validate thành phần. T2 làm bất biến quyền, topic, revision và trạng thái chờ chưa vào hàng duyệt. Quét gọi M13 ngoài lock và T3 kiểm ticket trước chuyển trạng thái, hàng chờ và thông báo.
3. Đặt xử lý quyết định theo ma trận. Giữ lớp server trong một sơ đồ. Mỗi phía tuần tự hoá tại ranh giới HTTP. Lớp nghiệp vụ phân tích tập trung quan hệ bảng và trạng thái, sơ đồ chi tiết là triển khai typed operation.
4. [Chi tiết lập trình và ca kiểm tra](detail.md) · [Báo cáo tóm tắt](report.md).

## 3. Đối chiếu nguồn

- SC-M03-001 E4 cần tệp duy nhất trước khi có bài, nhưng endpoint upload trong ARCH cần postId. Cần hợp đồng upload tạm/bind hoặc mở rộng create; thiết kế chi tiết chọn upload tạm và định nghĩa điểm cần chốt.
- ARCH §5.11 ghi void cho submit nhưng mô tả trả nhu cầu quét và §8.2 có T2/T3. Đề xuất kiểu SubmitState biểu diễn return thực thi để workflow không suy luận từ trạng thái UI.
- SC-M03-004 E13 yêu cầu đã sửa nội dung mới gửi lại. Dùng revision nội dung để giữ cùng điều kiện khi yêu cầu chạy đồng thời.