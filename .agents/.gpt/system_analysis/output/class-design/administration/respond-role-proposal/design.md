# Trả lời đề xuất nhận vai trò của mình — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Accept/decline trong Administration, dùng projection Notification TV1; giữ GAP role/account invalid, không viết role trong Notification.

Boundary cụ thể: `ProposalNotificationActions`; route và trạng thái theo handoff, kiểm quyền lại ở server.

FR giữ trạng thái đã chốt; US/SC giữ trạng thái chờ duyệt/đang soạn theo header nguồn bên dưới. ARCH v 0.11, ADR-001/003 và PLAN-002 quyết định ownership. Signatures/DTO/mutators/index bổ sung là thiết kế cần implement, không khẳng định entity skeleton đã có service.

### Metadata M07

```text
---
module: M07
ten_module: Notification
ma_tai_lieu: FR-M07
phien_ban: 1.5
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M07 Notification

| Mã tài liệu | FR-M07 |
|---|---|
| Dự án | iShare |
| Module | M07 — Notification |
| Trạng thái | Đã chốt |
| Phiên bản | 1.5 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bước làm th
# Phân tích use case — M07 Notification

[Vietnamese Doc] — Theo skill use-case-analysis v2.3; dùng tiếng Việt, giữ thuật ngữ nghiệp vụ cần thiết.

Tài liệu phân tích **M07 Notification**, đúng tên trong FR-M07; Search là M06 đã có tài liệu riêng. Đầu ra có hai tầng, 4 UC chính, 11 UC con, đặc tả, tác vụ tự động, quan hệ, truy vết và 5 SVG. UC chín
# Kịch bản nghiệp vụ — M07 Notification

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

Mục đích: triển khai mô tả chức năng và phân tích UC thành các hành trình actor hoàn thành cùng iShare. Boundary là toàn iShare; các module nội bộ vẫn là SYSTEM. ACT-005 gửi email là dịch vụ ngoài hỗ trợ tác vụ nền, không tạo BF chỉ SYSTEM–dịc
```

### Metadata M10

```text
---
module: M10
ten_module: Admin Panel
ma_tai_lieu: FR-M10
phien_ban: 1.4
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M10 Admin Panel

| Mã tài liệu | FR-M10 |
|---|---|
| Dự án | iShare |
| Module | M10 — Admin Panel |
| Trạng thái | Đã chốt |
| Phiên bản | 1.4 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bước làm thì đ
# Phân tích use case — M10 Admin Panel

[Vietnamese Doc] — Theo skill use-case-analysis v2.3; viết tiếng Việt, giữ thuật ngữ cần thiết.

Đầu ra gồm **4 UC chính, 18 UC con**, đặc tả, truy vết và 5 sơ đồ SVG: tổng quan module và một detail cho mỗi core. UC002 là hợp đồng gửi đề xuất abstract, được hai ca Mod/Admin chuyên biệt hóa; dấu ADMIN gốc là đ
# Kịch bản nghiệp vụ — M10 Admin Panel

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

Mục đích: chuyển FR + phân tích UC thành hành trình actor thực hiện chức năng với iShare đến kết quả, có dữ liệu và ngoại lệ. Dùng bảng kiểm kê để đọc theo nhóm core–sub, các SC sáu phần để đi từng đường và nguồn/truy vết để review.

**Phạm vi:
```

Hợp đồng nền bắt buộc: [CONTRACTS.md](../CONTRACTS.md). Đọc cùng tài liệu này khi gen để thống nhất API, lock, audit và side effects.

## 2. Phân tích control → operation → kết quả

| Control / giá trị | Vai trò | State có kiểu / event / owner / đầu ra |
|---|---|---|
| proposal / expiry / actions | out | Proposal View{id, type, status, sentAt, expiresAt, chosen Action?}; Notification giữ row, còn hiệu lực mới buttons. |
| accept / decline | sub | Đúng recipient, pending, chưa bị thay, chưa hết hạn; accept không thêm bước auth hay lý do. |
| result | out | Receipt role/status, khóa chọn lại; M07 không auto đánh đọc chỉ vì mở list. |

### SC-M10-004 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở thông báo R1011 để phản hồi. | R1011/N1011: Bảo gửi 05/11/2026 10:00+07 cho Lan làm Mod, Chưa trả lời/chưa bị thay; hạn 12/11 10:00; lúc trả lời T còn hiệu lực; Lan ACTIVE USER. | M2 | FR-M07-02.14, FR-M07-05.02 |
| M2 | SYSTEM | Hệ thống xác nhận người nhận, trả R1011 còn Chưa trả lời/chưa bị thay/còn hạn cùng hai lựa chọn; chỉ mở chưa tiêu thụ quyền trả lời hoặc đổi vai trò. | U-LAN USER ACTIVE; đề xuất Mod; T trước 12/11 10:00 | M3 | FR-M10-03.04, FR-M10-03.07, FR-M10-03.08, BR-M10-07, BR-M10-27, FR-M07-02.14 |
| M3 | ACT-002 | Lan chọn Chấp nhận R1011. | Đúng người nhận; kiểm lại ACTIVE/vai trò/hiệu lực khi xử lý | M4 | FR-M10-03.01, FR-M10-03.02 |
| M4 | SYSTEM | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER; đổi đúng một vai trò USER→MODERATOR ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Mod, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Lan. | Lan; loại=Mod; lựa chọn=Chấp nhận; vai trò sau=MODERATOR; thông báo được giữ, hiện lựa chọn đã chọn | END:SUCCESS | FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER; đổi đúng một vai trò USER→MODERATOR ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Mod, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Lan. Dữ liệu kết quả theo bước: Lan; loại=Mod; lựa chọn=Chấp nhận; vai trò sau=MODERATOR; thông báo được giữ, hiện lựa chọn đã chọn |
| E1.2 | SUCCESS | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Không chạy bộ kiểm ACTIVE/vai trò của nhánh Chấp nhận; giữ vai trò USER, chuyển Đã từ chối; không có thay đổi vai trò để ghi log. M07 hiện lựa chọn Từ chối trên thông báo, khóa trả lời lại và trả kết quả cho Lan. Dữ liệu kết quả theo bước: Lan; loại=Mod; lựa chọn=Từ chối; vai trò sau=USER; thông báo được giữ, hiện lựa chọn đã chọn |
| E2.4 | SUCCESS | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER/MODERATOR; đổi đúng một vai trò USER→ADMIN ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Admin, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Lan. Dữ liệu kết quả theo bước: Lan; loại=Admin; lựa chọn=Chấp nhận; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn |
| E3.4 | SUCCESS | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER/MODERATOR; đổi đúng một vai trò USER→ADMIN ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Admin, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Lan. Dữ liệu kết quả theo bước: Lan; loại=Admin; lựa chọn=Chấp nhận; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn |
| E4.1 | SUCCESS | Hệ thống kiểm chủ đề xuất, hiệu lực, Lan hiện USER/ACTIVE; không kiểm lại quyền người gửi cũ vì M10 không đặt điều kiện này. Đổi Lan MODERATOR, bản Đã chấp nhận, M07 hiện lựa chọn/khóa trả lời lại; trả thành công. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Mod, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Dữ liệu kết quả theo bước: Bảo hiện USER nhưng gửi R1011 khi ADMIN; Lan USER→MODERATOR, R1011 Đã chấp nhận |
| E5.1 | REJECTED | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. Dữ liệu kết quả theo bước: R1011=Đã chấp nhận; quyết định cũ không bị ghi đè |
| E6.1 | REJECTED | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. Dữ liệu kết quả theo bước: R1011=Đã từ chối; quyết định cũ không bị ghi đè |
| E7.1 | REJECTED | Hệ thống dùng mốc gửi+7×24 h, đánh dấu Hết hiệu lực khi chưa trả lời, M07 hiện Đã hết hạn và không cho chọn; từ chối yêu cầu trả lời, giữ role. Dữ liệu kết quả theo bước: R1011 gửi 05/11 10:00, xử lý 12/11 10:00 hoặc muộn hơn, không phải T chuẩn |
| E8.1 | REJECTED | Hệ thống từ chối trả lời bản cũ, không cấp role; giữ thông báo mới riêng và vô hiệu lựa chọn bản cũ, không tự gọi nguyên nhân bị thay là hết hạn. Dữ liệu kết quả theo bước: R1011 cũ Hết hiệu lực do R1013 Mod mới cùng Lan; N1013 khác N1011 |
| E9.1 | REJECTED | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. Dữ liệu kết quả theo bước: R1011=Đã chấp nhận; quyết định cũ không bị ghi đè |
| E10.1 | REJECTED | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. Dữ liệu kết quả theo bước: R1011=Đã từ chối; quyết định cũ không bị ghi đè |
| E11.1 | REJECTED | Hệ thống dùng mốc gửi+7×24 h, đánh dấu Hết hiệu lực khi chưa trả lời, M07 hiện Đã hết hạn và không cho chọn; từ chối yêu cầu trả lời, giữ role. Dữ liệu kết quả theo bước: R1011 gửi 05/11 10:00, xử lý 12/11 10:00 hoặc muộn hơn, không phải T chuẩn |
| E12.1 | REJECTED | Hệ thống từ chối trả lời bản cũ, không cấp role; giữ thông báo mới riêng và vô hiệu lựa chọn bản cũ, không tự gọi nguyên nhân bị thay là hết hạn. Dữ liệu kết quả theo bước: R1011 cũ Hết hiệu lực do R1013 Mod mới cùng Lan; N1013 khác N1011 |
| E13.1 | REJECTED | Hệ thống từ chối đọc/phản hồi hộ đề xuất, không đổi role hoặc để lộ thông báo người khác. Dữ liệu kết quả theo bước: R1011 thuộc Bình, actor Lan |
| E14.1 | REJECTED | Hệ thống từ chối Chấp nhận và giữ role, không tự đặt trạng thái Đã từ chối/Hết hiệu lực hoặc khẳng định có thể thử lại; phần trạng thái bản còn GAP001. Dữ liệu kết quả theo bước: R1011 Mod nhưng Lan hiện MODERATOR/ADMIN; hoặc đề xuất Admin nhưng Lan hiện ADMIN |
| E15.1 | REJECTED | Hệ thống từ chối Chấp nhận, không đổi role; trạng thái đề xuất/khả năng thử lại chưa chốt ở GAP001, không giả tiêu thụ một lượt hợp lệ. Dữ liệu kết quả theo bước: Lan chuyển DEACTIVATED/BANNED trước xử lý; chưa có thay đổi role từ yêu cầu này |
| E16.2 | REJECTED | Hệ thống không xác nhận được đúng người nhận, từ chối phản hồi và không đổi role; biết ID không cấp quyền xem thông báo hoặc nhận vai trò. Dữ liệu kết quả theo bước: R1011 không có trả lời hợp lệ mới |
| E17.4 | SUCCESS | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER/MODERATOR; đổi đúng một vai trò MODERATOR→ADMIN ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Mai, thao tác chấp nhận đề xuất Admin, đối tượng Mai, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Mai. Dữ liệu kết quả theo bước: Mai; loại=Admin; lựa chọn=Chấp nhận; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn |
| E18.4 | SUCCESS | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Không chạy bộ kiểm ACTIVE/vai trò của nhánh Chấp nhận; giữ vai trò MODERATOR, chuyển Đã từ chối; không có thay đổi vai trò để ghi log. M07 hiện lựa chọn Từ chối trên thông báo, khóa trả lời lại và trả kết quả cho Mai. Dữ liệu kết quả theo bước: Mai; loại=Admin; lựa chọn=Từ chối; vai trò sau=MODERATOR; thông báo được giữ, hiện lựa chọn đã chọn |
| E19.2 | SUCCESS | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Không chạy bộ kiểm ACTIVE/vai trò của nhánh Chấp nhận; giữ vai trò ADMIN, chuyển Đã từ chối; không có thay đổi vai trò để ghi log. M07 hiện lựa chọn Từ chối trên thông báo, khóa trả lời lại và trả kết quả cho Lan. Dữ liệu kết quả theo bước: Lan; loại=Mod; lựa chọn=Từ chối; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn |
| E20.2 | REJECTED | Hệ thống kiểm chủ/hiệu lực rồi từ chối Chấp nhận vì hiện không còn USER để nhận Mod; giữ ADMIN. Không tự quyết trạng thái đề xuất hoặc quyền thử lại khi nguồn còn GAP001. Dữ liệu kết quả theo bước: Lan ADMIN→ADMIN; không có log đổi role thành công |

### SC-M07-006 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở trang Thông báo để phản hồi đề xuất R841. | D-PROP: N841 của Lan, gắn đề xuất R841 làm Mod do Admin gửi 03/11/2026 09:00+07, Chưa trả lời; hết hạn 10/11 09:00. Lúc thao tác 09/11 10:00, Lan ACTIVE/USER, xong Bước 3. N841 là snapshot riêng, không cộng vào D-NOT55. | M2 | FR-M07-05.02 |
| M2 | SYSTEM | Hệ thống kiểm quyền xem danh sách của Lan, tải N841 từ dữ liệu đã lưu cùng trạng thái đề xuất hiện tại; R841 còn hiệu lực, chưa trả lời nên hiện Chấp nhận/Từ chối ở EP-PROPOSAL. Chỉ xem danh sách không tự đổi trạng thái đọc. | N841/R841 đúng Lan; USER; hai lựa chọn còn dùng được; giờ 09/11 10:00 trước 10/11 09:00 | M3 | FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.14, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20 |
| M3 | ACT-002 | Lan chọn Chấp nhận trên N841. | R841 đề xuất làm Mod; điều kiện tài khoản/vai trò và hiệu lực phải được kiểm lại khi xử lý lựa chọn | M4 | FR-M07-02.15 |
| M4 | SYSTEM | Hệ thống kiểm lại đúng người nhận, hiệu lực/chưa trả lời và vai trò/tài khoản M10 hiện tại; chuyển lựa chọn cho M10 và hoàn tất đổi vai trò MODERATOR ngay. Ghi đề xuất Đã chấp nhận, hiện lựa chọn trên N841, khóa chọn lại và trả kết quả trong danh sách thông báo. | Lan USER→MODERATOR; R841 Đã chấp nhận; N841 hiện lựa chọn đã chấp nhận, không còn lựa chọn mới; không xóa N841 | END:SUCCESS | FR-M07-02.15, FR-M07-02.28, BR-M07-20, FR-M10-03.01, FR-M10-03.02, FR-M10-03.04, FR-M10-03.10, FR-M10-03.11 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm lại đúng người nhận, hiệu lực/chưa trả lời và vai trò/tài khoản M10 hiện tại; chuyển lựa chọn cho M10 và hoàn tất đổi vai trò MODERATOR ngay. Ghi đề xuất Đã chấp nhận, hiện lựa chọn trên N841, khóa chọn lại và trả kết quả trong danh sách thông báo. Dữ liệu kết quả theo bước: Lan USER→MODERATOR; R841 Đã chấp nhận; N841 hiện lựa chọn đã chấp nhận, không còn lựa chọn mới; không xóa N841 |
| E1.2 | SUCCESS | Hệ thống kiểm đúng người nhận/hiệu lực, ghi R841 Đã từ chối, giữ vai trò USER; hiện lựa chọn đã từ chối trên N841, khóa chọn lại và trả kết quả. Đây là hoàn thành phản hồi của actor. Dữ liệu kết quả theo bước: Lan USER→USER; R841 Đã từ chối; N841 được giữ |
| E2.4 | SUCCESS | Hệ thống kiểm lại điều kiện M10, đổi vai trò ADMIN ngay; ghi Đã chấp nhận, hiện lựa chọn và khóa chọn lại, giữ thông báo. Dữ liệu kết quả theo bước: Lan USER→ADMIN; R842 Đã chấp nhận |
| E3.1 | REJECTED | Hệ thống từ chối nhận lựa chọn mới, giữ quyết định và vai trò đã có, hiện lựa chọn đã chọn trên thông báo. Dữ liệu kết quả theo bước: R841 còn hiệu lực lúc M2; trước xử lý M4 đã Đã từ chối; người nhận vẫn USER |
| E4.1 | REJECTED | Hệ thống dùng trạng thái M10, hiện “Đã hết hạn”, không cho Chấp nhận/Từ chối, giữ nguyên vai trò. Dữ liệu kết quả theo bước: R841 gửi 03/11 09:00; M2 lúc 09/11 10:00 còn hạn; lựa chọn xử lý 10/11 09:00:01 đã quá hạn, chưa trả lời |
| E5.1 | REJECTED | Hệ thống từ chối lựa chọn trên đề xuất cũ, giữ thông báo mới riêng; không tự gán nhãn hết hạn cho nguyên nhân thay thế. Dữ liệu kết quả theo bước: R841 còn hiệu lực lúc M2; trước M4 có R843 mới cùng loại/cùng người nên R841 Hết hiệu lực; N843 khác N841 |
| E6.1 | REJECTED | Hệ thống từ chối chấp nhận theo M10, không đổi vai trò hoặc ghi một lần chấp nhận thành công giả. Nhận kết quả từ chối của M10. Trạng thái đề xuất sau lần xử lý và khả năng thử lại thuộc GAP-SC-M07-003. Dữ liệu kết quả theo bước: R841 đề xuất Mod nhưng Lan đã là ADMIN ở lúc chọn |
| E7.1 | REJECTED | Hệ thống từ chối chấp nhận theo M10, giữ vai trò; không dùng điều kiện ACTIVE lúc mở danh sách thay điều kiện khi chọn. Nhận kết quả từ chối của M10. Trạng thái đề xuất sau lần xử lý và khả năng thử lại thuộc GAP-SC-M07-003. Dữ liệu kết quả theo bước: Lan chuyển DEACTIVATED/BANNED trước xử lý lựa chọn |
| E8.2 | REJECTED | Hệ thống trả thông báo của Lan với lựa chọn đã từ chối, không hiện hai lựa chọn còn dùng được và không nhận quyết định mới. Dữ liệu kết quả theo bước: R841 đã Đã từ chối; vai trò USER |
| E9.2 | REJECTED | Hệ thống trả thông báo hiện Đã hết hạn theo M10, không cho chọn Chấp nhận/Từ chối, không đổi vai trò. Dữ liệu kết quả theo bước: R841 gửi 01/11 09:00; lúc mở 09/11 10:00 đã quá 7×24 giờ, chưa trả lời |
| E10.2 | REJECTED | Hệ thống trả thông báo cũ không còn lựa chọn có hiệu lực và giữ thông báo mới riêng; không gán nhãn hết hạn cho nguyên nhân thay thế. Dữ liệu kết quả theo bước: R841 cũ Hết hiệu lực; R843 mới cùng loại/cùng Lan còn hiệu lực, N843 mới khác N841 |
| E11.1 | REJECTED | Hệ thống không hiển thị thông báo đề xuất của Bình qua danh sách/ID cho Lan và không cho phản hồi hộ. Dữ liệu kết quả theo bước: N841 trong snapshot nhánh thuộc U-BINH |
| E12.1 | REJECTED | Hệ thống từ chối phản hồi, không đổi vai trò hoặc quyết định của người nhận thật. Dữ liệu kết quả theo bước: Lan gửi lựa chọn cho R841 của Bình |
| E13.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E14.4 | SUCCESS | Hệ thống kiểm điều kiện M10 và đổi vai trò ADMIN ngay, ghi Đã chấp nhận, hiện lựa chọn/khóa chọn lại và giữ N844. Dữ liệu kết quả theo bước: Mai MODERATOR→ADMIN; R844 Đã chấp nhận |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ProposalNotificationActions {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -fieldErrors Map~String_String~
        -view ProposalResponseReceipt nullable
        +read(input) Promise~ProposalView~
        +respond(input) Promise~ProposalResponseReceipt~
      }
    }
    namespace API {
      class AdministrationApi {
        +read(input) Promise~ProposalView~
        +respond(input) Promise~ProposalResponseReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class ProposalResponseReceipt {
        +proposalId Long
        +status ProposalStatus
        +role UserRole
        +chosenAction ProposalResponse nullable
      }
    }
    ProposalNotificationActions --> AdministrationApi
    AdministrationApi --> SharedApi
    ProposalNotificationActions --> ProposalResponseReceipt
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M10-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop--dark.dc.html): đã đọc control/label: “H”, “Phạm Ngọc Lan”, “Thao tác vai trò”, “Đề xuất làm Mod”, “Đề xuất làm Admin”.
- [SCR-M10-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop.dc.html): đã đọc control/label: “H”, “Phạm Ngọc Lan”, “Thao tác vai trò”, “Đề xuất làm Mod”, “Đề xuất làm Admin”.
- [SCR-M10-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--forbidden--desktop.dc.html): đã đọc control/label: “H”, “Bảo”, “Thao tác vai trò”, “Thu hồi Admin”.
- [SCR-M10-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--pending--desktop.dc.html): đã đọc control/label: “H”, “Phạm Ngọc Lan”, “Thao tác vai trò”, “Đề xuất làm Mod”.
- [SCR-M10-02--target-admin-by-root--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-admin-by-root--desktop.dc.html): đã đọc control/label: “A”, “Bảo”, “Thao tác vai trò”, “Thu hồi Admin”.
- [SCR-M10-02--target-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-mod--desktop.dc.html): đã đọc control/label: “H”, “Minh”, “Thao tác vai trò”, “Giáng cấp về USER”, “Xem thao tác”.

## 4. Server: declaring owner, implementation và entity

Boundary là `RoleProposalController`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

```mermaid
classDiagram
    direction TB
    namespace ExecutionState {
      class FlowPlan {
        +action FlowAction
        +context FlowContext
      }
      class FlowContext {
        +actor ActorContext
        +input FlowInput
        +proposal Proposal nullable
      }
    }
    namespace Entry {
      class RoleProposalController {
        +execute(principal,input) ProposalResponseReceipt
      }
    }
    namespace Service {
      class AdministrationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) ProposalResponseReceipt
      }
      class RoleService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Proposal) Proposal
        +proposalRepositoryFindForUpdateStep(context FlowContext, proposalId Long) Proposal
        +proposalExpireIfDueStep(context FlowContext, now Instant) void
        +proposalRespondStep(context FlowContext, decision ProposalResponse, now Instant) void
        +proposalRepositorySaveStep(context FlowContext, entity Proposal) Proposal
      }
      class AdministrationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) ProposalResponseReceipt
      }
      class RoleServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Proposal) Proposal
        +proposalRepositoryFindForUpdateStep(context FlowContext, proposalId Long) Proposal
        +proposalExpireIfDueStep(context FlowContext, now Instant) void
        +proposalRespondStep(context FlowContext, decision ProposalResponse, now Instant) void
        +proposalRepositorySaveStep(context FlowContext, entity Proposal) Proposal
      }
    }
    namespace Repository {
      class ProposalRepository {
        +findForUpdate(proposalId Long) Proposal
        +save(entity Proposal) Proposal
      }
    }
    namespace Entities {
      class Proposal {
        -Long id
        -ProposalType type
        -Instant sentAt
        -ProposalStatus status
        -User sender
        -User nominee
        -Notification notificationByProposal
        +Proposal(ProposalType type, Instant sentAt, ProposalStatus status, User sender, User nominee)
        +expireIfDue(now Instant) void
        +respond(decision ProposalResponse, now Instant) void
      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class UserAccountService {
        +lockUsersOrdered(ids List~Long~) LockedUsers
      }
      class UserRoleService {
        +acceptProposalRole(actorId Long, type ProposalType) RoleChangeOutcome
      }
      class AdministrationAuditAdapter {
        +append(entry AuditEntry) AuditRef
      }
      class NotificationService {
        +refreshProposalActions(proposalId Long) DeliveryPlan
      }
      class AdministrationDelivery {
        +afterCommit(plan DeliveryPlan) void
      }
    }
    AdministrationWorkflowServiceImpl ..|> AdministrationWorkflowService
    RoleServiceImpl ..|> RoleService
    AdministrationWorkflowService --> RoleService
    AdministrationWorkflowService --> UserAccessService
    AdministrationWorkflowService --> UserAccountService
    RoleService --> ProposalRepository
    RoleService --> Proposal
    AdministrationWorkflowService --> UserRoleService
    AdministrationWorkflowService --> AdministrationAuditAdapter
    AdministrationWorkflowService --> NotificationService
    AdministrationWorkflowService --> AdministrationDelivery
    RoleProposalController --> AdministrationWorkflowService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `read` — `GET /api/v1/me/proposals/{id}` | `proposalId Long` | `ProposalView` | Xem lựa chọn hiện hành |
| `respond` — `POST /api/v1/me/proposals/{id}/accept or /decline` | `empty` | `ProposalResponseReceipt` | Chấp nhận hoặc từ chối |

Controller `RoleProposalController`; POST200/GET200, wrong recipient 404; expired/already answered 409; role/statusinvalid 403/409 typed reason không đổi role. Chỉ accept ghi AdminLog actor chính recipient, decline không tự thêm audit vì nguồn list không nêu. Cache authority invalidateaftercommit, FE refresh new role không chế đăng nhập lại. Endpoint bổ sung GET/me/proposal chỉ own, Notification owner query same view. Gap state invalid làm flow chưa tick hoàn tất.

## 6. Call order, transaction và failure

1. `AdministrationWorkflowService.execute(actor ActorContext, input FlowInput) → ProposalResponseReceipt`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `RoleService.plan(actor ActorContext, input FlowInput) → ProposalResponseReceipt`: Điểm vào Role Service nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `UserAccountService.lockUsersOrdered(ids List~Long~) → LockedUsers`: Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

5. `ProposalRepository.findForUpdate(proposalId Long) → Proposal`: Repository Proposal Repository chỉ truy vấn bảng owner, khóa row FOR UPDATE trong transaction; entity trả về do ORM hydrate implicit. Recheck scope, status và Clock sau khi chờ lock. Không gọi constructor để dựng lại row đã có.

6. `Proposal.expireIfDue(now Instant) → void`: Nếu PENDING và now>=sentAt+7×24 h→EXPIRED bền ở read/write, role không đổi; response expired sau commit, không throw rollback làm row pending lại. Lazyexpirykojob/koaudit.

7. `UserRoleService.acceptProposalRole(actorId Long, type ProposalType) → RoleChangeOutcome`: Chỉ nhánh accept:own recipient ACTIVE, currentrole eligible USER→MODERATOR; USER/MODERATOR→ADMIN. Không recheck sender cũ/điểm/xác minh đăng ký mới, không grant root. Role/statusinvalidphảnồikhôngđổirole, proposalstate GAP001 không tự chốt.

8. `Proposal.respond(decision ProposalResponse, now Instant) → void`: Pendingunexpiredđúngrecipient:accept→ACCEPTED, decline→DECLINED không đổi role. Hai HTTP request độc lập; đã trả lời/bị thay 409. Invalid currentrole/account không tự expire/decline/giữ pending như luật đã chốt.

9. `ProposalRepository.save(entity Proposal) → Proposal`: Lưu new row hoặc managed mutation của Proposal; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

10. `AdministrationAuditAdapter.append(entry AuditEntry) → AuditRef`: Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

11. `NotificationService.refreshProposalActions(proposalId Long) → DeliveryPlan`: Giữ Notification, lấy status owner để khóa reply, hiện lựa chọn đã chọn; không xóa N hoặc bắt tự mark read.

12. `AdministrationDelivery.afterCommit(plan DeliveryPlan) → void`: Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as ProposalNotificationActions
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Xem lựa chọn hiện hành
    U->>P: read(input)
    P->>A: read(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/me/proposals/{id}
    alt valid result
    S-->>H: ProposalView
    H-->>A: typed data
    A-->>P: ProposalView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Chấp nhận hoặc từ chối
    U->>P: respond(input)
    P->>A: respond(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/me/proposals/{id}/accept or /decline
    alt valid result
    S-->>H: ProposalResponseReceipt
    H-->>A: typed data
    A-->>P: ProposalResponseReceipt
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Xem lựa chọn hiện hành; page lấy proposal Id Long từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/me/proposals/{id}; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Chấp nhận hoặc từ chối; page lấy empty từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng POST /api/v 1/me/proposals/{id}/accept or /decline; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

14. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

15. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

16. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

17. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

18. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

19. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

20. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

<!-- sequence-steps:authored:end -->

## 8. Sequence server — execution contract

```mermaid
sequenceDiagram
    autonumber
    participant E as RoleProposalController
    participant C1 as AdministrationWorkflowService
    participant C2 as RoleService
    participant C3 as UserAccessService
    participant C4 as UserAccountService
    participant C5 as ProposalRepository
    participant C6 as Proposal
    participant C7 as UserRoleService
    participant C8 as AdministrationAuditAdapter
    participant C9 as NotificationService
    participant C10 as AdministrationDelivery
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    opt matching mutation request only, recheck current guards
    C1->>C4: lockUsersOrdered(ids List~Long~)
    C4-->>C1: LockedUsers
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: proposalRepositoryFindForUpdateStep(context FlowContext, proposalId Long)
    C2->>C5: findForUpdate(proposalId Long)
    C5-->>C2: Proposal
    C2-->>C1: Proposal
    end
    opt PENDING and current time reaches expiry
    C1->>C2: proposalExpireIfDueStep(context FlowContext, now Instant)
    C2->>C6: expireIfDue(now Instant)
    C2-->>C1: step applied
    end
    opt accept request only, never decline or read
    C1->>C7: acceptProposalRole(actorId Long, type ProposalType)
    C7-->>C1: RoleChangeOutcome
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: proposalRespondStep(context FlowContext, decision ProposalResponse, now Instant)
    C2->>C6: respond(decision ProposalResponse, now Instant)
    C2-->>C1: step applied
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: proposalRepositorySaveStep(context FlowContext, entity Proposal)
    C2->>C5: save(entity Proposal)
    C5-->>C2: Proposal
    C2-->>C1: Proposal
    end
    C1->>C8: append(entry AuditEntry)
    C8-->>C1: AuditRef
    opt matching committed mutation outcome only
    C1->>C9: refreshProposalActions(proposalId Long)
    C9-->>C1: DeliveryPlan
    end
    opt matching committed mutation outcome only
    C1->>C10: afterCommit(plan DeliveryPlan)
    end
    C1-->>E: ProposalResponseReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu RoleService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. RoleService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

7. `UserAccountService` trả Locked Users cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Workflow gọi RoleService.proposalRepositoryFindForUpdateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

9. Repository Proposal Repository chỉ truy vấn bảng owner, khóa row FOR UPDATE trong transaction; entity trả về do ORM hydrate implicit. Recheck scope, status và Clock sau khi chờ lock. Không gọi constructor để dựng lại row đã có.

10. `ProposalRepository` trả Proposal cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

11. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

12. Workflow gọi RoleService.proposalExpireIfDueStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

13. Nếu PENDING và now>=sentAt+7×24 h→EXPIRED bền ở read/write, role không đổi; response expired sau commit, không throw rollback làm row pending lại. Lazyexpirykojob/koaudit.

14. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

15. Chỉ nhánh accept:own recipient ACTIVE, currentrole eligible USER→MODERATOR; USER/MODERATOR→ADMIN. Không recheck sender cũ/điểm/xác minh đăng ký mới, không grant root. Role/statusinvalidphảnồikhôngđổirole, proposalstate GAP001 không tự chốt.

16. `UserRoleService` trả Role Change Outcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

17. Workflow gọi RoleService.proposalRespondStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

18. Pendingunexpiredđúngrecipient:accept→ACCEPTED, decline→DECLINED không đổi role. Hai HTTP request độc lập; đã trả lời/bị thay 409. Invalid currentrole/account không tự expire/decline/giữ pending như luật đã chốt.

19. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

20. Workflow gọi RoleService.proposalRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

21. Lưu new row hoặc managed mutation của Proposal; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

22. `ProposalRepository` trả Proposal cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

23. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

24. Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

25. `AdministrationAuditAdapter` trả Audit Ref cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

26. Giữ Notification, lấy status owner để khóa reply, hiện lựa chọn đã chọn; không xóa N hoặc bắt tự mark read.

27. `NotificationService` trả Delivery Plan cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

28. Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

29. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M10-004

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Lan chọn Từ chối đề xuất Mod còn hiệu lực | E1.1 | FR-M10-03.03, FR-M10-03.01, FR-M10-03.02, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |
| E2 | user-choice | M1 | Lan USER nhận đề xuất Admin của An gốc và chọn Chấp nhận | E2.1 | FR-M10-07.06, FR-M10-03.07, FR-M10-03.08, BR-M10-07, BR-M10-27, FR-M10-03.09, FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |
| E3 | user-choice | M1 | Lan được đề xuất Admin khi là Mod nhưng đã bị giáng về USER trước trả lời, vẫn ACTIVE | E3.1 | FR-M10-03.09, FR-M10-03.10, BR-M10-27, FR-M10-03.07, FR-M10-03.08, FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |
| E4 | system | M4 | Bảo đã từ chức/mất ADMIN sau khi gửi hợp lệ R1011, Lan vẫn đủ điều kiện nhận Mod | E4.1 | FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, BR-M10-21 |
| E5 | system | M2 | R1011 đã Đã chấp nhận trước khi mở phản hồi | E5.1 | FR-M10-03.04, FR-M10-03.06, BR-M10-07 |
| E6 | system | M2 | R1011 đã Đã từ chối trước khi mở phản hồi | E6.1 | FR-M10-03.04, FR-M10-03.06, BR-M10-07 |
| E7 | system | M2 | Đã đủ 7×24 h trước khi mở phản hồi | E7.1 | FR-M10-02.10, FR-M10-03.08, BR-M10-07, FR-M07-02.31 |
| E8 | system | M2 | Đề xuất đã bị bản mới cùng loại thay trước khi mở phản hồi | E8.1 | FR-M10-02.08, FR-M10-03.08, BR-M10-27, FR-M07-02.30, FR-M07-02.32 |
| E9 | system | M4 | R1011 đã Đã chấp nhận sau lúc hiển thị, trước xử lý lựa chọn | E9.1 | FR-M10-03.04, FR-M10-03.06, BR-M10-07 |
| E10 | system | M4 | R1011 đã Đã từ chối sau lúc hiển thị, trước xử lý lựa chọn | E10.1 | FR-M10-03.04, FR-M10-03.06, BR-M10-07 |
| E11 | system | M4 | Đã đủ 7×24 h sau lúc hiển thị, trước xử lý lựa chọn | E11.1 | FR-M10-02.10, FR-M10-03.08, BR-M10-07, FR-M07-02.31 |
| E12 | system | M4 | Đề xuất đã bị bản mới cùng loại thay sau lúc hiển thị, trước xử lý lựa chọn | E12.1 | FR-M10-02.08, FR-M10-03.08, BR-M10-27, FR-M07-02.30, FR-M07-02.32 |
| E13 | system | M2 | Người trả lời không phải người nhận | E13.1 | FR-M10-03.07, FR-M07-05.05 |
| E14 | system | M4 | Lúc Chấp nhận role không còn hợp lệ | E14.1 | FR-M10-03.10, BR-M10-27 |
| E15 | system | M4 | Lúc Chấp nhận account không ACTIVE | E15.1 | FR-M10-03.11, BR-M10-05 |
| E16 | system | M1 | ACT-001 — Guest không có phiên xác định chủ đề xuất nên không được phản hồi hộ. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E16.1 | FR-M10-03.07, FR-M07-05.05 |
| E17 | system | M1 | ACT-008 — Mai MODERATOR ACTIVE trả lời đề xuất Admin R1012 của chính Mai do An gốc gửi; lựa chọn Chấp nhận. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E17.1 | FR-M10-07.06, FR-M10-03.07, FR-M10-03.08, BR-M10-07, BR-M10-27, FR-M10-03.03, FR-M10-03.09, FR-M10-03.01, FR-M10-03.02, FR-M10-03.04, FR-M10-03.06, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |
| E18 | system | M1 | ACT-008 — Mai MODERATOR ACTIVE trả lời đề xuất Admin R1012 của chính Mai do An gốc gửi; lựa chọn Từ chối. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E18.1 | FR-M10-07.06, FR-M10-03.07, FR-M10-03.08, BR-M10-07, BR-M10-27, FR-M10-03.03, FR-M10-03.09, FR-M10-03.01, FR-M10-03.02, FR-M10-03.04, FR-M10-03.06, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |
| E19 | system | M1 | ACT-007 — Lan nay là ADMIN không gốc do đã nhận đề xuất Admin khác loại; bản Mod R1011 vẫn hiệu lực. Lan chọn Từ chối trực tiếp, không phải thử lại sau một lần Chấp nhận lỗi. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E19.1 | FR-M10-03.03, BR-M10-27, FR-M10-03.01, FR-M10-03.02, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |
| E20 | system | M1 | ACT-007 — Lan đã là ADMIN qua đề xuất khác loại, bấm Chấp nhận R1011 Mod còn hiệu lực thì bị guard role từ chối; chưa chốt trạng thái bản sau lỗi. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E20.1 | FR-M10-03.01, FR-M10-03.10, BR-M10-27 |

#### SC-M10-004/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | ACT-002 | Lan chọn Từ chối R1011. — R1011 đúng Lan, Chưa trả lời/chưa bị thay, T trước hạn — E1.2 — FR-M10-03.03 |
| E1.2 | SYSTEM | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Không chạy bộ kiểm ACTIVE/vai trò của nhánh Chấp nhận; giữ vai trò USER, chuyển Đã từ chối; không có thay đổi vai trò để ghi log. M07 hiện lựa chọn Từ chối trên thông báo, khóa trả lời lại và trả kết quả cho Lan. — Lan; loại=Mod; lựa chọn=Từ chối; vai trò sau=USER; thông báo được giữ, hiện lựa chọn đã chọn — END:SUCCESS — FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |

#### SC-M10-004/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | ACT-002 | Lan mở thông báo R1012 đề xuất Admin do An gốc gửi. — Lan USER ACTIVE; R1012 gửi 05/11 10:00, hạn 12/11 10:00, chưa trả lời/bị thay — E2.2 — FR-M10-07.06 |
| E2.2 | SYSTEM | Hệ thống xác nhận người nhận và hiệu lực, trả hai lựa chọn; không gán ADMIN trước quyết định. — R1012 loại Admin, người nhận Lan; T trước hạn — E2.3 — FR-M10-03.07, FR-M10-03.08, BR-M10-07, BR-M10-27 |
| E2.3 | ACT-002 | Lan chọn Chấp nhận R1012. — Vai trò lúc xử lý USER, account ACTIVE — E2.4 — FR-M10-03.09 |
| E2.4 | SYSTEM | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER/MODERATOR; đổi đúng một vai trò USER→ADMIN ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Admin, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Lan. — Lan; loại=Admin; lựa chọn=Chấp nhận; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn — END:SUCCESS — FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |

#### SC-M10-004/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-002 | Lan mở R1012 đề xuất Admin của mình. — Role lúc gửi MODERATOR, hiện USER; ACTIVE; R1012 còn hiệu lực — E3.2 — FR-M10-03.09, FR-M10-03.10, BR-M10-27 |
| E3.2 | SYSTEM | Hệ thống kiểm ownership/hiệu lực và trả lựa chọn, không vô hiệu chỉ vì Mod đã thành USER. — USER vẫn là role nguồn hợp lệ của đề xuất Admin — E3.3 — FR-M10-03.07, FR-M10-03.08, FR-M10-03.10, BR-M10-27 |
| E3.3 | ACT-002 | Lan chọn Chấp nhận nhận Admin. — Hiện USER ACTIVE, đúng R1012 — E3.4 — FR-M10-03.09 |
| E3.4 | SYSTEM | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER/MODERATOR; đổi đúng một vai trò USER→ADMIN ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Admin, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Lan. — Lan; loại=Admin; lựa chọn=Chấp nhận; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn — END:SUCCESS — FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |

#### SC-M10-004/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống kiểm chủ đề xuất, hiệu lực, Lan hiện USER/ACTIVE; không kiểm lại quyền người gửi cũ vì M10 không đặt điều kiện này. Đổi Lan MODERATOR, bản Đã chấp nhận, M07 hiện lựa chọn/khóa trả lời lại; trả thành công. Ghi thêm nhật ký Admin: người làm Lan, thao tác chấp nhận đề xuất Mod, đối tượng Lan, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. — Bảo hiện USER nhưng gửi R1011 khi ADMIN; Lan USER→MODERATOR, R1011 Đã chấp nhận — END:SUCCESS — FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, BR-M10-21 |

#### SC-M10-004/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. — R1011=Đã chấp nhận; quyết định cũ không bị ghi đè — END:REJECTED — FR-M10-03.04, FR-M10-03.06, BR-M10-07 |

#### SC-M10-004/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. — R1011=Đã từ chối; quyết định cũ không bị ghi đè — END:REJECTED — FR-M10-03.04, FR-M10-03.06, BR-M10-07 |

#### SC-M10-004/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống dùng mốc gửi+7×24 h, đánh dấu Hết hiệu lực khi chưa trả lời, M07 hiện Đã hết hạn và không cho chọn; từ chối yêu cầu trả lời, giữ role. — R1011 gửi 05/11 10:00, xử lý 12/11 10:00 hoặc muộn hơn, không phải T chuẩn — END:REJECTED — FR-M10-02.10, FR-M10-03.08, BR-M10-07, FR-M07-02.31 |

#### SC-M10-004/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống từ chối trả lời bản cũ, không cấp role; giữ thông báo mới riêng và vô hiệu lựa chọn bản cũ, không tự gọi nguyên nhân bị thay là hết hạn. — R1011 cũ Hết hiệu lực do R1013 Mod mới cùng Lan; N1013 khác N1011 — END:REJECTED — FR-M10-02.08, FR-M10-03.08, BR-M10-27, FR-M07-02.30, FR-M07-02.32 |

#### SC-M10-004/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. — R1011=Đã chấp nhận; quyết định cũ không bị ghi đè — END:REJECTED — FR-M10-03.04, FR-M10-03.06, BR-M10-07 |

#### SC-M10-004/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống từ chối lần trả lời mới, hiện/giữ lựa chọn đã có và khóa chọn lại; không đổi role lần nữa. — R1011=Đã từ chối; quyết định cũ không bị ghi đè — END:REJECTED — FR-M10-03.04, FR-M10-03.06, BR-M10-07 |

#### SC-M10-004/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | SYSTEM | Hệ thống dùng mốc gửi+7×24 h, đánh dấu Hết hiệu lực khi chưa trả lời, M07 hiện Đã hết hạn và không cho chọn; từ chối yêu cầu trả lời, giữ role. — R1011 gửi 05/11 10:00, xử lý 12/11 10:00 hoặc muộn hơn, không phải T chuẩn — END:REJECTED — FR-M10-02.10, FR-M10-03.08, BR-M10-07, FR-M07-02.31 |

#### SC-M10-004/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | SYSTEM | Hệ thống từ chối trả lời bản cũ, không cấp role; giữ thông báo mới riêng và vô hiệu lựa chọn bản cũ, không tự gọi nguyên nhân bị thay là hết hạn. — R1011 cũ Hết hiệu lực do R1013 Mod mới cùng Lan; N1013 khác N1011 — END:REJECTED — FR-M10-02.08, FR-M10-03.08, BR-M10-27, FR-M07-02.30, FR-M07-02.32 |

#### SC-M10-004/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | SYSTEM | Hệ thống từ chối đọc/phản hồi hộ đề xuất, không đổi role hoặc để lộ thông báo người khác. — R1011 thuộc Bình, actor Lan — END:REJECTED — FR-M10-03.07, FR-M07-05.05 |

#### SC-M10-004/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | SYSTEM | Hệ thống từ chối Chấp nhận và giữ role, không tự đặt trạng thái Đã từ chối/Hết hiệu lực hoặc khẳng định có thể thử lại; phần trạng thái bản còn GAP001. — R1011 Mod nhưng Lan hiện MODERATOR/ADMIN; hoặc đề xuất Admin nhưng Lan hiện ADMIN — END:REJECTED — FR-M10-03.10, BR-M10-27 |

#### SC-M10-004/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | SYSTEM | Hệ thống từ chối Chấp nhận, không đổi role; trạng thái đề xuất/khả năng thử lại chưa chốt ở GAP001, không giả tiêu thụ một lượt hợp lệ. — Lan chuyển DEACTIVATED/BANNED trước xử lý; chưa có thay đổi role từ yêu cầu này — END:REJECTED — FR-M10-03.11, BR-M10-05 |

#### SC-M10-004/E16 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E16.1 | ACT-001 | Guest gửi yêu cầu Chấp nhận R1011. — Không có phiên U-LAN, chỉ biết ID đề xuất — E16.2 — FR-M10-03.07 |
| E16.2 | SYSTEM | Hệ thống không xác nhận được đúng người nhận, từ chối phản hồi và không đổi role; biết ID không cấp quyền xem thông báo hoặc nhận vai trò. — R1011 không có trả lời hợp lệ mới — END:REJECTED — FR-M10-03.07, FR-M07-05.05 |

#### SC-M10-004/E17 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E17.1 | ACT-008 | Mai mở R1012 đề xuất Admin của mình. — Mai MODERATOR ACTIVE; gửi 05/11 10:00, hạn 12/11 10:00; Chưa trả lời/chưa thay — E17.2 — FR-M10-07.06 |
| E17.2 | SYSTEM | Hệ thống kiểm đúng người nhận và hiệu lực, trả lựa chọn cho Mai, không bắt Mod vào Panel. — R1012 loại Admin, target U-MAI, T còn hạn — E17.3 — FR-M10-03.07, FR-M10-03.08, BR-M10-07, BR-M10-27 |
| E17.3 | ACT-008 | Mai chọn Chấp nhận R1012. — Role hiện MODERATOR, account ACTIVE; đúng chủ — E17.4 — FR-M10-03.03, FR-M10-03.09, BR-M10-27 |
| E17.4 | SYSTEM | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Kiểm ACTIVE và vai trò hiện tại USER/MODERATOR; đổi đúng một vai trò MODERATOR→ADMIN ngay, đề xuất→Đã chấp nhận. Không kiểm lại quyền người gửi cũ hoặc buộc xác minh đăng ký mới; không cấp dấu gốc. Ghi thêm nhật ký Admin: người làm Mai, thao tác chấp nhận đề xuất Admin, đối tượng Mai, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. M07 hiện lựa chọn Chấp nhận trên thông báo, khóa trả lời lại và trả kết quả cho Mai. — Mai; loại=Admin; lựa chọn=Chấp nhận; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn — END:SUCCESS — FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |

#### SC-M10-004/E18 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E18.1 | ACT-008 | Mai mở R1012 đề xuất Admin của mình. — Mai MODERATOR ACTIVE; gửi 05/11 10:00, hạn 12/11 10:00; Chưa trả lời/chưa thay — E18.2 — FR-M10-07.06 |
| E18.2 | SYSTEM | Hệ thống kiểm đúng người nhận và hiệu lực, trả lựa chọn cho Mai, không bắt Mod vào Panel. — R1012 loại Admin, target U-MAI, T còn hạn — E18.3 — FR-M10-03.07, FR-M10-03.08, BR-M10-07, BR-M10-27 |
| E18.3 | ACT-008 | Mai chọn Từ chối R1012. — Role hiện MODERATOR, account ACTIVE; đúng chủ — E18.4 — FR-M10-03.03, FR-M10-03.09, BR-M10-27 |
| E18.4 | SYSTEM | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Không chạy bộ kiểm ACTIVE/vai trò của nhánh Chấp nhận; giữ vai trò MODERATOR, chuyển Đã từ chối; không có thay đổi vai trò để ghi log. M07 hiện lựa chọn Từ chối trên thông báo, khóa trả lời lại và trả kết quả cho Mai. — Mai; loại=Admin; lựa chọn=Từ chối; vai trò sau=MODERATOR; thông báo được giữ, hiện lựa chọn đã chọn — END:SUCCESS — FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |

#### SC-M10-004/E19 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E19.1 | ACT-007 | Lan ADMIN chọn Từ chối R1011 Mod cũ của chính mình. — R1011 Mod còn Chưa trả lời/chưa thay, T còn hạn; trước đó Lan nhận Admin qua R1012 khác loại; actor U-LAN — E19.2 — FR-M10-03.03, BR-M10-27 |
| E19.2 | SYSTEM | Hệ thống kiểm đúng người nhận, bản chưa trả lời/chưa bị thay và thời điểm trước gửi+7×24 h. Không chạy bộ kiểm ACTIVE/vai trò của nhánh Chấp nhận; giữ vai trò ADMIN, chuyển Đã từ chối; không có thay đổi vai trò để ghi log. M07 hiện lựa chọn Từ chối trên thông báo, khóa trả lời lại và trả kết quả cho Lan. — Lan; loại=Mod; lựa chọn=Từ chối; vai trò sau=ADMIN; thông báo được giữ, hiện lựa chọn đã chọn — END:SUCCESS — FR-M10-03.01, FR-M10-03.02, FR-M10-03.03, FR-M10-03.04, FR-M10-03.06, FR-M10-03.07, FR-M10-03.08, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11, BR-M10-05, BR-M10-06, BR-M10-07, BR-M10-27, FR-M07-02.14, FR-M07-02.28, FR-M07-02.31, FR-M07-02.32, FR-M10-14.06, FR-M10-14.08, BR-M10-01, BR-M10-21 |

#### SC-M10-004/E20 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E20.1 | ACT-007 | Lan ADMIN gửi lựa chọn Chấp nhận R1011 Mod của chính mình. — R1011 Mod còn Chưa trả lời/chưa thay/còn hạn, nhưng Lan hiện ADMIN ACTIVE — E20.2 — FR-M10-03.01, FR-M10-03.10, BR-M10-27 |
| E20.2 | SYSTEM | Hệ thống kiểm chủ/hiệu lực rồi từ chối Chấp nhận vì hiện không còn USER để nhận Mod; giữ ADMIN. Không tự quyết trạng thái đề xuất hoặc quyền thử lại khi nguồn còn GAP001. — Lan ADMIN→ADMIN; không có log đổi role thành công — END:REJECTED — FR-M10-03.10, BR-M10-27 |

### SC-M07-006

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Người nhận chọn Từ chối đề xuất còn hiệu lực | E1.1 | FR-M07-02.16, FR-M07-02.28, BR-M07-20, FR-M10-03.03, FR-M10-03.04 |
| E2 | user-choice | M1 | Người dùng USER chấp nhận đề xuất làm Admin do ADMIN gốc gửi | E2.1 | FR-M07-05.02, FR-M07-02.14, FR-M07-03.04, FR-M07-05.01, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20, FR-M10-07.05, FR-M10-07.06, FR-M10-03.02, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11 |
| E3 | system | M4 | Đề xuất đã được trả lời sau lúc hiển thị, trước xử lý lựa chọn mới | E3.1 | FR-M07-02.28, FR-M10-03.06 |
| E4 | system | M4 | Đề xuất hết hạn sau lúc hiển thị, trước xử lý lựa chọn | E4.1 | FR-M07-02.31, BR-M07-20, FR-M10-02.10, FR-M10-03.08 |
| E5 | system | M4 | Đề xuất cũ bị thay sau lúc hiển thị, trước xử lý lựa chọn | E5.1 | FR-M07-02.30, FR-M07-02.32, BR-M07-20, FR-M10-02.08, FR-M10-03.08 |
| E6 | system | M4 | Vai trò không còn hợp lệ ở lúc chấp nhận | E6.1 | FR-M10-03.10 |
| E7 | system | M4 | Tài khoản không còn ACTIVE tại lúc chấp nhận | E7.1 | FR-M10-03.11 |
| E8 | user-choice | M1 | Đề xuất đã trả lời trước khi mở danh sách | E8.1 | FR-M07-05.02, FR-M07-02.28, FR-M10-03.06, FR-M07-05.05 |
| E9 | user-choice | M1 | Đề xuất đã hết hạn trước khi mở danh sách | E9.1 | FR-M07-05.02, FR-M07-02.31, BR-M07-20, FR-M10-02.10, FR-M07-05.05 |
| E10 | user-choice | M1 | Đề xuất đã bị thay thế trước khi mở danh sách | E10.1 | FR-M07-05.02, FR-M07-02.30, FR-M07-02.32, BR-M07-20, FR-M10-02.08, FR-M07-05.05 |
| E11 | system | M2 | Thông báo đề xuất không thuộc người đang xem | E11.1 | FR-M07-05.05, FR-M10-03.07 |
| E12 | system | M4 | Người gửi lựa chọn khác người được đề xuất | E12.1 | FR-M10-03.07 |
| E13 | system | M1 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M07-05.06 |
| E14 | system | M1 | ACT-003 — Người đang MODERATOR chấp nhận đề xuất làm Admin của ADMIN gốc. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M07-05.02, FR-M07-02.14, FR-M07-03.04, FR-M07-05.01, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20, FR-M10-07.05, FR-M10-03.02, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11 |

#### SC-M07-006/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | ACT-002 | Lan chọn Từ chối trên N841. — R841 còn hiệu lực, chưa trả lời; Lan USER — E1.2 — FR-M07-02.16 |
| E1.2 | SYSTEM | Hệ thống kiểm đúng người nhận/hiệu lực, ghi R841 Đã từ chối, giữ vai trò USER; hiện lựa chọn đã từ chối trên N841, khóa chọn lại và trả kết quả. Đây là hoàn thành phản hồi của actor. — Lan USER→USER; R841 Đã từ chối; N841 được giữ — END:SUCCESS — FR-M07-02.16, FR-M07-02.28, BR-M07-20, FR-M10-03.03, FR-M10-03.04 |

#### SC-M07-006/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | ACT-002 | Lan mở thông báo đề xuất làm Admin N842 của mình. — R842 do ADMIN gốc gửi, còn hiệu lực; Lan ACTIVE/USER — E2.2 — FR-M07-05.02, FR-M07-02.14 |
| E2.2 | SYSTEM | Hệ thống kiểm quyền của Lan, hiện R842 chưa trả lời và hai lựa chọn đúng hiệu lực. — Loại=Admin; giữ vai trò USER cho tới khi chấp nhận — E2.3 — FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.14, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20, FR-M10-07.05, FR-M10-07.06 |
| E2.3 | ACT-002 | Lan chọn Chấp nhận R842. — Đúng người nhận, ACTIVE/USER và đề xuất còn hiệu lực — E2.4 — FR-M07-02.15 |
| E2.4 | SYSTEM | Hệ thống kiểm lại điều kiện M10, đổi vai trò ADMIN ngay; ghi Đã chấp nhận, hiện lựa chọn và khóa chọn lại, giữ thông báo. — Lan USER→ADMIN; R842 Đã chấp nhận — END:SUCCESS — FR-M07-02.15, FR-M07-02.28, BR-M07-20, FR-M10-03.02, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11 |

#### SC-M07-006/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống từ chối nhận lựa chọn mới, giữ quyết định và vai trò đã có, hiện lựa chọn đã chọn trên thông báo. — R841 còn hiệu lực lúc M2; trước xử lý M4 đã Đã từ chối; người nhận vẫn USER — END:REJECTED — FR-M07-02.28, FR-M10-03.06 |

#### SC-M07-006/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống dùng trạng thái M10, hiện “Đã hết hạn”, không cho Chấp nhận/Từ chối, giữ nguyên vai trò. — R841 gửi 03/11 09:00; M2 lúc 09/11 10:00 còn hạn; lựa chọn xử lý 10/11 09:00:01 đã quá hạn, chưa trả lời — END:REJECTED — FR-M07-02.31, BR-M07-20, FR-M10-02.10, FR-M10-03.08 |

#### SC-M07-006/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống từ chối lựa chọn trên đề xuất cũ, giữ thông báo mới riêng; không tự gán nhãn hết hạn cho nguyên nhân thay thế. — R841 còn hiệu lực lúc M2; trước M4 có R843 mới cùng loại/cùng người nên R841 Hết hiệu lực; N843 khác N841 — END:REJECTED — FR-M07-02.30, FR-M07-02.32, BR-M07-20, FR-M10-02.08, FR-M10-03.08 |

#### SC-M07-006/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống từ chối chấp nhận theo M10, không đổi vai trò hoặc ghi một lần chấp nhận thành công giả. Nhận kết quả từ chối của M10. Trạng thái đề xuất sau lần xử lý và khả năng thử lại thuộc GAP-SC-M07-003. — R841 đề xuất Mod nhưng Lan đã là ADMIN ở lúc chọn — END:REJECTED — FR-M10-03.10, BR-M10-27 |

#### SC-M07-006/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống từ chối chấp nhận theo M10, giữ vai trò; không dùng điều kiện ACTIVE lúc mở danh sách thay điều kiện khi chọn. Nhận kết quả từ chối của M10. Trạng thái đề xuất sau lần xử lý và khả năng thử lại thuộc GAP-SC-M07-003. — Lan chuyển DEACTIVATED/BANNED trước xử lý lựa chọn — END:REJECTED — FR-M10-03.11, BR-M10-27 |

#### SC-M07-006/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | ACT-002 | Lan mở thông báo đề xuất cũ để kiểm tra khả năng phản hồi. — R841 đã Đã từ chối; vai trò USER — E8.2 — FR-M07-05.02 |
| E8.2 | SYSTEM | Hệ thống trả thông báo của Lan với lựa chọn đã từ chối, không hiện hai lựa chọn còn dùng được và không nhận quyết định mới. — R841 đã Đã từ chối; vai trò USER — END:REJECTED — FR-M07-02.28, FR-M10-03.06, FR-M07-05.05 |

#### SC-M07-006/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | ACT-002 | Lan mở thông báo đề xuất cũ để kiểm tra khả năng phản hồi. — R841 gửi 01/11 09:00; lúc mở 09/11 10:00 đã quá 7×24 giờ, chưa trả lời — E9.2 — FR-M07-05.02 |
| E9.2 | SYSTEM | Hệ thống trả thông báo hiện Đã hết hạn theo M10, không cho chọn Chấp nhận/Từ chối, không đổi vai trò. — R841 gửi 01/11 09:00; lúc mở 09/11 10:00 đã quá 7×24 giờ, chưa trả lời — END:REJECTED — FR-M07-02.31, BR-M07-20, FR-M10-02.10, FR-M07-05.05 |

#### SC-M07-006/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | ACT-002 | Lan mở thông báo đề xuất cũ để kiểm tra khả năng phản hồi. — R841 cũ Hết hiệu lực; R843 mới cùng loại/cùng Lan còn hiệu lực, N843 mới khác N841 — E10.2 — FR-M07-05.02 |
| E10.2 | SYSTEM | Hệ thống trả thông báo cũ không còn lựa chọn có hiệu lực và giữ thông báo mới riêng; không gán nhãn hết hạn cho nguyên nhân thay thế. — R841 cũ Hết hiệu lực; R843 mới cùng loại/cùng Lan còn hiệu lực, N843 mới khác N841 — END:REJECTED — FR-M07-02.30, FR-M07-02.32, BR-M07-20, FR-M10-02.08, FR-M07-05.05 |

#### SC-M07-006/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | SYSTEM | Hệ thống không hiển thị thông báo đề xuất của Bình qua danh sách/ID cho Lan và không cho phản hồi hộ. — N841 trong snapshot nhánh thuộc U-BINH — END:REJECTED — FR-M07-05.05, FR-M10-03.07 |

#### SC-M07-006/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | SYSTEM | Hệ thống từ chối phản hồi, không đổi vai trò hoặc quyết định của người nhận thật. — Lan gửi lựa chọn cho R841 của Bình — END:REJECTED — FR-M10-03.07 |

#### SC-M07-006/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | ACT-001 | Guest yêu cầu phản hồi đề xuất làm mod hoặc admin. — Chưa có phiên, không mượn dữ liệu/cài đặt của Lan — E13.2 — FR-M07-05.06 |
| E13.2 | SYSTEM | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. — Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest — END:REJECTED — FR-M07-05.06 |

#### SC-M07-006/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | ACT-003 | Mod Mai mở thông báo đề xuất làm Admin của mình. — N844/R844 do ADMIN gốc gửi, còn hiệu lực, chưa trả lời; Mai ACTIVE/MODERATOR — E14.2 — FR-M07-05.02, FR-M07-02.14 |
| E14.2 | SYSTEM | Hệ thống kiểm đúng Mai, tải đề xuất làm Admin hiện tại và hai lựa chọn. — N844 thuộc Mai, R844 còn hiệu lực; không phải đề xuất làm Mod cho một Mod — E14.3 — FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.14, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20, FR-M10-07.05 |
| E14.3 | ACT-003 | Mod Mai chọn Chấp nhận R844. — Mai vẫn ACTIVE/MODERATOR; đúng người nhận — E14.4 — FR-M07-02.15 |
| E14.4 | SYSTEM | Hệ thống kiểm điều kiện M10 và đổi vai trò ADMIN ngay, ghi Đã chấp nhận, hiện lựa chọn/khóa chọn lại và giữ N844. — Mai MODERATOR→ADMIN; R844 Đã chấp nhận — END:SUCCESS — FR-M07-02.15, FR-M07-02.28, BR-M07-20, FR-M10-03.02, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11 |

## 10. AUT và rule đầu vào

### AUT-M10-002


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M10-002 | Thời điểm hiện tại đạt thời điểm gửi + 7 × 24 giờ cho từng đề xuất Mod/Admin. | Đề xuất còn Chưa trả lời; bản đã trả lời hoặc đã Hết hiệu lực không trở lại Chưa trả lời. | Chuyển sang Hết hiệu lực; vai trò giữ nguyên. M07 hiện Đã hết hạn, không cho chọn Chấp nhận/Từ chối. Bộ kiểm lúc trả lời cũng dùng chính mốc này, không chấp nhận tại mốc đủ hạn. | Đề xuất không còn trả lời được; có thể gửi bản mới hợp lệ qua UC003/004. | Hằng số 7 × 24 giờ không chỉnh qua Panel. Gửi 09:00:00 ngày 01/11 thì từ 09:00:00 ngày 08/11 đã hết hạn. Bản bị đề xuất mới cùng loại thay hết hiệu lực ở UC002 bước 2; không khẳng định phải hiển thị Đã hết hạn cho nguyên nhân bị thay khi M07 chỉ quy định vô hiệu lựa chọn. Không tự thêm cron hoặc tác vụ audit cho hết hạn. | FR-M10-02.10, FR-M10-07.10, FR-M10-03.08, BR-M10-07, BR-M10-27, FR-M07-02.31, FR-M07-02.32 |

**Tiêu chí nguồn phải giữ khi thiết kế/kiểm thử:** Các dòng dưới đây đối chiếu nguyên nghĩa FR/BR với luồng/quy tắc tại đây; không thay cho logic bước/nhánh đã đặc tả.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M10-02.10 | Khi đủ 7 × 24 giờ kể từ thời điểm gửi mà đề xuất làm Mod vẫn Chưa trả lời, hệ thống phải chuyển đề xuất sang Hết hiệu lực để thông báo hiện "Đã hết hạn" (BR-M10-07). |
| FR-M10-07.10 | Khi đủ 7 × 24 giờ kể từ thời điểm gửi mà đề xuất làm Admin vẫn Chưa trả lời, hệ thống phải chuyển đề xuất sang Hết hiệu lực để thông báo hiện "Đã hết hạn" (BR-M10-07). |





### AUT-M10-004


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M10-004 | Một thao tác làm đổi dữ liệu với vai trò Admin hoàn tất, hoặc một thay đổi vai trò do người nhận chấp nhận/tự từ chức/ban Mod xảy ra. | Hành vi thuộc phạm vi ghi BR-M10-21, đã hoàn tất/được ghi nhận. Không áp cho việc xem, nhận/nhả vụ, thao tác như người dùng thường hoặc quyết định AI. | Ghi thêm một mục với người làm, thao tác, đối tượng, lý do tùy chọn, thời điểm hoàn tất. Gửi đề xuất/giáng Mod/thu hồi Admin/đổi từng công tắc/đặt sửa gỡ banner: người Admin làm. Chấp nhận đề xuất hoặc tự từ chức: chính người đó. Mất Mod do ban: Hệ thống. Thao tác kiểm duyệt/Topic/Tag của Admin ghi ở nhật ký này đồng thời nhật ký kiểm duyệt theo owner. | Lịch sử ghi thêm, không cho ai sửa/xóa, giữ vĩnh viễn, truy xuất qua core 023. Tách nhật ký AI M13, giữ nhật ký kiểm duyệt M08 riêng. | Danh sách phải ghi: gửi đề xuất Mod/Admin; giáng Mod; thu hồi Admin; đổi mỗi công tắc; đặt/sửa/gỡ banner; cảnh cáo, bỏ cảnh cáo AI, ban, gỡ ban, ẩn nội dung, ẩn/khóa/mở khóa nhóm, kết luận báo cáo/khiếu nại; thêm/gộp/xóa Topic; vô hiệu hóa/kích hoạt lại Tag; đổi Topic/Tag trên bài người khác; chấp nhận/tự từ chức và Mod mất vai trò do ban. Không ghi việc xem trang, nhận/nhả vụ báo cáo/khiếu nại, Admin đăng bài/bình luận/Star như user. Lý do lấy đúng lý do bắt buộc của module gốc nếu có; không tự bắt thêm lý do cho mọi thao tác M10. Giờ hiển thị UTC+7; FR không chốt giao dịch hoặc xử lý thất bại log (NOTE-M10-04). | FR-M10-14.01, FR-M10-14.02, FR-M10-14.03, FR-M10-14.04, FR-M10-14.05, FR-M10-14.06, FR-M10-14.07, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

**Tiêu chí nguồn phải giữ khi thiết kế/kiểm thử:** Các dòng dưới đây đối chiếu nguyên nghĩa FR/BR với luồng/quy tắc tại đây; không thay cho logic bước/nhánh đã đặc tả.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M10-14.01 | Khi Admin hoàn tất một thao tác làm đổi dữ liệu với vai trò Admin, hệ thống phải ghi một mục vào nhật ký thao tác Admin gồm người làm, thao tác, đối tượng, lý do và thời điểm (BR-M10-21, BR-M10-23). |
| FR-M10-14.02 | Hệ thống phải ghi vào nhật ký thao tác Admin: gửi đề xuất làm Mod, làm Admin; giáng cấp Mod; thu hồi vai trò Admin; đổi mỗi công tắc cấu hình; đặt, sửa, gỡ banner; cảnh cáo, bỏ cảnh cáo AI, ban, gỡ ban, ẩn nội dung, ẩn, khóa, mở khóa nhóm, kết luận vụ báo cáo, kết luận khiếu nại; thêm, gộp, xóa Topic; vô hiệu hóa, kích hoạt lại Tag; đổi Topic, Tag trên bài người khác (BR-M10-21). |
| FR-M10-14.03 | Khi Admin làm một thao tác kiểm duyệt hoặc thao tác Tag, Topic, hệ thống phải ghi mục ở nhật ký thao tác Admin dù thao tác đó cũng được ghi ở nhật ký kiểm duyệt (M08) (BR-M10-24). |
| FR-M10-14.04 | Hệ thống phải không cho sửa hoặc xóa một mục nhật ký thao tác Admin đã ghi, và giữ các mục vĩnh viễn (BR-M10-22). |
| FR-M10-14.05 | Hệ thống phải không ghi quyết định của AI vào nhật ký thao tác Admin; quyết định AI thuộc nhật ký quyết định AI (M13) (BR-M10-24). |
| FR-M10-14.06 | Khi người được đề xuất chấp nhận một đề xuất, hoặc Mod, Admin tự từ chức, hệ thống phải ghi một mục với người làm là chính người đó (BR-M10-21). |
| FR-M10-14.07 | Khi một Mod mất vai trò do bị ban, hệ thống phải ghi một mục với người làm là "Hệ thống" (BR-M10-21). |
| FR-M10-14.08 | Hệ thống phải không ghi vào nhật ký thao tác Admin: việc xem trang; việc nhận, nhả vụ báo cáo hay khiếu nại; thao tác Admin làm như người dùng thường (đăng bài, bình luận, Star) (BR-M10-21). |
| FR-M10-14.09 | Hệ thống phải để lý do của mục nhật ký là tùy chọn; với thao tác mà module gốc bắt buộc lý do, mục nhật ký lấy đúng lý do đó (BR-M10-23). |
| BR-M10-21 | Nhật ký thao tác Admin ghi mọi thao tác làm đổi dữ liệu do Admin làm với vai trò Admin (vai trò, cấu hình, banner, kiểm duyệt, khiếu nại, danh mục Topic, Tag) và mọi thay đổi vai trò không do Admin làm (chấp nhận đề xuất, tự từ chức: người làm là chính người đó; mất vai trò Mod do bị ban: người làm là "Hệ thống"). Không ghi việc xem, việc nhận hoặc nhả vụ, khiếu nại, và việc Admin làm như người dùng thường. |
| BR-M10-24 | Thao tác kiểm duyệt của Admin được ghi ở cả nhật ký thao tác Admin và nhật ký kiểm duyệt (M08). Nhật ký quyết định AI (M13) là nhật ký riêng, không thuộc nhật ký thao tác Admin. |



### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|
| FR-M07-02.14 | Khi Admin gửi đề xuất làm Mod, hoặc tài khoản ADMIN gốc gửi đề xuất làm Admin, cho một người dùng (M10), hệ thống phải tạo cho người đó thông báo có hai lựa chọn Chấp nhận và Từ chối (BR-M07-20). |
| FR-M07-02.15 | Khi người được đề xuất bấm Chấp nhận trên thông báo, hệ thống phải chuyển lựa chọn cho M10 để đặt vai trò MOD hoặc ADMIN ngay theo loại đề xuất. |
| FR-M07-02.16 | Khi người được đề xuất bấm Từ chối trên thông báo, hệ thống phải giữ nguyên vai trò của người đó. |
| FR-M07-02.28 | Khi người được đề xuất đã chọn Chấp nhận hoặc Từ chối, hệ thống phải hiện lựa chọn đó trên thông báo và không cho chọn lại (BR-M07-20). |
| FR-M07-02.30 | Khi có đề xuất mới cùng loại cho cùng người dùng, hệ thống phải tạo một thông báo đề xuất mới. |
| FR-M07-02.31 | Khi một đề xuất quá hạn 7 ngày mà chưa được trả lời (M10), hệ thống phải hiện "Đã hết hạn" trên thông báo đề xuất và không cho chọn Chấp nhận, Từ chối nữa (BR-M07-20). |
| FR-M07-02.32 | Khi có đề xuất mới cùng loại cho cùng người dùng, hệ thống phải không cho chọn Chấp nhận, Từ chối trên thông báo của đề xuất cũ (BR-M07-20). |
| FR-M07-03.04 | Khi người dùng mở trang hoặc bấm chuông, hệ thống phải tải thông báo chưa đọc từ thông báo đã lưu, dù việc đẩy trước đó thành công hay không. |
| FR-M07-05.01 | Khi người dùng bấm chuông thông báo, hệ thống phải hiện 10 thông báo gần nhất của người dùng, mới nhất trước theo lần cập nhật cuối (BR-M07-12). |
| FR-M07-05.02 | Khi người dùng mở trang Thông báo, hệ thống phải hiện thông báo của người dùng mới nhất trước, tải thêm 20 thông báo mỗi lần cuộn, tới thông báo cũ nhất. |
| FR-M07-05.03 | Hệ thống phải hiện mỗi thông báo kèm trạng thái đã đọc hoặc chưa đọc. |
| FR-M07-05.04 | Hệ thống phải hiện thời điểm của thông báo theo giờ Asia/Ho_Chi_Minh (BR-M07-22). |
| FR-M07-05.05 | Hệ thống phải chỉ hiện cho mỗi người dùng các thông báo của chính người đó. |
| FR-M07-05.06 | Nếu người chưa đăng nhập mở trang Thông báo, hệ thống phải từ chối và yêu cầu đăng nhập. |
| FR-M07-05.07 | Hệ thống phải giữ mọi thông báo vô thời hạn, không tự xóa (BR-M07-13). |
| FR-M07-05.10 | Hệ thống phải hiện trên chuông số thông báo chưa đọc của người dùng, không tính tin nhắn. |
| FR-M07-05.11 | Khi người dùng mở chuông, hệ thống phải giữ nguyên trạng thái đã đọc, chưa đọc của các thông báo. |
| FR-M07-05.12 | Hệ thống phải hiện tên người gây sự kiện là "Tài khoản tạm thời vô hiệu hoá" khi tài khoản đó DEACTIVATED và "[Người dùng đã xóa]" khi tài khoản đó DELETED (BR-M07-24). |
| BR-M07-09 | Sự kiện |
| BR-M07-12 | Ràng buộc |
| BR-M07-13 | Ràng buộc |
| BR-M07-20 | Sự kiện |
| BR-M07-22 | Ràng buộc |
| BR-M07-24 | Ràng buộc |
| FR-M10-02.08 | Khi Admin gửi đề xuất làm Mod cho người đang có một đề xuất làm Mod còn hiệu lực, hệ thống phải chuyển đề xuất cũ sang Hết hiệu lực trước khi lưu đề xuất mới (BR-M10-27). |
| FR-M10-02.10 | Khi đủ 7 × 24 giờ kể từ thời điểm gửi mà đề xuất làm Mod vẫn Chưa trả lời, hệ thống phải chuyển đề xuất sang Hết hiệu lực để thông báo hiện "Đã hết hạn" (BR-M10-07). |
| FR-M10-03.01 | Khi người được đề xuất chọn Chấp nhận trên một đề xuất làm Mod còn hiệu lực, hệ thống phải đổi vai trò của người đó thành MODERATOR ngay (BR-M10-06). |
| FR-M10-03.02 | Khi người được đề xuất chọn Chấp nhận, hệ thống phải chuyển đề xuất sang trạng thái Đã chấp nhận. |
| FR-M10-03.03 | Khi người được đề xuất chọn Từ chối, hệ thống phải giữ nguyên vai trò của người đó và chuyển đề xuất sang trạng thái Đã từ chối (BR-M10-06). |
| FR-M10-03.04 | Khi một đề xuất đã được trả lời, hệ thống phải hiện lựa chọn đã chọn trên đề xuất đó (BR-M10-07). |
| FR-M10-03.06 | Nếu người được đề xuất trả lời một đề xuất đã được trả lời, hệ thống phải từ chối lần trả lời đó (BR-M10-07). |
| FR-M10-03.07 | Nếu một người khác người được đề xuất trả lời đề xuất, hệ thống phải từ chối. |
| FR-M10-03.08 | Nếu người được đề xuất trả lời một đề xuất đã Hết hiệu lực, hệ thống phải từ chối và giữ nguyên vai trò (BR-M10-07, BR-M10-27). |
| FR-M10-03.09 | Khi người được đề xuất chọn Chấp nhận trên một đề xuất làm Admin còn hiệu lực, hệ thống phải đổi vai trò của người đó thành ADMIN ngay (BR-M10-06, BR-M10-11). |
| FR-M10-03.10 | Nếu lúc chọn Chấp nhận vai trò của người đó không còn hợp lệ cho loại đề xuất (đề xuất làm Mod: không còn USER; đề xuất làm Admin: không còn USER hoặc MODERATOR), hệ thống phải từ chối và giữ nguyên vai trò (BR-M10-27). |
| FR-M10-03.11 | Nếu lúc chọn Chấp nhận tài khoản không ở trạng thái ACTIVE, hệ thống phải từ chối (BR-M10-05). |
| FR-M10-07.05 | Khi tài khoản ADMIN gốc gửi đề xuất làm Admin cho một tài khoản USER hoặc MODERATOR, hệ thống phải lưu đề xuất ở trạng thái Chưa trả lời kèm thời điểm gửi (BR-M10-11). |
| FR-M10-07.06 | Khi lưu một đề xuất làm Admin, hệ thống phải gửi cho người được đề xuất thông báo "Đề xuất làm Admin" có hai lựa chọn Chấp nhận và Từ chối (M07). |
| FR-M10-14.06 | Khi người được đề xuất chấp nhận một đề xuất, hoặc Mod, Admin tự từ chức, hệ thống phải ghi một mục với người làm là chính người đó (BR-M10-21). |
| FR-M10-14.08 | Hệ thống phải không ghi vào nhật ký thao tác Admin: việc xem trang; việc nhận, nhả vụ báo cáo hay khiếu nại; thao tác Admin làm như người dùng thường (đăng bài, bình luận, Star) (BR-M10-21). |
| BR-M10-01 | Sự kiện |
| BR-M10-05 | Ràng buộc |
| BR-M10-06 | Kích hoạt |
| BR-M10-07 | Ràng buộc |
| BR-M10-21 | Sự kiện |
| BR-M10-27 | Ràng buộc |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: At 7 dexpired; read cũng không trả actions; pending replace không mang nhãn time expired giả.
- IMP-02: Accept không recheck sender, nhưng current recipient role/status recheck; double accept chỉ 1 role change.
- IMP-03: Decline không đổi role, giữ notification; invalid role/status state và retry còn GAP.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M07-003 | UC-M07-006/A4, UC-M10-005, UC-M10-009, FR-M10-03.10, FR-M10-03.11, BR-M10-27 | M10 đã trả từ chối và vai trò không đổi. Trạng thái đề xuất sau lần xử lý và khả năng thử lại chưa xác định tại owner M10. | SC-M07-006/E6.1, SC-M07-006/E7.1, GAP-SC-M10-001 | yes | open | - |
| GAP-SC-M10-001 | NOTE-M10-01; FR-M10-03.10/11; BR-M10-05/27 | Chấp nhận bị từ chối vì role không phù hợp/không ACTIVE đã rõ không đổi role; trạng thái đề xuất sau lỗi và khả năng thử lại chưa chốt. Viết phản hồi từ chối đã có nguồn, không tự đặt Đã từ chối/Hết hiệu lực/giữ Chưa trả lời hoặc tiêu thụ lượt; chưa viết tiếp đường thử lại dựa vào trạng thái chưa rõ. | UC-M10-005, UC-M10-009 / trạng thái đề xuất | yes | open | - |

| GAP-SC-M10-004 | NOTE-M10-04; FR-M10-02.08/07.09/09.02/14.01; BR-M10-13 | Chưa chốt lỗi lưu/thông báo/audit, giao dịch nhiều thay đổi, đồng thời hoặc yêu cầu đang chạy. Giữ hợp đồng thành công và thứ tự kiểm→hết hiệu lực bản cũ→lưu mới; không thêm rollback/outbox/retry/khóa hoặc nhận thành công khi chức năng chưa trọn. | FR-M10-02.08, FR-M10-07.09, FR-M10-09.02, FR-M10-14.01 / giao dịch và lỗi | yes | open | - |

Phương án hiện hành: owner services trực tiếp + transaction database, ít hạ tầng và không có eventual inconsistency cho required writes; cần thống nhất lock order, tăng thời gian giữ lock và kiểm de ad lock bằng integration test. Phương án saga/outbox cho module tách process giảm coupling transaction nhưng thêm schema, retry/compensation và thay ADR hiện tại; chưa áp dụng. Query projection/owner batch tránh N+1 và lộ FK graph, đổi lại phải duy trì DTO rõ ràng; serialize JPA tiện hơn nhưng không đáp ứng bảo mật/phân tầng.

## 13. Snapshot nguồn để đối chiếu thay đổi

| Nguồn | SHA-256 |
|---|---|
| [.agent-instructions/skills/designing-class-diagrams/SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md) | `7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e` |
| [.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | `fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa` |
| [.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md) | `663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c` |
| [.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md) | `b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f` |
| [.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md) | `c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1` |
| [.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md) | `56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6` |
| [docs/specs/design/DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md) | `44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2` |
| [docs/specs/design/screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md) | `61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539` |
| [docs/specs/design/handoff/routes.md](../../../../../../../docs/specs/design/handoff/routes.md) | `aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5` |
| [docs/specs/design/handoff/UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md) | `3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071` |
| [source/frontend/src/features/administration/api.ts](../../../../../../../source/frontend/src/features/administration/api.ts) | `5d41c32f55ed72d77275a11c07fc03aac116c439f8734498610889bfb7dca2c4` |
| [source/frontend/src/features/administration/types.ts](../../../../../../../source/frontend/src/features/administration/types.ts) | `d58ef6cbd08db2728756731dca6527be40058344106728508125e0fe870da891` |
| [source/frontend/src/features/administration/routes.tsx](../../../../../../../source/frontend/src/features/administration/routes.tsx) | `49e6c88e6deb70c878789e017688189a239170a6a242f09933011ffb1732a1eb` |
| [source/backend/src/main/java/vn/ishare/common/util/claim/ClaimRules.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/util/claim/ClaimRules.java) | `5ef7b52f53c73fe3b32851c8d9a6efe1d3ffb9d19417fc8acf61b324ff21d5f9` |
| [source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java) | `a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28` |
| [source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java) | `f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | `e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9` |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [docs/specs/fr/FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md) | `fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980` |
| [docs/specs/us/US-M03.md](../../../../../../../docs/specs/us/US-M03.md) | `f31b294060b86ffbc41009b08e9580f4b7dfee31302be91ace9c9a89a78edbb6` |
| [docs/specs/scenarios/M03/SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md) | `cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [docs/specs/fr/FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md) | `a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0` |
| [docs/specs/us/US-M08.md](../../../../../../../docs/specs/us/US-M08.md) | `67c78f14949a9aa0f9d70638f33af0f291c13083ab54e2f08e68c4820f652eb7` |
| [docs/specs/scenarios/M08/SC-M08.md](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) | `dc3e833fd54c02f841f8d6ddd72e38349b421afa9bd24f9ce34acbb00d7df77f` |
| [docs/specs/fr/FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md) | `8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea` |
| [docs/specs/us/US-M09.md](../../../../../../../docs/specs/us/US-M09.md) | `9cf2b9584fd2e88c1321ab5c3c999a4d7f9b2eb47d01e90aed87efff27670bab` |
| [docs/specs/scenarios/M09/SC-M09.md](../../../../../../../docs/specs/scenarios/M09/SC-M09.md) | `09c8d00b3da526b038aa7a02425d8c7e13c1193044d882e4dc9485deba7099d0` |
| [docs/specs/fr/FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md) | `3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c` |
| [docs/specs/us/US-M10.md](../../../../../../../docs/specs/us/US-M10.md) | `0eb44f5511d1b5e94924ca6c4e3c818328d9ee36764fc11c205b87dda59f3246` |
| [docs/specs/scenarios/M10/SC-M10.md](../../../../../../../docs/specs/scenarios/M10/SC-M10.md) | `5fc8ef368ed132ee4bda9d6ec192bb8eb6a15afdc8b790069df69fd6a8251107` |
| [docs/specs/fr/FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md) | `1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307` |
| [docs/specs/us/US-M11.md](../../../../../../../docs/specs/us/US-M11.md) | `3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76` |
| [docs/specs/scenarios/M11/SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) | `9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b` |
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/us/US-M13.md](../../../../../../../docs/specs/us/US-M13.md) | `bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a` |
| [docs/specs/scenarios/M13/SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md) | `aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Appeal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Appeal.java) | `1a30741b8e3d2810c73e81b541b884bc78b9c0d2ed43228d6b54e3a72ef3c51d` |
| [source/backend/src/main/java/vn/ishare/administration/entity/AppealEvidence.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/AppealEvidence.java) | `66a7fe8f43d0e7c880ece51d9b5d0916b154a308ea8480353d8eb70b59a95473` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Ban.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Ban.java) | `825a01d0cca4c2793f94c762a831bce85ba88abb5023055074a05dce5c79cd04` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Banner.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Banner.java) | `184e6ac6bbd90d4b909b882c7e492c818cf53ee18d6087579164e2567f734912` |
| [source/backend/src/main/java/vn/ishare/administration/entity/BannerDismissal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/BannerDismissal.java) | `0bb59227cd0a81ec7387bb29db7642905ad46562d8cb62a0148dcc3d6b571a8e` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Proposal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Proposal.java) | `f1e016f8f23b53ca809d98690dc108723f83661c8f1909db2e6db5121e288b31` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Report.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Report.java) | `fe7d2faa255213f0fb03cb73c54038bd280ab1b4116bc16e59028691b5834ee2` |
| [source/backend/src/main/java/vn/ishare/administration/entity/ReportCase.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/ReportCase.java) | `15beca1edf994a6c98ae86b8bb84df47dc1035497e84cddb4e80d7d354c15ff1` |
| [source/backend/src/main/java/vn/ishare/administration/entity/ReportEvidence.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/ReportEvidence.java) | `6230b02dc072cc060a80b28c10a6344d7c5dc21e3cb6c45075a8a510b43f5cad` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Warning.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Warning.java) | `398d54c6596a881f43268188e1def1052e0ea6ef23df2e05f5f424d9e33260b4` |
| [source/backend/src/main/java/vn/ishare/administration/enums/AppealConclusion.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/AppealConclusion.java) | `67e72f4235d02aca01146a6b01c8f6bcbaf39cef07a85337b4a1eb871ce79c83` |
| [source/backend/src/main/java/vn/ishare/administration/enums/AppealStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/AppealStatus.java) | `20d7218467e0a7a2a807a66d412295de35dd371d8d216e9eb1f29e8ef3da8cab` |
| [source/backend/src/main/java/vn/ishare/administration/enums/AppealType.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/AppealType.java) | `5195dea26ce03f3c09efd15fd6648237ab7efde98077cd12b55cdbfda36c8de6` |
| [source/backend/src/main/java/vn/ishare/administration/enums/BanKind.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/BanKind.java) | `63117e772cd31f939acf26179a54b15866e348fe3da7093c33646e146b91fa43` |
| [source/backend/src/main/java/vn/ishare/administration/enums/BannerStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/BannerStatus.java) | `de7338c10bb27b18df7ddd2490687190b7aa77fe16db051497a4b1fab443cc25` |
| [source/backend/src/main/java/vn/ishare/administration/enums/BanStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/BanStatus.java) | `3d63413eaef1c7b3c83d22eac3416918278eb02b2e366b17e360498a4b55bbcc` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ProposalStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ProposalStatus.java) | `a8d29f350cd06b752ac848eee51fd752ad395b6f7d559c06a34ebc22afc3ad0c` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ProposalType.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ProposalType.java) | `3bc1ca347f618e70e20a3b940bc5828eb0a46cec80c6bce53a9b720f3fa2677b` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportConclusion.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportConclusion.java) | `b0bfa2ee8d52ebe5221530537a70d23ac15a09170aea1a9993e434d452266bd5` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportReason.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportReason.java) | `90b5785eb682c1ba6abe0017accb4c059c30c0ae2fa9520f7bb3b76637744193` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportStatus.java) | `da40732fab8d3bb3048b1e48faaa159bf2fafc85f9c5990de09fbd3327c5a17f` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportTargetType.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportTargetType.java) | `2830bf5afc31e58b3e6d04546ef8a4d2353b0e7267e64a07d642c6c8a58b31d1` |
| [source/backend/src/main/java/vn/ishare/administration/enums/WarningLevel.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/WarningLevel.java) | `42b435988a11c835a599c7bd9a965802d0f5b73e989e8382f456192b8ff539fc` |
| [source/backend/src/main/java/vn/ishare/administration/enums/WarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/WarningStatus.java) | `95ff307386295b3f8a1207f4e8c907934b6527068cdcf489584207e86192218c` |
| [source/backend/src/main/java/vn/ishare/common/entity/AdminLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/AdminLog.java) | `0f68cb8db90108a88b3449e2f5cdd02143e27f2e9bdcc107fd7c90946076356f` |
| [source/backend/src/main/java/vn/ishare/common/entity/ConfigSwitch.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/ConfigSwitch.java) | `da6f0d68f8247c6fc653dc2bb7fa3b118fdc21b3b24bbd4dbb732742387d87cb` |
| [source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java) | `1d3b38af509b1e34f433708be77abefd7a4e74531347404f68e3ec6b02a17c43` |
| [source/backend/src/main/java/vn/ishare/common/enums/AdminActionType.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/AdminActionType.java) | `edd9bcc9134dbbbacbaab8b165af353dafb53a8abea17f829cee2fa540d3d52b` |
| [source/backend/src/main/java/vn/ishare/common/enums/ConfigSwitchName.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/ConfigSwitchName.java) | `e036e3c1134577c7b9653c289fc991be55cb2a72a2cf45ead6f187d6bdafd167` |
| [source/backend/src/main/java/vn/ishare/common/enums/ModerationActionType.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/ModerationActionType.java) | `8d1bec4dfd9a9501fc37c3dc3dd831337368a0756382af3ae6157fa93345143e` |
| [source/backend/src/main/java/vn/ishare/common/enums/StatPeriod.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/StatPeriod.java) | `3ac523fd2e9d67cec73c88633df603addbfe66428378696159932abe7619ac87` |
| [source/backend/src/main/java/vn/ishare/common/enums/SwitchStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/SwitchStatus.java) | `b3bb0df60beacd390200c05bc8f15a36b164d1128386f490977a107f971eb151` |
| [source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java) | `d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java) | `002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java) | `265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java) | `28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |
| [source/frontend/src/features/administration/pages/AdminBannerPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminBannerPage.tsx) | `9aafc5ee10116f77a0bcbdb78da5ae082d1f6c7a4cba99630f5703affbec605b` |
| [source/frontend/src/features/administration/pages/AdminLogPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminLogPage.tsx) | `f02ec57d75fd60fa256ecddcf81bcd8a7b193e16287710c0e63ca94a76850053` |
| [source/frontend/src/features/administration/pages/AdminSettingsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminSettingsPage.tsx) | `293a1ffa29034b5573dcdf849f59ed8c7c7082a947acede1f9b2401f66e307cd` |
| [source/frontend/src/features/administration/pages/AdminUsersPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminUsersPage.tsx) | `0b7e620f987ea5519f4d32c61db0dbcf87dd75cc071b6d5aa1dfb47d9e486116` |
| [source/frontend/src/features/administration/pages/ModAppealDetailPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModAppealDetailPage.tsx) | `6242f371c5e30788330cee4c29f700b82c56e60bf8df3e412aa45a12243de4f2` |
| [source/frontend/src/features/administration/pages/ModAppealsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModAppealsPage.tsx) | `ca922adbd22bd00e5d9021809e7f9a00d756d05d51f41991fe63e2d796800733` |
| [source/frontend/src/features/administration/pages/ModerationLogPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModerationLogPage.tsx) | `b42f2cff48b4e5342e961d2946fae8e11826a083af632f27a4026b2081d1b808` |
| [source/frontend/src/features/administration/pages/ModReportCasePage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModReportCasePage.tsx) | `feaa2f5591682fa1cb6c1713b6f5ebe131245b46c9070131f43ca347c1fcc9bd` |
| [source/frontend/src/features/administration/pages/ModReportsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModReportsPage.tsx) | `b2266046f5ba834ac52e9ef3a483b129a663b6c82cf3339dc6ccedbc989bc617` |
| [source/frontend/src/features/administration/pages/ModReviewQueuePage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModReviewQueuePage.tsx) | `db9de3c652f6d8c61adb2ffca1ace481e6ee043bd190dc2c269d23c9737a3237` |
| [source/frontend/src/features/administration/pages/ModUserSanctionsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModUserSanctionsPage.tsx) | `31417750c27aefbad27e085852d4f87a6d7970be7bc57daedd069e7c802a097c` |
| [source/frontend/src/features/administration/pages/MyAppealsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/MyAppealsPage.tsx) | `0b942fd158ecba5a34ae94e429ecefe7085e6189b3ba7f48936bca594530b0b1` |
| [source/frontend/src/features/administration/pages/NewAppealPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/NewAppealPage.tsx) | `454ace07e133e8b3e6f985ee6104f1be083229714c11e8efa70753a7520e3068` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop--dark.dc.html) | `db09765bcd46ae7016fed41f61d90206ad075be9dc61ff25413e97a5f6f83ed3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop.dc.html) | `ecb184b4f0f58e74b48d601ac2ccd7577bbdaa8468cb77724ed15414e4840aa3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--forbidden--desktop.dc.html) | `4f533eaffa8a50ce16e48b34c44de2010c3365eef20acecb26ae19f01d652802` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--pending--desktop.dc.html) | `7fedcd3a3d91e2a1a00116cb6c6da8042f09a6599bf007ded02a49331da367bb` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-admin-by-root--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-admin-by-root--desktop.dc.html) | `64f1f1cd768ae79f42ec8f47a4dbafb8db2c556ab1eceaab321bdffe3e0fe439` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-mod--desktop.dc.html) | `78a7ab220aa58b3183f6b1728ec47333503f5b0277a0c9207ba8da36ddec255c` |

### Enum mapping khi gen

`ProposalType.MOD` ánh xạ `UserRole.MODERATOR`; `ProposalType.ADMIN` ánh xạ `UserRole.ADMIN`. Không thêm enum `ProposalType.MODERATOR`. ProposalStatus có PENDING/ACCEPTED/DECLINED/EXPIRED; EXPIRED do thay thế khác expire theo thời gian về nhãn UI.

### Adapter audit và source Common thực

`AdministrationAuditAdapter.append(AuditEntry)` là adapter đề xuất của workflow, không tạo Common AuditService trùng. Adapter gọi `AuditCommandService.moderation(ModerationEntry)` và/hoặc `admin(AdminEntry)` theo đúng danh sách/actor nguồn. Hai method Common thực trả void; `AuditRef` chỉ là descriptor `{kind,targetId,createdAt}` do adapter dựng, không giả định có ID log được Common trả. Caller mở transaction REQUIRED, adapter không REQUIRES_NEW, không async, không nuốt lỗi persistence.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java), SHA-256 `3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15`.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java), SHA-256 `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528`.


### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
