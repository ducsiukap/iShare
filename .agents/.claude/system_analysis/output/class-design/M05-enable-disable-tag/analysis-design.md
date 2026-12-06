# M05 · Vô hiệu hóa và kích hoạt lại Tag

[Vietnamese Doc] Bản thiết kế chờ duyệt · 06/12/2026

Mod hoặc Admin vào **Quản lý Tag**, tìm một Tag hiện hữu, chọn lệnh trên dòng rồi xác nhận. Kết quả là trạng thái đã lưu của chính Tag đó. UC-M05-009 và UC-M05-010 có cùng màn hình, quyền và ranh giới giao dịch. Giữ hai lệnh có đích xác định để một yêu cầu gửi lại vẫn yêu cầu cùng trạng thái.

## 1. Từ kịch bản đến lớp phân tích

| Sự kiện | Lớp biên | Điều người dùng thấy hoặc làm |
|---|---|---|
| Chuẩn bị M1 ở cả hai SC | TagDirectoryBoundary | Mở SCR-M05-04, tìm trong cả hai trạng thái, đối chiếu tên, số bài và trạng thái. |
| SC-M05-007 M1 | TagDirectoryBoundary → TagDecisionBoundary | Chọn **Vô hiệu hóa** trên dòng đang hoạt động. Hộp thoại nêu hệ quả ẩn nhãn nhưng giữ liên kết. |
| SC-M05-008 M1 | Cùng hai lớp biên | Chọn **Kích hoạt lại** trên dòng bị vô hiệu hóa. Hiện tên Tag sắp bật và hệ quả cho các bài còn liên kết. |
| 007 E2, 008 E3, hoặc M1 có lý do | TagDecisionBoundary | Nhập lý do hoặc để trống. Hủy/đóng kết thúc tương tác tại bảng. Xác nhận gửi một lệnh. |
| M2 hoặc E1 của mỗi SC | TagDirectoryBoundary | Dòng hiển thị trạng thái server trả về và hành động kế tiếp. Tên và số bài vẫn nhận diện cùng Tag. |
| 007 E3–E5, 008 E4–E6 | Cổng vào hoặc hộp thoại hiện tại | Khi phiên/quyền không đủ, từ chối trước thay đổi. Lỗi lưu khi vẫn có quyền cho phép thử lại tại hộp thoại. |

### Các điều khiển và thao tác suy ra

| Điều khiển | Vai trò | Nguồn dữ liệu / sự kiện | Thao tác và chủ sở hữu |
|---|---|---|---|
| Tìm Tag | in/sub | Từ khóa gõ vào ô tìm, rỗng khi mở | Đọc lại danh mục từ trang đầu. TagDirectory trả các dòng phù hợp. |
| Tên Tag | out | Tên lưu chuẩn hóa, thêm dấu # khi trình bày | Đọc tên từ Tag. |
| Số bài | out | Đếm bài còn liên kết, loại nháp theo DD-UI-48 | TagDirectory tổng hợp PostTag và trạng thái Post. Tag có thể có 0 bài. |
| Trạng thái | out | ACTIVE / DISABLED | Tag cung cấp trạng thái hiện hành. |
| Vô hiệu hóa | sub | Dòng ACTIVE, ID ẩn | Mở quyết định với đích DISABLED. |
| Kích hoạt lại | sub | Dòng DISABLED, ID ẩn | Mở quyết định với đích ACTIVE. |
| Kết quả trống | out | Danh sách rỗng và từ khóa hiện tại | Hiện “Không có Tag nào khớp …” và giữ ô tìm. |
| Trang số (khi nhiều trang, đề xuất từ ARCH) | in/out/sub | Trang hiện tại, tổng số trang của kết quả | Đọc lại cùng bộ lọc ở trang được chọn. |
| Tiêu đề, tên Tag, số bài, mô tả hệ quả | out | Dòng đã chọn và lệnh | TagDecisionBoundary hiển thị đích trước xác nhận. |
| Lý do và trợ giúp | in/out | Chuỗi tùy chọn, chỉ dẫn ghi nhật ký | Thu lý do cho đúng một lần xác nhận. |
| Hủy / nút đóng | sub | Trước khi gửi hoặc sau lỗi | Đóng hộp, bỏ lý do khi người dùng chủ động hủy. |
| Nút xác nhận | sub/out | Lệnh, ID và lý do | TagModeration điều phối đổi trạng thái và ghi nhật ký. Nhãn nút phản ánh lệnh đang gửi. |
| Lỗi tại hộp thoại | out | Lỗi ghi hoặc lỗi kết nối | Phục hồi nút, giữ lý do và cho phép gửi lại cùng lệnh. |

**Phân công nghiệp vụ.** `TagDirectory.list(filter, page)` trả dòng quản lý và số trang. `TagModeration.disable(actor, tag, reason?)` và `enable(actor, tag, reason?)` kiểm quyền và điều phối nhật ký theo vai trò. `Tag.changeStatus(target)` giữ bất biến hai trạng thái và cho biết có chuyển thật hay không. PostTag biểu diễn liên kết đã có. Nhật ký tham chiếu Tag và người làm, với một dòng kiểm duyệt cho mỗi chuyển thật và thêm một dòng quản trị nếu người làm là Admin.

```mermaid
classDiagram
direction TB
class TagDirectoryBoundary {
  in_sub_filter
  out_tagName
  out_postCount
  out_status
  out_emptyResult
  in_out_sub_page
  sub_disable
  sub_enable
}
class TagDecisionBoundary {
  out_targetAndImpact
  in_reason
  sub_cancel
  sub_close
  out_sub_confirm
  out_error
}
class TagDirectory {
  list(filter, page)
}
class TagModeration {
  disable(actor, tag, reason)
  enable(actor, tag, reason)
}
class Tag {
  name
  status
  changeStatus(target)
}
class Post {
  publishState
}
TagDirectoryBoundary --> TagDirectory : đọc danh mục
TagDirectoryBoundary --> TagDecisionBoundary : chọn dòng
TagDecisionBoundary --> TagModeration : xác nhận
TagDirectory ..> Tag
TagDirectory ..> PostTag : đếm bài
TagModeration --> Tag
Post "1" o-- "0..5" PostTag
Tag "1" -- "0..*" PostTag
Tag "0..1" -- "0..*" ModerationLog
Tag "0..1" -- "0..*" AdminLog
TagModeration ..> ModerationLog
TagModeration ..> AdminLog : Admin
```

![Lớp biên, thao tác nghiệp vụ và liên kết của Tag](diagrams/analysis-classes.svg)

## 2. Từ lớp biên đến thiết kế tĩnh

| Lớp biên / thành phần | Lớp triển khai đề xuất | Dữ liệu hiện, dữ liệu ẩn và vòng đời |
|---|---|---|
| Danh mục | ModTagsPage trong AdminShell / PageLayout; TextField, DataTable, StatusLabel và Pagination | `filter: string = ''`, `page: number = 0`. Đổi filter đưa page về 0. Query theo cặp filter/page, lấy kết quả đúng khóa. `rows: ModTagRow[]` và tổng số trang lấy từ response. Dòng giữ ID để gọi lệnh, nhãn/nút phụ thuộc status. |
| Chọn dòng | ModTagsPage | `selection: TagSelection \| null` ban đầu null. Chụp row và action tại lúc mở, giữ nguyên đích qua lần thử lại. Bỏ selection khi hủy hoặc nhận thành công. |
| Xác nhận | TagStateDialog ghép Dialog, TextArea, Button và InlineAlert | Props gồm row, action, onConfirm, onClose. Reason khởi tạo rỗng tại mỗi lần mở. Trạng thái pending và error thuộc mutation, reset khi mở mới. Khi pending, chặn gửi và đóng. Lỗi kết nối giữ người dùng tại dialog. |
| Đọc/ghi | TopicApi và apiFetch | GET lấy trang từ server. Hai hàm POST sinh path riêng và body reason tùy chọn. Kết quả lệnh có id/name/status; ghép theo ID và giữ postCount từ query. |

**Đối chiếu bàn giao.** SCR-M05-04 có năm trạng thái. Bảng mặc định hiển thị “Hoạt động” hoặc “Vô hiệu hóa”. Khi không có kết quả, ô tìm vẫn giữ từ khóa. Khi gửi lệnh tắt, nút xác nhận hiển thị “Đang vô hiệu hóa…”. Lỗi tại hộp có tiêu đề “Chưa vô hiệu hóa được Tag” và hướng dẫn “Kiểm tra kết nối rồi thử lại.” [Kết quả trống](../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--no-result--desktop.dc.html) · [Hộp xác nhận](../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--disable-dialog--desktop.dc.html) · [Đang gửi](../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--disable-busy--desktop.dc.html). Bản tối là biến thể màu của default. Các artboard disable dùng ví dụ #abc đã bị vô hiệu hóa ở bảng nền trong khi hộp thoại đang tắt nó. Thiết kế lấy trạng thái thật của dòng làm điều kiện bật nút và giữ bố cục, lời nhắc của hộp thoại. Dialog/busy/error khi kích hoạt lại là đề xuất dùng chung theo SC-M05-008. Inventory liệt kê ACT-008 cho Mod, trong khi US/SC dùng ACT-003; quyền chạy lấy theo vai trò Mod/Admin của handoff và ARCH. Trang hiện tại trong mã nguồn là placeholder.

| Thao tác phân tích | Chủ sở hữu kỹ thuật | Dữ liệu vào → kết quả |
|---|---|---|
| Đọc danh mục | ModTagController → TagServiceImpl → TagRepository | filter và page → trang projection có cả hai trạng thái, số bài và tổng số Tag. Đọc không khóa. |
| Vô hiệu hóa / kích hoạt | ModTagController → TagService → TagServiceImpl | Từ path, principal, body → TagView. Phương thức public giữ hai tên disable/enable, chọn đích ở server. |
| Kiểm trạng thái, đổi Tag | TagRepository → Tag do TagServiceImpl gọi | Tìm bằng khóa ghi theo ID → Tag managed hoặc thiếu; changeStatus trả boolean. |
| Lập nhật ký | common.AuditService / AuditServiceImpl | ModerationEntry, thêm AdminEntry cho Admin → lưu qua hai repository của common trong giao dịch hiện tại. |
| Phản hồi | TagHttpMapper ở controller | Đóng gói trang hoặc TagResponse từ view sau khi service hoàn tất. Chi tiết trường, lời gọi và truy vết nằm trong [thiết kế thực thi](detail.md). |

![Sơ đồ lớp phía client](diagrams/client-classes.svg)

![Sơ đồ lớp phía server](diagrams/server-classes.svg)

## 3. Căn cứ và trạng thái nguồn

- [FR-M05 1.7, đã chốt](../../../../../../docs/specs/fr/FR-M05.md), nhóm 09/10 và BR-M05-25–27. [US-M05, chờ duyệt](../../../../../../docs/specs/us/US-M05.md), UC-009/010 thuộc UC-023. [SC-M05, bản review theo skill 1.5](../../../../../../docs/specs/scenarios/M05/SC-M05.md), 007/008 và NOTE-M05-02/05.
- [ARCH-001 v0.5, chờ duyệt triển khai](../../architecture/ARCH-001-kien-truc-va-skeleton.md), §5.7, §5.10, §6 và phần FE topic. [CD-M05](../../data-model/cd/CD-M05.md) và [DB-M05](../../data-model/db/DB-M05.md) v1.0 đã chốt, R-M05-03/04/14. [DB-M10](../../data-model/db/DB-M10.md) R-M10-13 và [DB-SYS](../../data-model/db/DB-SYS.md) đã có admin_logs.tag_id. [Các thay đổi DB/CD v0.5](../../architecture/review-v0.5/downstream-changes.md) và [DB-M08](../../data-model/db/DB-M08.md) xác định các phụ thuộc còn mở.
- [Screen inventory 1.1](../../../../../../docs/specs/design/screen-inventory.md), [routes 1.1](../../../../../../docs/specs/design/handoff/routes.md), [UI Kit 1.2](../../../../../../docs/specs/design/handoff/UI-KIT.md), [DD-UI-48](../../../../../../docs/specs/design/DESIGN.md), [artboard mặc định](../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--default--desktop.dc.html) và [artboard lỗi](../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--disable-error--desktop.dc.html). Đây là bộ UI đã bàn giao. [ModTagsPage hiện tại](../../../../../../source/frontend/src/features/topic/pages/ModTagsPage.tsx) xác nhận tình trạng triển khai.
