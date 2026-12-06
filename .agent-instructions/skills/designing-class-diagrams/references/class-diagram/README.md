# Từ scenario đến sơ đồ lớp và tuần tự

## Đọc mẫu ở bước nào

| Khi đang viết | Mở tài liệu | Chi tiết cần quan sát |
|---|---|---|
| Phân tích | [Biểu đồ lớp modul – pha phân tích](analysis.md), ví dụ nhập điểm | Người dùng chọn kỳ học nên giao diện cần danh sách kỳ. Muốn hiện danh sách ấy, hệ thống phải có phép đọc riêng. Bảng nhập điểm vừa hiển thị vừa nhận dữ liệu. Nút Lưu dẫn tới một thao tác khác với đầu vào, kết quả và owner riêng. |
| Thiết kế tĩnh | [Thiết kế tĩnh giao diện và biểu đồ lớp](static-design.md), cùng ví dụ nhập điểm | Lần theo cùng màn hình từ lớp biên sang trang, rồi tới lớp truy xuất dữ liệu và thực thể. Các hình đi theo cặp, thể hiện giao diện và kết quả thiết kế lớp tương ứng. Trong iShare, thực hiện ánh xạ này cho page/component của FE và các tầng BE trong ARCH. |
| Lập danh mục lớp và hàm | [Báo cáo của Phạm Văn Đức, mục 5.1.2](report-5.1.2-5.1.3.pdf#page=1), trang in 19–26 | Xem cách tài liệu đi qua từng bên, từng tầng, lớp khai báo và lớp triển khai. Phía client có dữ liệu vào, kiểu kết quả bất đồng bộ. Phía server có controller, service, repository, thực thể và quan hệ. |
| Viết sequence phía client | [Mục 5.1.3, kịch bản và hình 5.10](report-5.1.2-5.1.3.pdf#page=8), trang in 26–30, và [kịch bản client 53 bước](client-sequence.md) | Theo một thao tác từ trang, qua handler và module API, tới HTTP, rồi lần theo dữ liệu trả về tới trang hiển thị. |
| Viết sequence phía server | [Mục 5.1.3, phía server](report-5.1.2-5.1.3.pdf#page=12), trang in 30–36, và [kịch bản AnalysisService 44 bước](analysis-service-sequence.md) | Ở bước 17–22, repository tìm dữ liệu, đóng gói CategoryFeature rồi trả lại service. Ở bước 35–40, service tạo FeatureAnalysis rồi ProductAnalysis. Phân biệt đối tượng dùng để đọc dữ liệu với đối tượng tổng hợp kết quả. |

Hai bài hướng dẫn được trích từ bản HTML người dùng cung cấp, giữ phần phương pháp, cả ba ví dụ và chín hình. Bản PDF trích giữ nguyên các trang chứa mục 5.1.2–5.1.3, gồm cả phần cuối của 5.1.1 trên trang in 19. Dùng ví dụ để xác định độ chi tiết. Tên lớp, lời gọi, quyền và dữ liệu của mỗi tính năng iShare lấy theo scenario và kiến trúc của tính năng đó.

## Ví dụ áp dụng trong iShare — lệnh vô hiệu hóa Tag

Ví dụ sau minh họa một lát cắt của SC-M05-007 M1–M2. Tên handler và helper là chữ ký triển khai đề xuất. Hai nhánh bật/tắt, quyền Mod/Admin và ca lỗi cần được triển khai đầy đủ trong bộ tài liệu của tính năng.

### 1. Đi từ thao tác đến dữ liệu cần hiển thị

| Bước | Thành phần trên SCR-M05-04 | Vai trò | Kết quả phân tích |
|---|---|---|---|
| Mở danh mục để chuẩn bị M1 | Ô tìm Tag | in | Lấy chuỗi tìm do người dùng nhập. Thay đổi điều kiện sẽ đọc lại danh sách. |
| Đọc danh mục | Bảng tên, trạng thái, số bài | out | Suy ra thao tác đọc danh mục. Mỗi dòng cần ID để dùng khi chọn hành động. “Số bài” đếm bài đang liên kết, loại nháp theo DD-UI-48. |
| M1 chọn một Tag ACTIVE | Nút Vô hiệu hóa của dòng | sub | Suy ra thao tác mở dialog với ID, tên và số bài của chính dòng đó. Bước mở dialog chỉ đổi trạng thái FE. |
| M1 nhập lý do rồi xác nhận | Ô Lý do | in | Chuỗi tùy chọn do dialog sở hữu, còn nguyên nếu lỗi kết nối. |
| M1 gửi lệnh | Nút xác nhận | sub | Suy ra `disable(actorId, tagId, reason?) → TagView`. Actor lấy từ phiên. Tag sở hữu chuyển trạng thái. Service điều phối thay đổi và audit. |
| M2 thấy kết quả | Nhãn trạng thái và hành động trên dòng | out/sub | Server trả trạng thái đã ghi. Dòng chuyển sang DISABLED và cung cấp hành động Kích hoạt lại. Các liên kết bài–Tag được giữ. |

### 2. Ánh xạ kết quả phân tích sang lớp thiết kế

| Owner dự kiến | Dữ liệu, nguồn và vòng đời | Hàm hoặc trách nhiệm |
|---|---|---|
| ModTagsPage | `selectedTagId` lấy từ row khi mở, xóa khi đóng. Dữ liệu hiển thị lấy từ query danh mục. | Chuyển row được chọn cho dialog. Khi nhận TagView, ghép kết quả theo ID, giữ số bài của dòng. |
| TagStateDialog | `reason: string` ban đầu rỗng. `pending: boolean` bật lúc gửi, tắt khi request kết thúc. Lỗi thuộc lần gửi hiện hành. | Confirm phát callback với ID và lý do. Hủy trước khi gửi đóng dialog. Trong trạng thái busy hai nút bị khóa. |
| ModTagController | `tagId` từ path, `reason?` từ body, `actorId` từ principal đã qua kiểm tra phiên và vai trò hiện hành. | Bind và gọi service. Endpoint xác định trạng thái đích. |
| TagServiceImpl / TagRepository | ID dùng để khóa hàng Tag. Entity có các trường `id`, `name`, `status`. | Service mở giao dịch. Repository tìm Tag với khóa ghi. Thiếu Tag trả NOT_FOUND. |
| Tag / AuditService | Tag sở hữu `status`. Audit nhận actor, tag, action, reason và thời điểm. | Đổi trạng thái thật thì ghi moderation log cho Mod hoặc cả hai log cho Admin. Flush và commit trước khi trả thành công. |

### 3. Mức chi tiết của một đoạn sequence

1. Người dùng xác nhận. Dialog lấy `selectedTagId` và `reason`, chuyển sang busy.
2. Handler của page gọi `disableTag(id, reason?)`. Feature API truyền POST, path ID và body cho `apiFetch`. Lý do để trống là đầu vào hợp lệ.
3. Controller nhận request đã xác thực, lấy ID người thao tác từ principal và gọi `TagService.disable(actorId, tagId, reason)`.
4. Service gọi `TagRepository.findByIdForUpdate(tagId)`. Repository trả Tag managed hoặc kết quả rỗng. Với JPA, phần hydrate từ cột thuộc về ORM.
5. Service gọi `tag.changeStatus(DISABLED)`. Entity so sánh trạng thái cũ, gán `status = DISABLED` nếu thay đổi và trả dấu hiệu đã đổi.
6. Khi trạng thái đổi, service đóng gói actor, tagId, DISABLE_TAG, lý do và thời điểm. Với Admin, `AuditService.both` ghi hai log trong cùng giao dịch. Nếu lần ghi thứ hai thất bại, rollback cả log đầu và Tag.
7. Service dựng `TagView` từ ID, tên và trạng thái của entity. Sau commit, controller trả 200 và DTO. Khi rollback, đường lỗi trả về FE.
8. Ở nhánh 200, feature API trả TagView cho handler. Page cập nhật đúng dòng và đóng dialog. Ở nhánh lỗi kết nối, dialog phục hồi nút thao tác, giữ lý do và hiển thị lỗi tại chỗ.

Trong **detail**, tách các lời gọi trên thành từng message FE và BE, chỉ rõ tham số, field được gán và giá trị quay về. Trong **report**, giữ các thành phần giải thích được vì sao dòng đổi trạng thái, audit ghi ở đâu và khi nào UI được báo thành công. Mỗi số dưới hình phải chỉ đúng message trên chính hình đó. Độ dài của danh sách phụ thuộc vào hành trình.

### Đối chiếu khi review

- Chọn một control ở bảng phân tích. Lần theo nó đến event, owner của state, chữ ký hàm và biểu hiện trên màn hình khi thành công hoặc lỗi.
- Chọn một field trên response. Lần ngược từ nơi FE dùng nó tới constructor/mapper hoặc projection ở BE và cột hay giá trị dẫn xuất đã cấp dữ liệu.
- Chọn một nhánh lỗi ngay sau mutation. Chỉ ra giá trị cuối của entity, các log đã ghi hoặc đã rollback, kết quả HTTP và những gì actor còn thấy.
- Với phần dùng chung, thực hiện các phép đối chiếu trên ngay ở bước common mà biến thể dẫn tới. Gắn nguồn cho quyết định FE và phân biệt state đã bàn giao với state suy ra cho lệnh đối xứng.
