# Gửi và xem hồ sơ khiếu nại của mình — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Bắt đầu từ kết quả xử lý, tạo/đọc own appeal với các loại được nguồn cho phép; ban appeal link/account gate riêng.

Boundary cụ thể: `NewAppealPage`; route và trạng thái theo handoff, kiểm quyền lại ở server.

FR giữ trạng thái đã chốt; US/SC giữ trạng thái chờ duyệt/đang soạn theo header nguồn bên dưới. ARCH v 0.11, ADR-001/003 và PLAN-002 quyết định ownership. Signatures/DTO/mutators/index bổ sung là thiết kế cần implement, không khẳng định entity skeleton đã có service.

### Metadata M09

```text
---
module: M09
ten_module: Appeal
ma_tai_lieu: FR-M09
phien_ban: 1.2
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M09 Appeal

| Mã tài liệu | FR-M09 |
|---|---|
| Dự án | iShare |
| Module | M09 — Appeal |
| Trạng thái | Đã chốt |
| Phiên bản | 1.2 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bước làm thì để dòng "(Chưa l
# Phân tích use case — M09 Appeal

[Vietnamese Doc] — Theo skill use-case-analysis v2.3; viết tiếng Việt, giữ thuật ngữ cần thiết.

Đầu ra hai tầng gồm **3 UC chính, 12 UC con**, đặc tả, quan hệ, truy vết và 4 SVG (tổng quan module, một detail cho mỗi core). Core022 là UC abstract có hợp đồng chung, được bốn ca thi hành theo loại xử lý chuyên biệt 
# Kịch bản nghiệp vụ — M09 Appeal

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

Mục đích: triển khai FR + phân tích UC thành các chức năng actor hoàn thành cùng iShare, có dữ liệu và đường đi ngoại lệ. Dùng danh mục/truy vết để review theo nhóm UC, sau đó đọc sáu phần của từng SC và các nhánh E tới kết quả.

**Phạm vi:** 3 UC c
```

Hợp đồng nền bắt buộc: [CONTRACTS.md](../CONTRACTS.md). Đọc cùng tài liệu này khi gen để thống nhất API, lock, audit và side effects.

## 2. Phân tích control → operation → kết quả

| Control / giá trị | Vai trò | State có kiểu / event / owner / đầu ra |
|---|---|---|
| target / deadline | out | Appeal Form View{ref, type, m ea su re, deadline, can Submit}; ref bind đúng lần xử lý không chỉ postid. |
| explanation / evidences | in | string bắt buộc; File[]≤3 ảnh≤5MB JPEG/PNG/WebP; preview và remove file trước submit. |
| submit / pending / result | sub/out | 201 receipt không tự lật; own view chỉ explanation/evidence/status/conclusion/reason; không reporter info. |
| ban gate | out/sub | BANNED chỉ ban hiện hành; /banned hiện appeal pending/rejected/expired theo handoff; OK dùng logout owner. |

### SC-M09-001 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn Khiếu nại trong thông báo về W901. | W901: cảnh cáo độc lập (không kèm AI từ chối bài), Hoa ra cho Lan ngày 05/11/2026 10:00+07 và chính W901 đưa đến MEDIUM, hạn cố định 15/11/2026 10:00+07. Lan ACTIVE, hiện đã HEAVY vì cảnh cáo sau; W901 chưa Bị lật/chưa có khiếu nại. | M2 | FR-M09-01.06 |
| M2 | SYSTEM | Hệ thống kiểm phiên, đúng người bị xử lý, loại và chưa từng khiếu nại/Bị lật; tính hạn W901 theo MEDIUM của chính lần đó, không lấy mức HEAVY hiện tại hoặc probation reset để kéo dài. Trả đúng W901 cùng phần giải thích bắt buộc và ảnh tùy chọn. | ACTIVE; T=10/11 < 15/11 10:00; tối đa 3 ảnh, mỗi ảnh ≤5MB JPEG/PNG/WebP | M3 | FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| M3 | ACT-002 | Lan nhập lời giải thích, đính kèm ảnh tùy chọn và gửi. | Đoạn trích bị hiểu sai ngữ cảnh; A.png 2MB; không bắt buộc ảnh | M4 | FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |
| M4 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. | Khiếu nại mới A900; target=W901; loại=Cảnh cáo; người gửi U-LAN; payload chuẩn: explanation=Đoạn trích bị hiểu sai ngữ cảnh, ảnh=A.png 2MB; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống | END:SUCCESS | FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=W901; loại=Cảnh cáo; người gửi U-LAN; payload chuẩn: explanation=Đoạn trích bị hiểu sai ngữ cảnh, ảnh=A.png 2MB; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E1.4 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=B901; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E2.4 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=B905; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E3.4 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không chiếm khiếu nại riêng của mọi chế tài; chỉ đúng lần gỡ. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=R903/P903; loại=Bài viết; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E4.4 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Gộp Q904/P904 và W904 ra cùng lần, một hồ sơ, tính đã khiếu nại cho cả hai. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=Q904/P904 + W904; loại=Bài viết; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E5.4 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có warning cùng lần nên chỉ target lần AI từ chối. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=Q905/P905; loại=Bài viết; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E6.4 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp; AI warning độc lập được khiếu nại như do staff ra. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=W906; loại=Cảnh cáo; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E11.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: Lan gửi target của Bình |
| E12.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: W901 hạn 15/11 10:00; thời điểm nhận 15/11 10:00 hoặc muộn hơn |
| E13.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: W901 đã có A900 Chờ xét |
| E14.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: W901 đã có hồ sơ Đã kết luận; không gửi lại |
| E15.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: W901 Bị lật dù chưa có hồ sơ riêng W901 |
| E16.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: Lan BANNED do B901, target W901/P903/B-old |
| E17.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: Target W904 đi kèm Q904/P904; phải dùng hồ sơ gộp đúng điều kiện |
| E18.1 | REJECTED | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. Dữ liệu kết quả theo bước: Comment Bị ẩn; nhóm ẩn/khóa; kiểm duyệt cấp nhóm; giáng Mod; thu hồi Admin |
| E19.1 | REJECTED | Hệ thống xét tại lúc nhận dữ liệu hợp lệ, từ chối vì hết hạn; không dùng thời điểm mở trang giữ chỗ cho khiếu nại. Dữ liệu kết quả theo bước: W901 mở 15/11 09:59; sửa ảnh và gửi hợp lệ lúc 15/11 10:00 |
| E20.1 | REJECTED | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. Dữ liệu kết quả theo bước: M2 còn hạn; khi nhận hợp lệ W901 đã tới hạn 15/11 10:00 |
| E21.1 | REJECTED | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. Dữ liệu kết quả theo bước: M2 chưa có hồ sơ; lúc M4 đã có A899 của W901 |
| E22.1 | REJECTED | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. Dữ liệu kết quả theo bước: M2 W901 chưa Bị lật; M4 W901 đã Bị lật qua hồ sơ bài |
| E23.1 | REJECTED | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. Dữ liệu kết quả theo bước: Lan ACTIVE ở M2, BANNED do B901 ở M4; target W901 |
| E24.4 | SUCCESS | Hệ thống kiểm lại dữ liệu và điều kiện, lưu A907 Chờ xét/chưa giữ với người gửi Mai/role khi xử lý MODERATOR, W907, giải thích và T; đưa hàng chờ chỉ Admin được thấy/nhận/xét, trả đã tiếp nhận. Không cho Mai tự xét hoặc rút/sửa. Dữ liệu kết quả theo bước: A907 loại Cảnh cáo; role lịch sử MODERATOR; không cấp quyền xét cho Mod khác |
| E25.2 | REJECTED | Hệ thống từ chối gửi hoặc đọc hồ sơ riêng khi chưa đăng nhập; không tạo hồ sơ, cấp quyền chủ thể hoặc để lộ thông tin. Dữ liệu kết quả theo bước: Không có kết quả M01 xác nhận danh tính |
| E26.6 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=B901; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xem lại căn cứ ban, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E27.8 | SUCCESS | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. Dữ liệu kết quả theo bước: Khiếu nại mới A900; target=B901; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xem lại căn cứ ban, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống |
| E28.4 | REJECTED | Hệ thống xác thực đúng, tạo phiên BANNED nhưng khi kiểm B901 ban vĩnh viễn đã tới hạn 90×24 h thì từ chối gửi. Màn khóa giữ lý do/nút OK, ẩn nút và thời gian khiếu nại; không dùng link email vượt hạn. Dữ liệu kết quả theo bước: Snapshot B901 vĩnh viễn từ 12/08/2026 10:00, hạn 10/11 10:00; xử lý lúc T đúng hạn, bị từ chối; không tạo hồ sơ |
| E29.4 | REJECTED | Hệ thống xác thực Bình theo M01 nhưng M09 từ chối ownership B901 thuộc Lan, không mở quyền gửi cho Bình hoặc làm thay đổi hồ sơ/ban Lan. Dữ liệu kết quả theo bước: Phiên U-BINH; target thuộc U-LAN; không tạo khiếu nại |
| E30.4 | REJECTED | Hệ thống M01 từ chối đăng nhập tài khoản DELETED, giữ trạng thái và không cấp phiên/quyền gửi khiếu nại từ link. Dữ liệu kết quả theo bước: Không có phiên xác thực hoặc hồ sơ mới |
| E31.4 | REJECTED | Hệ thống M01 từ chối đăng nhập tài khoản DEACTIVATED, giữ trạng thái và không cấp phiên/quyền gửi khiếu nại từ link. Dữ liệu kết quả theo bước: Không có phiên xác thực hoặc hồ sơ mới |

### SC-M09-002 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở A902 của mình để theo dõi. | A902 về W902 của Lan; Chờ xét; Lan ACTIVE | M2 | FR-M09-02.01 |
| M2 | SYSTEM | Hệ thống xác nhận phiên và chính người khiếu nại; trả xử lý bị khiếu nại, lời giải thích, ảnh đã gửi và trạng thái hiện tại. Không trả danh tính/lý do/mô tả/ảnh của báo cáo gốc, không cho sửa/rút hồ sơ. | A902 Chờ xét; W902; giải thích và A.png 2MB của Lan; không có kết luận giả | END:SUCCESS | FR-M09-02.01, FR-M09-02.04, FR-M09-02.05, FR-M09-01.22, BR-M09-21, BR-M09-22, BR-M09-27 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống xác nhận phiên và chính người khiếu nại; trả xử lý bị khiếu nại, lời giải thích, ảnh đã gửi và trạng thái hiện tại. Không trả danh tính/lý do/mô tả/ảnh của báo cáo gốc, không cho sửa/rút hồ sơ. Dữ liệu kết quả theo bước: A902 Chờ xét; W902; giải thích và A.png 2MB của Lan; không có kết luận giả |
| E1.1 | SUCCESS | Hệ thống kiểm chính chủ/phiên và trả hồ sơ A902, xử lý, giải thích/ảnh của Lan cùng kết luận Chấp nhận và lý do; không trả dữ liệu tố cáo hoặc mở quyền rút/sửa/gửi lại. Dữ liệu kết quả theo bước: Lan ACTIVE; A902 Đã kết luận/Chấp nhận; lý do=Xử lý gốc không phù hợp căn cứ |
| E2.1 | SUCCESS | Hệ thống kiểm chính chủ/phiên và trả hồ sơ A902, xử lý, giải thích/ảnh của Lan cùng kết luận Từ chối và lý do; không trả dữ liệu tố cáo hoặc mở quyền rút/sửa/gửi lại. Dữ liệu kết quả theo bước: Lan ACTIVE; A902 Đã kết luận/Từ chối; lý do=Căn cứ xử lý gốc phù hợp |
| E3.3 | SUCCESS | Hệ thống kiểm chính tác giả/nội dung liên quan và hiển thị chỉ đọc, kể cả đã xóa/xóa hẳn; giữ mọi lớp trạng thái và không phục hồi công khai. Không tạo bản chụp lúc bị xử lý hoặc cho sửa/xóa qua đường xem lại. Dữ liệu kết quả theo bước: P902; chỉ đọc; không hiển thị reporter/lý do/mô tả/ảnh của báo cáo |
| E4.3 | SUCCESS | Hệ thống kiểm chính tác giả/nội dung liên quan và hiển thị chỉ đọc, kể cả đã xóa/xóa hẳn; giữ mọi lớp trạng thái và không phục hồi công khai. Không tạo bản chụp lúc bị xử lý hoặc cho sửa/xóa qua đường xem lại. Dữ liệu kết quả theo bước: P902; chỉ đọc; không hiển thị reporter/lý do/mô tả/ảnh của báo cáo |
| E5.3 | SUCCESS | Hệ thống kiểm chính tác giả/nội dung liên quan và hiển thị chỉ đọc, kể cả đã xóa/xóa hẳn; giữ mọi lớp trạng thái và không phục hồi công khai. Không tạo bản chụp lúc bị xử lý hoặc cho sửa/xóa qua đường xem lại. Dữ liệu kết quả theo bước: C902; chỉ đọc; không hiển thị reporter/lý do/mô tả/ảnh của báo cáo |
| E6.1 | REJECTED | Hệ thống từ chối đọc hồ sơ khác người khiếu nại; vai trò staff nếu có phải dùng chức năng điều tra theo quyền riêng. Dữ liệu kết quả theo bước: actor Lan; A902 thuộc Bình trong snapshot nhánh |
| E7.1 | REJECTED | Hệ thống không cho sửa lời giải thích hoặc ảnh, giữ nguyên hồ sơ đã gửi và trả thông tin chỉ đọc được phép; không xóa hoặc tạo phiên bản khiếu nại mới. Dữ liệu kết quả theo bước: A902 Chờ xét/Đã kết luận; nội dung giải thích/ảnh giữ nguyên |
| E8.1 | REJECTED | Hệ thống không cho rút hồ sơ đã gửi, giữ nguyên hồ sơ đã gửi và trả thông tin chỉ đọc được phép; không xóa hoặc tạo phiên bản khiếu nại mới. Dữ liệu kết quả theo bước: A902 Chờ xét/Đã kết luận; nội dung giải thích/ảnh giữ nguyên |
| E9.2 | SUCCESS | Hệ thống kiểm chính chủ, trả xử lý/lời giải thích/ảnh/trạng thái và kết luận+lý do nếu có, giấu dữ liệu tố cáo; chỉ đọc, không rút/sửa. Đây không phải việc Mod xét hồ sơ của mình. Dữ liệu kết quả theo bước: Mai là appellant A907; nếu mở nội dung liên quan chỉ nội dung của Mai theo quyền |
| E10.2 | REJECTED | Hệ thống từ chối gửi hoặc đọc hồ sơ riêng khi chưa đăng nhập; không tạo hồ sơ, cấp quyền chủ thể hoặc để lộ thông tin. Dữ liệu kết quả theo bước: Không có kết quả M01 xác nhận danh tính |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class NewAppealPage {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -reason String
        -explanation String
        -evidences List~File~
        -selectedTargetId Long nullable
        -fieldErrors Map~String_String~
        -view OwnAppealView nullable
        +eligibility(input) Promise~AppealFormView~
        +submit(input) Promise~AppealReceipt~
        +mine(input) Promise~OwnAppealView~
        +ban(input) Promise~MyBanView~
      }
    }
    namespace API {
      class AdministrationApi {
        +eligibility(input) Promise~AppealFormView~
        +submit(input) Promise~AppealReceipt~
        +mine(input) Promise~OwnAppealView~
        +ban(input) Promise~MyBanView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class OwnAppealView {
        +id Long
        +type AppealType
        +measure OwnMeasureView
        +explanation String
        +evidences List~EvidenceView~
        +status AppealStatus
        +conclusion AppealConclusion nullable
        +conclusionReason String nullable
      }
    }
    NewAppealPage --> AdministrationApi
    AdministrationApi --> SharedApi
    NewAppealPage --> OwnAppealView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M09-01--ai-rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--ai-rejected--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Gửi khiếu nại”, “Xử lý bạn khiếu nại”, “Lời giải thích (bắt buộc)”, “Chọn ảnh”, “Hủy”, “Gửi khiếu nại”.
- [SCR-M09-01--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--banned--desktop.dc.html): đã đọc control/label: “Gửi khiếu nại”, “Xử lý bạn khiếu nại”, “Lời giải thích (bắt buộc)”, “Chọn ảnh”, “Hủy”, “Gửi khiếu nại”.
- [SCR-M09-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop--dark.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Gửi khiếu nại”, “Xử lý bạn khiếu nại”, “Lời giải thích (bắt buộc)”, “Chọn ảnh”, “Hủy”, “Gửi khiếu nại”.
- [SCR-M09-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Gửi khiếu nại”, “Xử lý bạn khiếu nại”, “Lời giải thích (bắt buộc)”, “Chọn ảnh”, “Hủy”, “Gửi khiếu nại”.
- [SCR-M09-01--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--forbidden--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Đã hết hạn khiếu nại cho xử lý này”, “Về Mức cảnh cáo”.
- [SCR-M09-01--post--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--post--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Gửi khiếu nại”, “Xử lý bạn khiếu nại”, “Lời giải thích (bắt buộc)”, “Chọn ảnh”, “Hủy”, “Gửi khiếu nại”.
- [SCR-M09-01--submitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--submitted--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Gửi khiếu nại”, “Đã gửi khiếu nại”, “Xem Khiếu nại của tôi”.
- [SCR-M09-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--validation--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Gửi khiếu nại”, “Xử lý bạn khiếu nại”, “Lời giải thích (bắt buộc)”, “Chọn ảnh”, “Hủy”, “Gửi khiếu nại”.
- [SCR-M09-02--accepted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--accepted--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Khiếu nại của tôi”, “A902 · Khiếu nại cảnh cáo”.
- [SCR-M09-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop--dark.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Khiếu nại của tôi”.
- [SCR-M09-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Khiếu nại của tôi”.
- [SCR-M09-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--empty--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Khiếu nại của tôi”, “Bạn chưa gửi khiếu nại nào”.
- [SCR-M09-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--loading--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Khiếu nại của tôi”.
- [SCR-M09-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--pending--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Khiếu nại của tôi”, “A901 · Khiếu nại ban”.
- [SCR-M09-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--rejected--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Khiếu nại của tôi”, “A903 · Khiếu nại bài bị gỡ”, “Xem lại nội dung bị xử lý”.
- [SCR-SHARED-05--appeal-expired--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-expired--desktop.dc.html): đã đọc control/label: “Tài khoản đã bị khóa”, “OK”.
- [SCR-SHARED-05--appeal-pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-pending--desktop.dc.html): đã đọc control/label: “Tài khoản đã bị khóa”, “OK”.
- [SCR-SHARED-05--appeal-rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-rejected--desktop.dc.html): đã đọc control/label: “Tài khoản đã bị khóa”, “OK”.
- [SCR-SHARED-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--default--desktop--dark.dc.html): đã đọc control/label: “Tài khoản đã bị khóa”, “Gửi khiếu nại”, “OK”.
- [SCR-SHARED-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--default--desktop.dc.html): đã đọc control/label: “Tài khoản đã bị khóa”, “Gửi khiếu nại”, “OK”.

## 4. Server: declaring owner, implementation và entity

Boundary là `AdministrationController`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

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
        +appeal Appeal nullable
        +appealEvidence AppealEvidence nullable
      }
    }
    namespace Entry {
      class AdministrationController {
        +execute(principal,input) OwnAppealView
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) OwnAppealView
      }
      class AppealService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +findOwnedStep(context FlowContext, actorId Long, appealId Long) OwnAppealView
        +appealRepositoryFindByTargetForUpdateStep(context FlowContext, ref AppealTargetRef) Optional~Appeal~
        +appealCreateStep(context FlowContext, eligibility AppealEligibility, explanation String, now Instant) void
        +appealEvidenceCreateStep(context FlowContext, url String, appeal Appeal) void
        +appealRepositorySaveStep(context FlowContext, entity Appeal) Appeal
        +appealRepositoryFindOwnedStep(context FlowContext, actorId Long, appealId Long) OwnAppealView
      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) OwnAppealView
      }
      class AppealServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +findOwnedStep(context FlowContext, actorId Long, appealId Long) OwnAppealView
        +appealRepositoryFindByTargetForUpdateStep(context FlowContext, ref AppealTargetRef) Optional~Appeal~
        +appealCreateStep(context FlowContext, eligibility AppealEligibility, explanation String, now Instant) void
        +appealEvidenceCreateStep(context FlowContext, url String, appeal Appeal) void
        +appealRepositorySaveStep(context FlowContext, entity Appeal) Appeal
        +appealRepositoryFindOwnedStep(context FlowContext, actorId Long, appealId Long) OwnAppealView
      }
    }
    namespace Repository {
      class AppealRepository {
        +findByTargetForUpdate(ref AppealTargetRef) Optional~Appeal~
        +save(entity Appeal) Appeal
        +findOwned(actorId Long, appealId Long) OwnAppealView
      }
    }
    namespace Entities {
      class Appeal {
        -Long id
        -AppealType type
        -String explanation
        -Instant submittedAt
        -AppealStatus status
        -Instant lastHolderActionAt
        -AppealConclusion conclusion
        -String conclusionReason
        -Instant concludedAt
        -UserRole roleAtAction
        -User appellant
        -User holder
        -User concludedBy
        -Warning warning
        -Ban ban
        -ReportCase reportCase
        -Post post
        -Notification notificationByAppeal
        -List~AppealEvidence~ evidences
        +Appeal(AppealType type, String explanation, Instant submittedAt, AppealStatus status, Instant lastHolderActionAt, AppealConclusion conclusion, String conclusionReason, Instant concludedAt, UserRole roleAtAction, User appellant, User holder, User concludedBy, Warning warning, Ban ban, ReportCase reportCase, Post post)
        +create(eligibility AppealEligibility, explanation String, now Instant) void
      }
      class AppealEvidence {
        -Long id
        -String image
        -Appeal appeal
        +AppealEvidence(String image, Appeal appeal)
        +create(url String, appeal Appeal) void
      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class UserAccountService {
        +lockUsersOrdered(ids List~Long~) LockedUsers
      }
      class AppealAccess {
        +requireOwnedTarget(actor ActorContext, ref AppealTargetRef, now Instant) AppealEligibility
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    AppealServiceImpl ..|> AppealService
    ModerationWorkflowService --> AppealService
    ModerationWorkflowService --> UserAccessService
    ModerationWorkflowService --> UserAccountService
    ModerationWorkflowService --> AppealAccess
    AppealService --> AppealRepository
    AppealService --> Appeal
    AppealService --> AppealEvidence
    AdministrationController --> ModerationWorkflowService

    Appeal "1" <-- "0..*" AppealEvidence
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `eligibility` — `GET /api/v1/appeals/eligibility?ref=` | `AppealTargetRef` | `AppealFormView` | Mở khiếu nại |
| `submit` — `POST /api/v1/appeals` | `multipart{ref, explanation, evidences[]}` | `AppealReceipt` | Gửi khiếu nại |
| `mine` — `GET /api/v1/appeals and /{id}` | `OwnAppealFilter` | `OwnAppealView` | Xem hồ sơ của tôi |
| `ban` — `GET /api/v1/me/ban` | `empty` | `MyBanView` | Màn hình tài khoản bị khóa |

Controllers `AppealController`, `MeBanController`. Eligibility/read 200; submit 201. `AppealTargetRef{type, warningId?\|banId?\|postId?, originalActionId?, rejectedAt?}` di scrim in at ed unionđúngmộtloại. Không client roleAtAction. Deadline:warning issuedAt+7/10/15 theo levelAfter của chính row; temp ban endsAt; permanent+90 d; post removal+30 d; AI reject theo warning cùng lần hay+3 d. Explanation không trim thành nội dung khác ngoài validation không trống; giữ nguyên payload hợp lệ. GET me ban trả ban Id, kind, reason, endsAt, appeal Deadline, can Appeal, current AppealStatus tối thiểu. 400 files/explanation;403 wrong ban whitelist;404 notowner;409 already appealed/overturned/expired. Không edit/withdraw/delete. Invalidate own appeals/me ban receipt, không mark notification read tự động.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → OwnAppealView`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `AppealService.plan(actor ActorContext, input FlowInput) → OwnAppealView`: Điểm vào Appeal Service nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `UserAccountService.lockUsersOrdered(ids List~Long~) → LockedUsers`: Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

5. `AppealAccess.requireOwnedTarget(actor ActorContext, ref AppealTargetRef, now Instant) → AppealEligibility`: Whitelist warning/ban/post removal/AI post reject; kiểm own m ea su re, role_at_action, deadline cố định và chưa có appeal/overturned. At deadline đúng N×24 hkhôngnhận. BANNED chỉ chính ban hiệu lực, không đọc lịch sử rộng.

6. `AppealRepository.findByTargetForUpdate(ref AppealTargetRef) → Optional~Appeal~`: Serialize đúng m ea su re/lần reject; co mb in ed AI appeal chiếm cả post reject key và warning key để không gửi riêng warning. Unique const ra int trên identity đúng lần xử lý; mỗi m ea su re 1 appeal vĩnh viễn.

7. `Appeal.create(eligibility AppealEligibility, explanation String, now Instant) → void`: Gọi constructor thực Appeal(type, explanation, now, PENDING, null, null, null, null, roleAtAction, appellant, null, null, warning, ban, reportCase, post). Entity hiện thiếu rejectedAt/original Action Id scalar cần bổ sung theo CONTRACTS, không dùng postId alone cho historic identity.

8. `AppealEvidence.create(url String, appeal Appeal) → void`: AppealEvidence(url, appeal) cho ảnh hợp lệ. Upload ngoài tx, recheck deadline/quyền sau upload trước lưu; accepted At=Clocklúcreceivehợplệtheonguồn, thống nhất mốc trước khi lock không dùng request time client.

9. `AppealRepository.save(entity Appeal) → Appeal`: Lưu new row hoặc managed mutation của Appeal; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

10. `AppealRepository.findOwned(actorId Long, appealId Long) → OwnAppealView`: Projection explicit chỉ hồsơ own/xửlý/nội dung own readonly qua owner, không báo cáo gốc. ACTIVE theo SC; /banned status minimal thôi quyết định FE hiện hành, GAPM09001 không tự mở portal.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as NewAppealPage
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Mở khiếu nại
    U->>P: eligibility(input)
    P->>A: eligibility(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/appeals/eligibility?ref=
    alt valid result
    S-->>H: AppealFormView
    H-->>A: typed data
    A-->>P: AppealFormView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Gửi khiếu nại
    U->>P: submit(input)
    P->>A: submit(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/appeals
    alt valid result
    S-->>H: AppealReceipt
    H-->>A: typed data
    A-->>P: AppealReceipt
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Xem hồ sơ của tôi
    U->>P: mine(input)
    P->>A: mine(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/appeals and /{id}
    alt valid result
    S-->>H: OwnAppealView
    H-->>A: typed data
    A-->>P: OwnAppealView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Màn hình tài khoản bị khóa
    U->>P: ban(input)
    P->>A: ban(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/me/ban
    alt valid result
    S-->>H: MyBanView
    H-->>A: typed data
    A-->>P: MyBanView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Mở khiếu nại; page lấy Appeal Target Ref từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/appeals/eligibility?ref=; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Gửi khiếu nại; page lấy multipart{ref, explanation, evidences[]} từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng POST /api/v 1/appeals; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

14. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

15. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

16. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

17. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

18. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

19. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

20. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

21. Người thực hiện chọn control Xem hồ sơ của tôi; page lấy Own Appeal Filter từ state trong mục 2, không lấy actor/role từ input.

22. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

23. Feature API dùng GET /api/v 1/appeals and /{id}; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

24. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

25. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

26. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

27. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

28. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

29. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

30. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

31. Người thực hiện chọn control Màn hình tài khoản bị khóa; page lấy empty từ state trong mục 2, không lấy actor/role từ input.

32. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

33. Feature API dùng GET /api/v 1/me/ban; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

34. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

35. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

36. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

37. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

38. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

39. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

40. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

<!-- sequence-steps:authored:end -->

## 8. Sequence server — execution contract

```mermaid
sequenceDiagram
    autonumber
    participant E as AdministrationController
    participant C1 as ModerationWorkflowService
    participant C2 as AppealService
    participant C3 as UserAccessService
    participant C4 as UserAccountService
    participant C5 as AppealAccess
    participant C6 as AppealRepository
    participant C7 as Appeal
    participant C8 as AppealEvidence
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    opt matching mutation request only, recheck current guards
    C1->>C4: lockUsersOrdered(ids List~Long~)
    C4-->>C1: LockedUsers
    end
    C1->>C5: requireOwnedTarget(actor ActorContext, ref AppealTargetRef, now Instant)
    C5-->>C1: AppealEligibility
    C1->>C2: appealRepositoryFindByTargetForUpdateStep(context FlowContext, ref AppealTargetRef)
    C2->>C6: findByTargetForUpdate(ref AppealTargetRef)
    C6-->>C2: Optional~Appeal~
    C2-->>C1: Optional~Appeal~
    opt matching mutation request only, recheck current guards
    C1->>C2: appealCreateStep(context FlowContext, eligibility AppealEligibility, explanation String, now Instant)
    C2->>C7: create(eligibility AppealEligibility, explanation String, now Instant)
    C2-->>C1: step applied
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: appealEvidenceCreateStep(context FlowContext, url String, appeal Appeal)
    C2->>C8: create(url String, appeal Appeal)
    C2-->>C1: step applied
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: appealRepositorySaveStep(context FlowContext, entity Appeal)
    C2->>C6: save(entity Appeal)
    C6-->>C2: Appeal
    C2-->>C1: Appeal
    end
    C1->>C2: appealRepositoryFindOwnedStep(context FlowContext, actorId Long, appealId Long)
    C2->>C6: findOwned(actorId Long, appealId Long)
    C6-->>C2: OwnAppealView
    C2-->>C1: OwnAppealView
    C1-->>E: OwnAppealView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu AppealService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. AppealService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

7. `UserAccountService` trả Locked Users cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Whitelist warning/ban/post removal/AI post reject; kiểm own m ea su re, role_at_action, deadline cố định và chưa có appeal/overturned. At deadline đúng N×24 hkhôngnhận. BANNED chỉ chính ban hiệu lực, không đọc lịch sử rộng.

9. `AppealAccess` trả Appeal Eligibility cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

10. Workflow gọi AppealService.appealRepositoryFindByTargetForUpdateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

11. Serialize đúng m ea su re/lần reject; co mb in ed AI appeal chiếm cả post reject key và warning key để không gửi riêng warning. Unique const ra int trên identity đúng lần xử lý; mỗi m ea su re 1 appeal vĩnh viễn.

12. `AppealRepository` trả Optional~Appeal~ cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

13. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

14. Workflow gọi AppealService.appealCreateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

15. Gọi constructor thực Appeal(type, explanation, now, PENDING, null, null, null, null, roleAtAction, appellant, null, null, warning, ban, reportCase, post). Entity hiện thiếu rejectedAt/original Action Id scalar cần bổ sung theo CONTRACTS, không dùng postId alone cho historic identity.

16. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

17. Workflow gọi AppealService.appealEvidenceCreateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

18. AppealEvidence(url, appeal) cho ảnh hợp lệ. Upload ngoài tx, recheck deadline/quyền sau upload trước lưu; accepted At=Clocklúcreceivehợplệtheonguồn, thống nhất mốc trước khi lock không dùng request time client.

19. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

20. Workflow gọi AppealService.appealRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

21. Lưu new row hoặc managed mutation của Appeal; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

22. `AppealRepository` trả Appeal cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

23. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

24. Workflow gọi AppealService.appealRepositoryFindOwnedStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

25. Projection explicit chỉ hồsơ own/xửlý/nội dung own readonly qua owner, không báo cáo gốc. ACTIVE theo SC; /banned status minimal thôi quyết định FE hiện hành, GAPM09001 không tự mở portal.

26. `AppealRepository` trả Own Appeal View cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

27. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

28. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M09-001

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Ban đang hiệu lực từ màn hình tài khoản bị khóa | E1.1 | FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28, FR-M09-01.05, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E2 | user-choice | M1 | Ban vĩnh viễn từ email khi đã có phiên | E2.1 | FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28, FR-M09-01.05, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E3 | user-choice | M1 | Bài bị gỡ từ thông báo xử lý | E3.1 | FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28, FR-M09-01.05, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E4 | user-choice | M1 | Bài bị AI từ chối kèm cảnh cáo cùng lần | E4.1 | FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28, FR-M09-01.05, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E5 | user-choice | M1 | Bài AI từ chối không có cảnh cáo | E5.1 | FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28, FR-M09-01.05, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E6 | user-choice | M1 | Cảnh cáo AI độc lập với lần từ chối bài | E6.1 | FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28, FR-M09-01.05, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E7 | system | M4 | Giải thích trống | E7.1 | FR-M09-01.10, BR-M09-03, FR-M09-01.01, FR-M09-01.11, FR-M09-01.12 |
| E8 | system | M4 | Ảnh thứ tư | E8.1 | FR-M09-01.11, BR-M09-03, FR-M09-01.01, FR-M09-01.10, FR-M09-01.12 |
| E9 | system | M4 | Một ảnh quá 5MB | E9.1 | FR-M09-01.12, BR-M09-03, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11 |
| E10 | system | M4 | Tệp không JPEG/PNG/WebP | E10.1 | FR-M09-01.12, BR-M09-03, FR-M09-01.01, FR-M09-01.10, FR-M09-01.11 |
| E11 | system | M2 | Không sở hữu xử lý | E11.1 | FR-M09-01.09, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E12 | system | M2 | Đến đúng hạn hoặc sau hạn lúc nhận hợp lệ | E12.1 | FR-M09-01.13, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E13 | system | M2 | Xử lý đã có khiếu nại Chờ xét | E13.1 | FR-M09-01.14, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E14 | system | M2 | Xử lý đã có khiếu nại bị Từ chối hoặc Chấp nhận | E14.1 | FR-M09-01.14, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E15 | system | M2 | Xử lý đã Bị lật bởi hồ sơ liên quan trước khi gửi mới | E15.1 | FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E16 | system | M2 | BANNED gửi cảnh cáo, bài hoặc ban khác ban hiện hành | E16.1 | FR-M09-01.18, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E17 | system | M2 | Gửi riêng AI warning gắn cùng lần từ chối bài | E17.1 | FR-M09-01.21, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E18 | system | M2 | Loại không khiếu nại được | E18.1 | FR-M09-01.15, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |
| E19 | system | M4 | Có thể mở form khi còn hạn nhưng hết hạn trước khi sửa/gửi hợp lệ | E19.1 | FR-M09-01.13, BR-M09-04, BR-M09-05 |
| E20 | system | M4 | Hết hạn sau khi đã mở form | E20.1 | FR-M09-01.13, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |
| E21 | system | M4 | Có hồ sơ khác được lưu cho cùng xử lý trước lần gửi này | E21.1 | FR-M09-01.14, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |
| E22 | system | M4 | Xử lý bị lật trước khi gửi dữ liệu hợp lệ | E22.1 | FR-M09-01.23, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |
| E23 | system | M4 | Tài khoản chuyển BANNED trong lúc nhập khiếu nại cảnh cáo | E23.1 | FR-M09-01.18, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |
| E24 | system | M1 | ACT-008 — Mod Mai gửi khiếu nại cá nhân về cảnh cáo W907 do Admin An ra cho chính Mai; Mai ACTIVE, role lúc xử lý MODERATOR, chỉ Admin xét hồ sơ sau khi gửi. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E24.1 | FR-M09-01.06, FR-M09-01.04, FR-M09-01.05, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.10, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27, FR-M09-03.04, FR-M09-03.05, FR-M09-03.06, FR-M09-03.07, FR-M09-03.08, FR-M09-03.09, FR-M09-04.03, FR-M09-04.04, FR-M09-04.08, FR-M09-06.06, FR-M09-06.07, FR-M09-06.08, FR-M09-07.06, FR-M09-07.07, FR-M09-07.09, FR-M09-07.10, FR-M09-07.12, BR-M09-11, BR-M09-12, BR-M09-13, BR-M09-14 |
| E25 | system | M1 | ACT-001 — Guest gửi trực tiếp hoặc mở hồ sơ mà chưa có phiên (khác lối email ban qua đăng nhập). Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E25.1 | FR-M09-01.06, FR-M09-01.08, FR-M09-01.09, FR-M09-02.05, BR-M09-07, BR-M09-08, BR-M09-21 |
| E26 | system | M1 | ACT-001 — Email ban mở khi chưa có phiên: hoàn tất đăng nhập rồi gửi đúng ban; chuyển ACT001→ACT002 là đổi trạng thái cùng Lan, không đổi sang người khác. Actor khởi tạo ACT-001; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E26.1 | FR-M09-01.05, BR-M09-08, FR-M01-05.01, FR-M01-05.02, FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-28, BR-M09-29, FR-M01-05.05, FR-M01-05.06, FR-M01-05.08, FR-M09-01.01, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E27 | system | M1 | ACT-001 — Email ban: mật khẩu sai lần đầu, Lan sửa đúng rồi tiếp tục đến tiếp nhận hồ sơ. Actor khởi tạo ACT-001; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E27.1 | FR-M09-01.05, BR-M09-08, FR-M01-05.01, FR-M01-05.02, FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-28, BR-M09-29, FR-M01-05.05, FR-M01-05.06, FR-M01-05.08, FR-M09-01.01, BR-M09-03, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-09, BR-M09-22, BR-M09-27 |
| E28 | system | M1 | ACT-001 — Email ban mở chưa có phiên, sau đăng nhập mới phát hiện hết hạn. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E28.1 | FR-M09-01.05, BR-M09-08, FR-M01-05.01, FR-M01-05.02, FR-M09-01.13, BR-M09-04, BR-M09-05, FR-M01-05.05, FR-M01-05.07, FR-M01-05.09 |
| E29 | system | M1 | ACT-001 — Email ban chuyển qua đăng nhập nhưng tài khoản đăng nhập không phải người bị xử lý. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E29.1 | FR-M09-01.05, FR-M09-01.09, BR-M09-08, FR-M01-05.01 |
| E30 | system | M1 | ACT-001 — Email ban cần đăng nhập nhưng tài khoản đã DELETED. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E30.1 | FR-M09-01.05, BR-M09-08, FR-M01-05.01, FR-M01-05.02, FR-M09-01.08, FR-M01-05.03, FR-M01-05.04 |
| E31 | system | M1 | ACT-001 — Email ban cần đăng nhập nhưng tài khoản đã DEACTIVATED. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E31.1 | FR-M09-01.05, BR-M09-08, FR-M01-05.01, FR-M01-05.02, FR-M09-01.08, FR-M01-05.03, FR-M01-05.04 |

#### SC-M09-001/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | ACT-002 | Lan chọn lối Khiếu nại cho đúng xử lý được mô tả. — B901; Lan có phiên BANNED; B901 30 ngày từ 01/11 10:00, hạn 01/12 10:00; chưa có khiếu nại, chưa Bị lật — E1.2 — FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28 |
| E1.2 | SYSTEM | Hệ thống kiểm phiên/ownership, loại, hạn từ chính lần xử lý, chưa có hồ sơ/chưa Bị lật và điều kiện BANNED; mở đúng target với lời giải thích bắt buộc và giới hạn ảnh. Không lấy link làm quyền hoặc kéo dài hạn theo probation mới. — Lan có phiên BANNED; B901 30 ngày từ 01/11 10:00, hạn 01/12 10:00; chưa có khiếu nại, chưa Bị lật; Không có gộp. — E1.3 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| E1.3 | ACT-002 | Lan nhập giải thích, không đính kèm ảnh và gửi. — Giải thích=Đề nghị xét lại căn cứ; ảnh=[] (tùy chọn) — E1.4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |
| E1.4 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=B901; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | ACT-002 | Lan chọn lối Khiếu nại cho đúng xử lý được mô tả. — B905; Lan BANNED, có phiên; ban vĩnh viễn 01/11 10:00, hạn cố định 30/01/2027 10:00; mở đúng email của mình — E2.2 — FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28 |
| E2.2 | SYSTEM | Hệ thống kiểm phiên/ownership, loại, hạn từ chính lần xử lý, chưa có hồ sơ/chưa Bị lật và điều kiện BANNED; mở đúng target với lời giải thích bắt buộc và giới hạn ảnh. Không lấy link làm quyền hoặc kéo dài hạn theo probation mới. — Lan BANNED, có phiên; ban vĩnh viễn 01/11 10:00, hạn cố định 30/01/2027 10:00; mở đúng email của mình; Không có gộp. — E2.3 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| E2.3 | ACT-002 | Lan nhập giải thích, không đính kèm ảnh và gửi. — Giải thích=Đề nghị xét lại căn cứ; ảnh=[] (tùy chọn) — E2.4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |
| E2.4 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=B905; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-002 | Lan chọn lối Khiếu nại cho đúng xử lý được mô tả. — R903/P903; Lan ACTIVE; R903 gỡ P903 ngày 01/11 10:00, hạn 01/12 10:00; chưa có hồ sơ cho lần gỡ — E3.2 — FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28 |
| E3.2 | SYSTEM | Hệ thống kiểm phiên/ownership, loại, hạn từ chính lần xử lý, chưa có hồ sơ/chưa Bị lật và điều kiện BANNED; mở đúng target với lời giải thích bắt buộc và giới hạn ảnh. Không lấy link làm quyền hoặc kéo dài hạn theo probation mới. — Lan ACTIVE; R903 gỡ P903 ngày 01/11 10:00, hạn 01/12 10:00; chưa có hồ sơ cho lần gỡ; Không chiếm khiếu nại riêng của mọi chế tài; chỉ đúng lần gỡ. — E3.3 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| E3.3 | ACT-002 | Lan nhập giải thích, không đính kèm ảnh và gửi. — Giải thích=Đề nghị xét lại căn cứ; ảnh=[] (tùy chọn) — E3.4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |
| E3.4 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không chiếm khiếu nại riêng của mọi chế tài; chỉ đúng lần gỡ. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=R903/P903; loại=Bài viết; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-002 | Lan chọn lối Khiếu nại cho đúng xử lý được mô tả. — Q904/P904 + W904; Lan ACTIVE; từ chối 01/11 10:00, W904 đưa đến MEDIUM, hạn 11/11 10:00; chưa có hồ sơ của cả hai — E4.2 — FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28 |
| E4.2 | SYSTEM | Hệ thống kiểm phiên/ownership, loại, hạn từ chính lần xử lý, chưa có hồ sơ/chưa Bị lật và điều kiện BANNED; mở đúng target với lời giải thích bắt buộc và giới hạn ảnh. Không lấy link làm quyền hoặc kéo dài hạn theo probation mới. — Lan ACTIVE; từ chối 01/11 10:00, W904 đưa đến MEDIUM, hạn 11/11 10:00; chưa có hồ sơ của cả hai; Gộp Q904/P904 và W904 ra cùng lần, một hồ sơ, tính đã khiếu nại cho cả hai. — E4.3 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| E4.3 | ACT-002 | Lan nhập giải thích, không đính kèm ảnh và gửi. — Giải thích=Đề nghị xét lại căn cứ; ảnh=[] (tùy chọn) — E4.4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |
| E4.4 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Gộp Q904/P904 và W904 ra cùng lần, một hồ sơ, tính đã khiếu nại cho cả hai. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=Q904/P904 + W904; loại=Bài viết; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-002 | Lan chọn lối Khiếu nại cho đúng xử lý được mô tả. — Q905/P905; Lan ACTIVE; lần AI từ chối 08/11 10:00 không có warning đi kèm, hạn 11/11 10:00; không tạo warning giả — E5.2 — FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28 |
| E5.2 | SYSTEM | Hệ thống kiểm phiên/ownership, loại, hạn từ chính lần xử lý, chưa có hồ sơ/chưa Bị lật và điều kiện BANNED; mở đúng target với lời giải thích bắt buộc và giới hạn ảnh. Không lấy link làm quyền hoặc kéo dài hạn theo probation mới. — Lan ACTIVE; lần AI từ chối 08/11 10:00 không có warning đi kèm, hạn 11/11 10:00; không tạo warning giả; Không có warning cùng lần nên chỉ target lần AI từ chối. — E5.3 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| E5.3 | ACT-002 | Lan nhập giải thích, không đính kèm ảnh và gửi. — Giải thích=Đề nghị xét lại căn cứ; ảnh=[] (tùy chọn) — E5.4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |
| E5.4 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có warning cùng lần nên chỉ target lần AI từ chối. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=Q905/P905; loại=Bài viết; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-002 | Lan chọn lối Khiếu nại cho đúng xử lý được mô tả. — W906; Lan ACTIVE; AI cảnh cáo vì comment C906 ngày 05/11 10:00 đưa đến LIGHT, hạn 12/11 10:00; không phải warning gắn từ chối post — E6.2 — FR-M09-01.04, FR-M09-01.06, FR-M09-01.07, BR-M09-08, BR-M09-28 |
| E6.2 | SYSTEM | Hệ thống kiểm phiên/ownership, loại, hạn từ chính lần xử lý, chưa có hồ sơ/chưa Bị lật và điều kiện BANNED; mở đúng target với lời giải thích bắt buộc và giới hạn ảnh. Không lấy link làm quyền hoặc kéo dài hạn theo probation mới. — Lan ACTIVE; AI cảnh cáo vì comment C906 ngày 05/11 10:00 đưa đến LIGHT, hạn 12/11 10:00; không phải warning gắn từ chối post; Không có gộp; AI warning độc lập được khiếu nại như do staff ra. — E6.3 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| E6.3 | ACT-002 | Lan nhập giải thích, không đính kèm ảnh và gửi. — Giải thích=Đề nghị xét lại căn cứ; ảnh=[] (tùy chọn) — E6.4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |
| E6.4 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp; AI warning độc lập được khiếu nại như do staff ra. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=W906; loại=Cảnh cáo; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xét lại căn cứ, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống từ chối gửi khi thiếu giải thích hoặc từ chối ảnh vi phạm, nêu phần dữ liệu cần sửa; không lưu hồ sơ hợp lệ với dữ liệu sai. — explanation=trống — E7.2 — FR-M09-01.10, BR-M09-03 |
| E7.2 | ACT-002 | Lan bổ sung giải thích hoặc bỏ/thay ảnh vi phạm rồi gửi. — Giải thích=Đoạn trích bị hiểu sai ngữ cảnh; 3 ảnh JPEG/PNG/WebP 5MB,2MB,1MB; đúng 5MB được nhận nếu mọi guard khác hợp lệ — M4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |

#### SC-M09-001/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống từ chối gửi khi thiếu giải thích hoặc từ chối ảnh vi phạm, nêu phần dữ liệu cần sửa; không lưu hồ sơ hợp lệ với dữ liệu sai. — 4 ảnh PNG, mỗi ảnh 2MB — E8.2 — FR-M09-01.11, BR-M09-03 |
| E8.2 | ACT-002 | Lan bổ sung giải thích hoặc bỏ/thay ảnh vi phạm rồi gửi. — Giải thích=Đoạn trích bị hiểu sai ngữ cảnh; 3 ảnh JPEG/PNG/WebP 5MB,2MB,1MB; đúng 5MB được nhận nếu mọi guard khác hợp lệ — M4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |

#### SC-M09-001/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống từ chối gửi khi thiếu giải thích hoặc từ chối ảnh vi phạm, nêu phần dữ liệu cần sửa; không lưu hồ sơ hợp lệ với dữ liệu sai. — A.png 5.1MB — E9.2 — FR-M09-01.12, BR-M09-03 |
| E9.2 | ACT-002 | Lan bổ sung giải thích hoặc bỏ/thay ảnh vi phạm rồi gửi. — Giải thích=Đoạn trích bị hiểu sai ngữ cảnh; 3 ảnh JPEG/PNG/WebP 5MB,2MB,1MB; đúng 5MB được nhận nếu mọi guard khác hợp lệ — M4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |

#### SC-M09-001/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống từ chối gửi khi thiếu giải thích hoặc từ chối ảnh vi phạm, nêu phần dữ liệu cần sửa; không lưu hồ sơ hợp lệ với dữ liệu sai. — evidence.pdf 1MB — E10.2 — FR-M09-01.12, BR-M09-03 |
| E10.2 | ACT-002 | Lan bổ sung giải thích hoặc bỏ/thay ảnh vi phạm rồi gửi. — Giải thích=Đoạn trích bị hiểu sai ngữ cảnh; 3 ảnh JPEG/PNG/WebP 5MB,2MB,1MB; đúng 5MB được nhận nếu mọi guard khác hợp lệ — M4 — FR-M09-01.01, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, BR-M09-03 |

#### SC-M09-001/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — Lan gửi target của Bình — END:REJECTED — FR-M09-01.09, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — W901 hạn 15/11 10:00; thời điểm nhận 15/11 10:00 hoặc muộn hơn — END:REJECTED — FR-M09-01.13, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — W901 đã có A900 Chờ xét — END:REJECTED — FR-M09-01.14, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — W901 đã có hồ sơ Đã kết luận; không gửi lại — END:REJECTED — FR-M09-01.14, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — W901 Bị lật dù chưa có hồ sơ riêng W901 — END:REJECTED — FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E16 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E16.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — Lan BANNED do B901, target W901/P903/B-old — END:REJECTED — FR-M09-01.18, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E17 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E17.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — Target W904 đi kèm Q904/P904; phải dùng hồ sơ gộp đúng điều kiện — END:REJECTED — FR-M09-01.21, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E18 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E18.1 | SYSTEM | Hệ thống kiểm điều kiện trước mở phần nhập và từ chối hồ sơ mới theo nguồn; không lưu trùng, đổi target hoặc tự kéo dài hạn. Hồ sơ đã có giữ nguyên. — Comment Bị ẩn; nhóm ẩn/khóa; kiểm duyệt cấp nhóm; giáng Mod; thu hồi Admin — END:REJECTED — FR-M09-01.15, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-24, BR-M09-29 |

#### SC-M09-001/E19 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E19.1 | SYSTEM | Hệ thống xét tại lúc nhận dữ liệu hợp lệ, từ chối vì hết hạn; không dùng thời điểm mở trang giữ chỗ cho khiếu nại. — W901 mở 15/11 09:59; sửa ảnh và gửi hợp lệ lúc 15/11 10:00 — END:REJECTED — FR-M09-01.13, BR-M09-04, BR-M09-05 |

#### SC-M09-001/E20 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E20.1 | SYSTEM | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. — M2 còn hạn; khi nhận hợp lệ W901 đã tới hạn 15/11 10:00 — END:REJECTED — FR-M09-01.13, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |

#### SC-M09-001/E21 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E21.1 | SYSTEM | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. — M2 chưa có hồ sơ; lúc M4 đã có A899 của W901 — END:REJECTED — FR-M09-01.14, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |

#### SC-M09-001/E22 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E22.1 | SYSTEM | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. — M2 W901 chưa Bị lật; M4 W901 đã Bị lật qua hồ sơ bài — END:REJECTED — FR-M09-01.23, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |

#### SC-M09-001/E23 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E23.1 | SYSTEM | Hệ thống kiểm điều kiện hiện tại và từ chối lưu hồ sơ mới; mở form trước đó không giữ chỗ hoặc cấp quyền vượt guard. — Lan ACTIVE ở M2, BANNED do B901 ở M4; target W901 — END:REJECTED — FR-M09-01.18, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-29 |

#### SC-M09-001/E24 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E24.1 | ACT-008 | Mai chọn Khiếu nại trong thông báo W907 của mình. — W907 Admin An ra 05/11 10:00, đưa Mai LIGHT, hạn 12/11 10:00; Mai ACTIVE; chưa hồ sơ/Bị lật — E24.2 — FR-M09-01.06 |
| E24.2 | SYSTEM | Hệ thống kiểm đúng chủ/phiên, cảnh cáo thuộc whitelist, còn hạn và chưa có hồ sơ/Bị lật; trả phần giải thích và ảnh tùy chọn. — Mai ACTIVE; target W907, không phải cảnh cáo đi kèm AI từ chối — E24.3 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29 |
| E24.3 | ACT-008 | Mai nhập giải thích và gửi khiếu nại. — Đề nghị xét lại căn cứ; không ảnh; actor là người bị cảnh cáo — E24.4 — FR-M09-01.01, FR-M09-01.10, BR-M09-03 |
| E24.4 | SYSTEM | Hệ thống kiểm lại dữ liệu và điều kiện, lưu A907 Chờ xét/chưa giữ với người gửi Mai/role khi xử lý MODERATOR, W907, giải thích và T; đưa hàng chờ chỉ Admin được thấy/nhận/xét, trả đã tiếp nhận. Không cho Mai tự xét hoặc rút/sửa. — A907 loại Cảnh cáo; role lịch sử MODERATOR; không cấp quyền xét cho Mod khác — END:SUCCESS — FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.20, FR-M09-01.22, BR-M09-03, BR-M09-06, BR-M09-09, BR-M09-22, BR-M09-24, BR-M09-27, FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-07, BR-M09-08, BR-M09-28, BR-M09-29, FR-M09-03.04, FR-M09-03.05, FR-M09-03.06, FR-M09-03.07, FR-M09-03.08, FR-M09-03.09, FR-M09-04.03, FR-M09-04.04, FR-M09-04.08, FR-M09-06.06, FR-M09-06.07, FR-M09-06.08, FR-M09-07.06, FR-M09-07.07, FR-M09-07.09, FR-M09-07.10, FR-M09-07.12, BR-M09-11, BR-M09-12, BR-M09-13, BR-M09-14 |

#### SC-M09-001/E25 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E25.1 | ACT-001 | Guest yêu cầu gửi khiếu nại về một lần xử lý của mình. — Không có phiên; biết target/ID không cấp quyền — E25.2 — FR-M09-01.06 |
| E25.2 | SYSTEM | Hệ thống từ chối gửi hoặc đọc hồ sơ riêng khi chưa đăng nhập; không tạo hồ sơ, cấp quyền chủ thể hoặc để lộ thông tin. — Không có kết quả M01 xác nhận danh tính — END:REJECTED — FR-M09-01.08, FR-M09-01.09, FR-M09-02.05, BR-M09-07, BR-M09-08, BR-M09-21 |

#### SC-M09-001/E26 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E26.1 | ACT-001 | Lan chưa có phiên mở link khiếu nại trong email ban B901. — B901 của U-LAN; email chỉ lối vào, không token cấp quyền — E26.2 — FR-M09-01.05, BR-M09-08 |
| E26.2 | SYSTEM | Hệ thống đưa qua đăng nhập M01, giữ target B901 để tiếp tục sau xác thực; chưa cấp quyền gửi. — Không phiên; B901 được giữ làm đích, chưa lưu hồ sơ — E26.3 — FR-M09-01.05, BR-M09-08 |
| E26.3 | ACT-001 | Lan nhập email và mật khẩu của bộ giả lập rồi gửi đăng nhập. — email=lan@example.test; mật khẩu đúng (không ghi giá trị); account BANNED — E26.4 — FR-M01-05.01, FR-M01-05.02 |
| E26.4 | SYSTEM | Hệ thống xác thực đúng theo M01, xét BANNED trước mức xác minh và tạo phiên; chỉ quyền trên màn khóa/đường khiếu nại chính ban. Trở đúng B901, kiểm ownership, ban đang hiệu lực/còn hạn, chưa có hồ sơ/Bị lật rồi trả phần gửi cho ban, không mở lịch sử rộng hoặc cho cảnh cáo/bài. — Lan chuyển từ Guest ACT-001 sang User ACT-002, vẫn cùng người U-LAN; B901 30 ngày từ 01/11, hạn 01/12; T còn hạn — E26.5 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M01-05.01, FR-M01-05.05, FR-M01-05.06, FR-M01-05.08 |
| E26.5 | ACT-002 | Lan có phiên nhập lời giải thích và gửi khiếu nại chính B901. — Đề nghị xem lại căn cứ ban; không ảnh; BANNED chỉ ban hiện hành — E26.6 — FR-M09-01.01, FR-M09-01.04, FR-M09-01.18, BR-M09-03, BR-M09-07 |
| E26.6 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=B901; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xem lại căn cứ ban, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E27 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E27.1 | ACT-001 | Lan chưa có phiên mở link khiếu nại trong email ban B901. — B901 của U-LAN; email chỉ lối vào, không token cấp quyền — E27.2 — FR-M09-01.05, BR-M09-08 |
| E27.2 | SYSTEM | Hệ thống đưa qua đăng nhập M01, giữ target B901 để tiếp tục sau xác thực; chưa cấp quyền gửi. — Không phiên; B901 được giữ làm đích, chưa lưu hồ sơ — E27.3 — FR-M09-01.05, BR-M09-08 |
| E27.3 | ACT-001 | Lan nhập email và mật khẩu của bộ giả lập rồi gửi đăng nhập. — email=lan@example.test; mật khẩu sai (không ghi giá trị); account BANNED — E27.4 — FR-M01-05.01, FR-M01-05.02 |
| E27.4 | SYSTEM | Hệ thống M01 từ chối đăng nhập sai, chưa tạo phiên hoặc cấp quyền gửi; giữ việc gửi chưa thực hiện. — Email/mật khẩu không đúng; không tự thành công — E27.5 — FR-M01-05.02 |
| E27.5 | ACT-001 | Lan sửa mật khẩu của bộ giả lập và gửi đăng nhập lại. — lan@example.test; mật khẩu đúng, không ghi giá trị — E27.6 — FR-M01-05.01 |
| E27.6 | SYSTEM | Hệ thống xác thực đúng theo M01, xét BANNED trước mức xác minh và tạo phiên; chỉ quyền trên màn khóa/đường khiếu nại chính ban. Trở đúng B901, kiểm ownership, ban đang hiệu lực/còn hạn, chưa có hồ sơ/Bị lật rồi trả phần gửi cho ban, không mở lịch sử rộng hoặc cho cảnh cáo/bài. — Lan chuyển từ Guest ACT-001 sang User ACT-002, vẫn cùng người U-LAN; B901 30 ngày từ 01/11, hạn 01/12; T còn hạn — E27.7 — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M01-05.01, FR-M01-05.05, FR-M01-05.06, FR-M01-05.08 |
| E27.7 | ACT-002 | Lan có phiên nhập lời giải thích và gửi khiếu nại chính B901. — Đề nghị xem lại căn cứ ban; không ảnh; BANNED chỉ ban hiện hành — E27.8 — FR-M09-01.01, FR-M09-01.04, FR-M09-01.18, BR-M09-03, BR-M09-07 |
| E27.8 | SYSTEM | Hệ thống kiểm lại phiên, đúng chủ, whitelist/điều kiện ACTIVE hoặc chính ban hiệu lực nếu BANNED, hạn tại lúc nhận hợp lệ, chưa có khiếu nại/chưa Bị lật và dữ liệu giải thích/ảnh. Lưu người gửi, loại, đúng lần xử lý, nguyên giải thích/ảnh hợp lệ vừa gửi, thời điểm nhận và Chờ xét/chưa giữ; đưa vào hàng chờ riêng, trả đã tiếp nhận. Không có gộp. Không tự xét/lật xử lý; giữ hồ sơ kể cả tài khoản sau đó xóa, không cho rút/sửa. — Khiếu nại mới A900; target=B901; loại=Ban; người gửi U-LAN; payload chuẩn: explanation=Đề nghị xem lại căn cứ ban, ảnh=[]; nếu nhập lại ở E thì dùng đúng payload đã sửa ở bước đó (bộ 3 ảnh 5MB,2MB,1MB), không thay bằng payload chuẩn; received=T; Chờ xét, holder=trống — END:SUCCESS — FR-M09-01.04, FR-M09-01.05, FR-M09-01.06, FR-M09-01.07, FR-M09-01.08, FR-M09-01.09, FR-M09-01.13, FR-M09-01.14, FR-M09-01.15, FR-M09-01.18, FR-M09-01.20, FR-M09-01.21, FR-M09-01.23, BR-M09-01, BR-M09-02, BR-M09-04, BR-M09-05, BR-M09-06, BR-M09-07, BR-M09-08, BR-M09-24, BR-M09-28, BR-M09-29, FR-M09-01.01, FR-M09-01.02, FR-M09-01.03, FR-M09-01.10, FR-M09-01.11, FR-M09-01.12, FR-M09-01.16, FR-M09-01.22, BR-M09-03, BR-M09-09, BR-M09-22, BR-M09-27 |

#### SC-M09-001/E28 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E28.1 | ACT-001 | Lan chưa có phiên mở link khiếu nại trong email ban B901. — B901 của U-LAN; email chỉ lối vào, không token cấp quyền — E28.2 — FR-M09-01.05, BR-M09-08 |
| E28.2 | SYSTEM | Hệ thống đưa qua đăng nhập M01, giữ target B901 để tiếp tục sau xác thực; chưa cấp quyền gửi. — Không phiên; B901 được giữ làm đích, chưa lưu hồ sơ — E28.3 — FR-M09-01.05, BR-M09-08 |
| E28.3 | ACT-001 | Lan nhập email và mật khẩu của bộ giả lập rồi gửi đăng nhập. — email=lan@example.test; mật khẩu đúng (không ghi giá trị); account BANNED — E28.4 — FR-M01-05.01, FR-M01-05.02 |
| E28.4 | SYSTEM | Hệ thống xác thực đúng, tạo phiên BANNED nhưng khi kiểm B901 ban vĩnh viễn đã tới hạn 90×24 h thì từ chối gửi. Màn khóa giữ lý do/nút OK, ẩn nút và thời gian khiếu nại; không dùng link email vượt hạn. — Snapshot B901 vĩnh viễn từ 12/08/2026 10:00, hạn 10/11 10:00; xử lý lúc T đúng hạn, bị từ chối; không tạo hồ sơ — END:REJECTED — FR-M09-01.05, FR-M09-01.13, BR-M09-04, BR-M09-05, BR-M09-08, FR-M01-05.05, FR-M01-05.07, FR-M01-05.09 |

#### SC-M09-001/E29 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E29.1 | ACT-001 | Bình chưa có phiên mở link email ban B901 có target là Lan. — Guest đang thao tác là Bình từ đầu; B901 thuộc U-LAN, link không cấp quyền cho Bình — E29.2 — FR-M09-01.05, FR-M09-01.09, BR-M09-08 |
| E29.2 | SYSTEM | Hệ thống đưa qua đăng nhập M01, giữ target B901 để tiếp tục sau xác thực; chưa cấp quyền gửi. — Không phiên; B901 được giữ làm đích, chưa lưu hồ sơ — E29.3 — FR-M09-01.05, BR-M09-08 |
| E29.3 | ACT-001 | Bình đăng nhập tài khoản của Bình khi mở link B901 của Lan. — Bình ACTIVE, đã xác minh; email/mật khẩu giả lập đúng — E29.4 — FR-M01-05.01 |
| E29.4 | SYSTEM | Hệ thống xác thực Bình theo M01 nhưng M09 từ chối ownership B901 thuộc Lan, không mở quyền gửi cho Bình hoặc làm thay đổi hồ sơ/ban Lan. — Phiên U-BINH; target thuộc U-LAN; không tạo khiếu nại — END:REJECTED — FR-M09-01.05, FR-M09-01.09, BR-M09-08, FR-M01-05.01 |

#### SC-M09-001/E30 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E30.1 | ACT-001 | Lan chưa có phiên mở link khiếu nại trong email ban B901. — B901 của U-LAN; email chỉ lối vào, không token cấp quyền — E30.2 — FR-M09-01.05, BR-M09-08 |
| E30.2 | SYSTEM | Hệ thống đưa qua đăng nhập M01, giữ target B901 để tiếp tục sau xác thực; chưa cấp quyền gửi. — Không phiên; B901 được giữ làm đích, chưa lưu hồ sơ — E30.3 — FR-M09-01.05, BR-M09-08 |
| E30.3 | ACT-001 | Lan nhập email và mật khẩu của bộ giả lập rồi gửi đăng nhập. — email=lan@example.test; mật khẩu giả lập đúng; tài khoản hiện DELETED, không còn BANNED trong snapshot nhánh — E30.4 — FR-M01-05.01, FR-M01-05.02 |
| E30.4 | SYSTEM | Hệ thống M01 từ chối đăng nhập tài khoản DELETED, giữ trạng thái và không cấp phiên/quyền gửi khiếu nại từ link. — Không có phiên xác thực hoặc hồ sơ mới — END:REJECTED — FR-M09-01.05, FR-M09-01.08, FR-M01-05.03, FR-M01-05.04 |

#### SC-M09-001/E31 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E31.1 | ACT-001 | Lan chưa có phiên mở link khiếu nại trong email ban B901. — B901 của U-LAN; email chỉ lối vào, không token cấp quyền — E31.2 — FR-M09-01.05, BR-M09-08 |
| E31.2 | SYSTEM | Hệ thống đưa qua đăng nhập M01, giữ target B901 để tiếp tục sau xác thực; chưa cấp quyền gửi. — Không phiên; B901 được giữ làm đích, chưa lưu hồ sơ — E31.3 — FR-M09-01.05, BR-M09-08 |
| E31.3 | ACT-001 | Lan nhập email và mật khẩu của bộ giả lập rồi gửi đăng nhập. — email=lan@example.test; mật khẩu giả lập đúng; tài khoản hiện DEACTIVATED, không còn BANNED trong snapshot nhánh — E31.4 — FR-M01-05.01, FR-M01-05.02 |
| E31.4 | SYSTEM | Hệ thống M01 từ chối đăng nhập tài khoản DEACTIVATED, giữ trạng thái và không cấp phiên/quyền gửi khiếu nại từ link. — Không có phiên xác thực hoặc hồ sơ mới — END:REJECTED — FR-M09-01.05, FR-M09-01.08, FR-M01-05.03, FR-M01-05.04 |

### SC-M09-002

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | A902 đã kết luận Chấp nhận | E1.1 | FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, FR-M09-02.05, FR-M09-01.22, BR-M09-06, BR-M09-21, BR-M09-27 |
| E2 | system | M2 | A902 đã kết luận Từ chối | E2.1 | FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, FR-M09-02.05, FR-M09-01.22, BR-M09-06, BR-M09-21, BR-M09-27 |
| E3 | user-choice | M2 | Lan chọn mở nội dung liên quan: bài của Lan, Đã xóa hẳn, còn dữ liệu được giữ | E3.1 | FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, BR-M09-21, FR-M09-02.03, FR-M03-07.08, FR-M03-17.02 |
| E4 | user-choice | M2 | Lan chọn mở nội dung liên quan: bài của Lan Tự ẩn hoặc Đã xóa, đúng nội dung liên quan hồ sơ | E4.1 | FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, BR-M09-21, FR-M09-02.03, FR-M03-07.02, FR-M03-07.08 |
| E5 | user-choice | M2 | Lan chọn mở nội dung liên quan: bình luận của Lan liên quan cảnh cáo, đã xóa hoặc hiện Bị ẩn | E5.1 | FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, BR-M09-21, FR-M09-02.03, FR-M04-05.07, FR-M04-06.03 |
| E6 | system | M2 | Người dùng mở hồ sơ người khác | E6.1 | FR-M09-02.05, BR-M09-21 |
| E7 | user-choice | M2 | Lan muốn sửa lời giải thích hoặc ảnh | E7.1 | FR-M09-01.22, FR-M09-02.01, FR-M09-02.02, BR-M09-27 |
| E8 | user-choice | M2 | Lan muốn rút hồ sơ đã gửi | E8.1 | FR-M09-01.22, FR-M09-02.01, FR-M09-02.02, BR-M09-27 |
| E9 | system | M1 | ACT-008 — Mod Mai ACTIVE mở khiếu nại cá nhân A907 của mình như người khiếu nại, không dùng quyền điều tra staff để vượt sở hữu. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M09-02.01, FR-M09-02.02, FR-M09-02.03, FR-M09-02.04, FR-M09-02.05, FR-M09-01.22, BR-M09-21, BR-M09-27 |
| E10 | system | M1 | ACT-001 — Guest gửi trực tiếp hoặc mở hồ sơ mà chưa có phiên (khác lối email ban qua đăng nhập). Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M09-02.01, FR-M09-01.08, FR-M09-01.09, FR-M09-02.05, BR-M09-07, BR-M09-08, BR-M09-21 |

#### SC-M09-002/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm chính chủ/phiên và trả hồ sơ A902, xử lý, giải thích/ảnh của Lan cùng kết luận Chấp nhận và lý do; không trả dữ liệu tố cáo hoặc mở quyền rút/sửa/gửi lại. — Lan ACTIVE; A902 Đã kết luận/Chấp nhận; lý do=Xử lý gốc không phù hợp căn cứ — END:SUCCESS — FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, FR-M09-02.05, FR-M09-01.22, BR-M09-06, BR-M09-21, BR-M09-27 |

#### SC-M09-002/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm chính chủ/phiên và trả hồ sơ A902, xử lý, giải thích/ảnh của Lan cùng kết luận Từ chối và lý do; không trả dữ liệu tố cáo hoặc mở quyền rút/sửa/gửi lại. — Lan ACTIVE; A902 Đã kết luận/Từ chối; lý do=Căn cứ xử lý gốc phù hợp — END:SUCCESS — FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, FR-M09-02.05, FR-M09-01.22, BR-M09-06, BR-M09-21, BR-M09-27 |

#### SC-M09-002/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống xác nhận chính chủ, trả hồ sơ/trạng thái và kết luận+lý do nếu có, không kèm thông tin tố cáo. — A902 của Lan; chỉ hồ sơ liên quan P902 — E3.2 — FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, BR-M09-21 |
| E3.2 | ACT-002 | Lan mở P902 từ khiếu nại của mình. — bài của Lan, Đã xóa hẳn, còn dữ liệu được giữ — E3.3 — FR-M09-02.03 |
| E3.3 | SYSTEM | Hệ thống kiểm chính tác giả/nội dung liên quan và hiển thị chỉ đọc, kể cả đã xóa/xóa hẳn; giữ mọi lớp trạng thái và không phục hồi công khai. Không tạo bản chụp lúc bị xử lý hoặc cho sửa/xóa qua đường xem lại. — P902; chỉ đọc; không hiển thị reporter/lý do/mô tả/ảnh của báo cáo — END:SUCCESS — FR-M09-02.03, FR-M09-02.04, BR-M09-21, FR-M03-07.08, FR-M03-17.02 |

#### SC-M09-002/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống xác nhận chính chủ, trả hồ sơ/trạng thái và kết luận+lý do nếu có, không kèm thông tin tố cáo. — A902 của Lan; chỉ hồ sơ liên quan P902 — E4.2 — FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, BR-M09-21 |
| E4.2 | ACT-002 | Lan mở P902 từ khiếu nại của mình. — bài của Lan Tự ẩn hoặc Đã xóa, đúng nội dung liên quan hồ sơ — E4.3 — FR-M09-02.03 |
| E4.3 | SYSTEM | Hệ thống kiểm chính tác giả/nội dung liên quan và hiển thị chỉ đọc, kể cả đã xóa/xóa hẳn; giữ mọi lớp trạng thái và không phục hồi công khai. Không tạo bản chụp lúc bị xử lý hoặc cho sửa/xóa qua đường xem lại. — P902; chỉ đọc; không hiển thị reporter/lý do/mô tả/ảnh của báo cáo — END:SUCCESS — FR-M09-02.03, FR-M09-02.04, BR-M09-21, FR-M03-07.02, FR-M03-07.08 |

#### SC-M09-002/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống xác nhận chính chủ, trả hồ sơ/trạng thái và kết luận+lý do nếu có, không kèm thông tin tố cáo. — A902 của Lan; chỉ hồ sơ liên quan C902 — E5.2 — FR-M09-02.01, FR-M09-02.02, FR-M09-02.04, BR-M09-21 |
| E5.2 | ACT-002 | Lan mở C902 từ khiếu nại của mình. — bình luận của Lan liên quan cảnh cáo, đã xóa hoặc hiện Bị ẩn — E5.3 — FR-M09-02.03 |
| E5.3 | SYSTEM | Hệ thống kiểm chính tác giả/nội dung liên quan và hiển thị chỉ đọc, kể cả đã xóa/xóa hẳn; giữ mọi lớp trạng thái và không phục hồi công khai. Không tạo bản chụp lúc bị xử lý hoặc cho sửa/xóa qua đường xem lại. — C902; chỉ đọc; không hiển thị reporter/lý do/mô tả/ảnh của báo cáo — END:SUCCESS — FR-M09-02.03, FR-M09-02.04, BR-M09-21, FR-M04-05.07, FR-M04-06.03 |

#### SC-M09-002/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống từ chối đọc hồ sơ khác người khiếu nại; vai trò staff nếu có phải dùng chức năng điều tra theo quyền riêng. — actor Lan; A902 thuộc Bình trong snapshot nhánh — END:REJECTED — FR-M09-02.05, BR-M09-21 |

#### SC-M09-002/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống không cho sửa lời giải thích hoặc ảnh, giữ nguyên hồ sơ đã gửi và trả thông tin chỉ đọc được phép; không xóa hoặc tạo phiên bản khiếu nại mới. — A902 Chờ xét/Đã kết luận; nội dung giải thích/ảnh giữ nguyên — END:REJECTED — FR-M09-01.22, FR-M09-02.01, FR-M09-02.02, BR-M09-27 |

#### SC-M09-002/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống không cho rút hồ sơ đã gửi, giữ nguyên hồ sơ đã gửi và trả thông tin chỉ đọc được phép; không xóa hoặc tạo phiên bản khiếu nại mới. — A902 Chờ xét/Đã kết luận; nội dung giải thích/ảnh giữ nguyên — END:REJECTED — FR-M09-01.22, FR-M09-02.01, FR-M09-02.02, BR-M09-27 |

#### SC-M09-002/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | ACT-008 | Mai mở A907 của chính mình. — A907 về W907 của Mai; Mai ACTIVE; Chờ xét hoặc Đã kết luận — E9.2 — FR-M09-02.01 |
| E9.2 | SYSTEM | Hệ thống kiểm chính chủ, trả xử lý/lời giải thích/ảnh/trạng thái và kết luận+lý do nếu có, giấu dữ liệu tố cáo; chỉ đọc, không rút/sửa. Đây không phải việc Mod xét hồ sơ của mình. — Mai là appellant A907; nếu mở nội dung liên quan chỉ nội dung của Mai theo quyền — END:SUCCESS — FR-M09-02.01, FR-M09-02.02, FR-M09-02.03, FR-M09-02.04, FR-M09-02.05, FR-M09-01.22, BR-M09-21, BR-M09-27 |

#### SC-M09-002/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | ACT-001 | Guest yêu cầu xem hồ sơ khiếu nại và nội dung liên quan của mình. — Không có phiên; biết target/ID không cấp quyền — E10.2 — FR-M09-02.01 |
| E10.2 | SYSTEM | Hệ thống từ chối gửi hoặc đọc hồ sơ riêng khi chưa đăng nhập; không tạo hồ sơ, cấp quyền chủ thể hoặc để lộ thông tin. — Không có kết quả M01 xác nhận danh tính — END:REJECTED — FR-M09-01.08, FR-M09-01.09, FR-M09-02.05, BR-M09-07, BR-M09-08, BR-M09-21 |

## 10. AUT và rule đầu vào

### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|
| FR-M01-05.01 | Khi Guest gửi đúng email và mật khẩu của một tài khoản, hệ thống phải xét trạng thái tài khoản trước, rồi mới xét mức xác minh. |
| FR-M01-05.02 | Nếu email hoặc mật khẩu không đúng, hệ thống phải từ chối đăng nhập. |
| FR-M01-05.03 | Nếu tài khoản ở trạng thái DELETED, hệ thống phải từ chối đăng nhập. |
| FR-M01-05.04 | Nếu tài khoản ở trạng thái DEACTIVATED, hệ thống phải từ chối đăng nhập và giữ tài khoản ở trạng thái DEACTIVATED. |
| FR-M01-05.05 | Khi tài khoản BANNED đăng nhập đúng, hệ thống phải tạo phiên đăng nhập và chỉ hiển thị màn hình tài khoản bị khóa. |
| FR-M01-05.06 | Trong khi tài khoản BANNED, hệ thống phải từ chối mọi thao tác của tài khoản đó trừ gửi khiếu nại và đăng xuất. |
| FR-M01-05.07 | Hệ thống phải hiển thị lý do ban và nút OK trên màn hình tài khoản bị khóa. |
| FR-M01-05.08 | Trong khi còn thời hạn khiếu nại, hệ thống phải hiển thị thời gian khiếu nại còn lại và nút khiếu nại trên màn hình tài khoản bị khóa. |
| FR-M01-05.09 | Nếu đã hết thời hạn khiếu nại, hệ thống phải ẩn thời gian khiếu nại và nút khiếu nại trên màn hình tài khoản bị khóa. |
| FR-M03-07.02 | Nếu bài không ở trạng thái hiển thị công khai, hệ thống phải không hiển thị bài cho người khác tác giả, trừ bài Chờ duyệt trong hàng chờ ở FR-M03-06.01, bài Bị gắn cờ, Bị Mod ẩn mà Mod, Admin xem khi xử lý ở M08, M09, và bài Tự ẩn, Đã xóa, Đã xóa hẳn mà Mod, Admin xem trong báo cáo, lịch sử báo cáo, khiếu nại (FR-M03-07.11, FR-M03-17.04). |
| FR-M03-07.08 | Khi tác giả mở thông báo kết quả xử lý báo cáo về bài của mình hoặc mở khiếu nại của mình liên quan tới bài, hệ thống phải hiển thị bài ở chế độ chỉ đọc, kể cả khi bài Đã xóa hẳn. |
| FR-M03-17.02 | Khi gắn cờ Đã xóa hẳn, hệ thống phải giữ nguyên nội dung bài, tệp đính kèm, poll, phiếu bình chọn, lịch sử sửa, liên kết với Topic, Tag và bình luận của bài. |
| FR-M09-01.01 | Khi người dùng gửi một khiếu nại hợp lệ, hệ thống phải lưu khiếu nại với người khiếu nại, loại khiếu nại, xử lý bị khiếu nại, lời giải thích, bằng chứng, thời điểm gửi và trạng thái Chờ xét (BR-M09-01). |
| FR-M09-01.02 | Khi lưu một khiếu nại, hệ thống phải đưa khiếu nại vào hàng chờ khiếu nại, tách khỏi hàng chờ báo cáo (BR-M09-09). |
| FR-M09-01.03 | Khi lưu một khiếu nại, hệ thống phải gắn loại khiếu nại theo xử lý bị khiếu nại: ban, cảnh cáo, hoặc bài viết (bài bị gỡ, bài bị AI tự từ chối) (BR-M09-09). |
| FR-M09-01.04 | Khi tài khoản BANNED chọn "Gửi khiếu nại" trên màn hình tài khoản bị khóa, hệ thống phải mở trang gửi khiếu nại cho ban đang hiệu lực (BR-M09-07). |
| FR-M09-01.05 | Khi người chưa đăng nhập mở đường dẫn khiếu nại trong email ban, hệ thống phải đưa người đó qua đăng nhập rồi tới trang gửi khiếu nại (BR-M09-08). |
| FR-M09-01.06 | Khi người bị xử lý chọn nút Khiếu nại trong thông báo về một cảnh cáo, một ban, một bài bị gỡ hoặc một bài bị AI tự từ chối, bất kể người ra xử lý là AI, Mod hay Admin, hệ thống phải mở trang gửi khiếu nại cho đúng xử lý đó (BR-M09-28). |
| FR-M09-01.07 | Hệ thống phải cho khiếu nại cảnh cáo do AI tự ra như cảnh cáo do Mod, Admin ra (BR-M09-01). |
| FR-M09-01.08 | Nếu người gửi chưa đăng nhập, hệ thống phải từ chối khiếu nại. |
| FR-M09-01.09 | Nếu người gửi khác người bị xử lý (người bị cảnh cáo, người bị ban hoặc tác giả của bài), hệ thống phải từ chối khiếu nại. |
| FR-M09-01.10 | Nếu lời giải thích trống, hệ thống phải từ chối gửi khiếu nại (BR-M09-03). |
| FR-M09-01.11 | Nếu người khiếu nại đính kèm ảnh bằng chứng thứ tư, hệ thống phải từ chối ảnh đó (BR-M09-03). |
| FR-M09-01.12 | Nếu một ảnh bằng chứng lớn hơn 5MB hoặc có định dạng khác JPEG, PNG, WebP, hệ thống phải từ chối ảnh đó (BR-M09-03). |
| FR-M09-01.13 | Nếu đã hết hạn khiếu nại của xử lý (BR-M09-04, BR-M09-05), hệ thống phải từ chối khiếu nại. |
| FR-M09-01.14 | Nếu xử lý đã có một khiếu nại, đang chờ xét hoặc đã kết luận, hệ thống phải từ chối khiếu nại mới cho xử lý đó (BR-M09-06). |
| FR-M09-01.15 | Nếu người dùng khiếu nại một bình luận bị ẩn, một nhóm bị ẩn hoặc bị khóa, một thao tác kiểm duyệt cấp nhóm, việc giáng cấp Mod hoặc việc thu hồi vai trò Admin, hệ thống phải từ chối khiếu nại (BR-M09-02). |
| FR-M09-01.16 | Hệ thống phải không xóa khiếu nại đã lưu, kể cả khi tài khoản người khiếu nại bị xóa (BR-M09-22). |
| FR-M09-01.18 | Trong khi tài khoản BANNED, nếu người dùng gửi khiếu nại một xử lý khác lệnh ban đang hiệu lực, hệ thống phải từ chối khiếu nại (BR-M09-07). |
| FR-M09-01.20 | Khi tác giả khiếu nại một bài bị AI tự từ chối, hệ thống phải gộp bài và cảnh cáo AI ra cùng lần từ chối vào một khiếu nại (BR-M09-24). |
| FR-M09-01.21 | Nếu người dùng gửi khiếu nại riêng cho cảnh cáo AI ra cùng lần từ chối một bài, hệ thống phải từ chối khiếu nại riêng đó (BR-M09-24). |
| FR-M09-01.22 | Hệ thống phải không cho người khiếu nại rút hoặc sửa khiếu nại đã gửi (BR-M09-27). |
| FR-M09-01.23 | Nếu xử lý bị khiếu nại đã bị lật, hệ thống phải từ chối khiếu nại mới cho xử lý đó (BR-M09-29). |
| FR-M09-02.01 | Khi người khiếu nại mở khiếu nại của mình, hệ thống phải hiển thị xử lý bị khiếu nại, lời giải thích, bằng chứng đã gửi và trạng thái của khiếu nại. |
| FR-M09-02.02 | Khi khiếu nại của người dùng đã kết luận, hệ thống phải hiển thị kết luận Chấp nhận hoặc Từ chối cùng lý do kết luận cho người khiếu nại (BR-M09-27). |
| FR-M09-02.03 | Khi người khiếu nại mở nội dung bị xử lý từ khiếu nại của mình, hệ thống phải hiển thị nội dung đó ở chế độ chỉ đọc, kể cả khi nội dung đã xóa hoặc đã xóa hẳn (BR-M09-21). |
| FR-M09-02.04 | Hệ thống phải không hiển thị cho người khiếu nại danh tính người báo cáo, lý do người báo cáo chọn, mô tả và bằng chứng của báo cáo (BR-M09-21). |
| FR-M09-02.05 | Nếu người dùng mở khiếu nại của người khác, hệ thống phải từ chối. |
| FR-M09-03.04 | Hệ thống phải không hiển thị trong hàng chờ của một Mod các khiếu nại về xử lý do chính Mod đó ra (BR-M09-12). |
| FR-M09-03.05 | Hệ thống phải hiển thị cho Admin mọi khiếu nại đang Chờ xét, kể cả khiếu nại về xử lý do chính Admin đó ra (BR-M09-12). |
| FR-M09-03.06 | Hệ thống phải hiển thị khiếu nại về cảnh cáo do AI tự ra và về bài bị AI tự từ chối trong hàng chờ của mọi Mod, trừ khiếu nại do một Mod gửi (BR-M09-14). |
| FR-M09-03.07 | Nếu người không có vai trò Mod hoặc Admin mở hàng chờ khiếu nại, hệ thống phải từ chối. |
| FR-M09-03.08 | Hệ thống phải không hiển thị cho Mod các khiếu nại do một Mod gửi, kể cả khi người gửi đã mất vai trò Mod vì bị ban (BR-M09-12). |
| FR-M09-03.09 | Khi không còn Mod nào khác người ra xử lý, hệ thống phải chỉ hiển thị khiếu nại về xử lý đó cho Admin, không có bước chuyển, đánh dấu hay thông báo riêng (BR-M09-13). |
| FR-M09-04.03 | Nếu Mod chọn nhận xử lý một khiếu nại về xử lý do chính mình ra, hệ thống phải từ chối (BR-M09-12). |
| FR-M09-04.04 | Nếu người không có vai trò Mod hoặc Admin chọn nhận xử lý, hệ thống phải từ chối. |
| FR-M09-04.08 | Nếu Mod chọn nhận xử lý một khiếu nại do một Mod gửi, hệ thống phải từ chối (BR-M09-12). |
| FR-M09-06.06 | Nếu người không có vai trò Mod hoặc Admin mở chi tiết khiếu nại của người khác, hệ thống phải từ chối. |
| FR-M09-06.07 | Nếu Mod mở chi tiết khiếu nại về xử lý do chính mình ra, hệ thống phải từ chối (BR-M09-12). |
| FR-M09-06.08 | Nếu Mod mở chi tiết một khiếu nại do một Mod gửi, hệ thống phải từ chối (BR-M09-12). |
| FR-M09-07.06 | Nếu người kết luận khác người đang giữ khiếu nại, hệ thống phải từ chối kết luận (BR-M09-11). |
| FR-M09-07.07 | Nếu Mod kết luận khiếu nại về xử lý do chính mình ra, hệ thống phải từ chối (BR-M09-12). |
| FR-M09-07.09 | Hệ thống phải chỉ nhận kết luận khiếu nại từ Mod hoặc Admin, không để AI kết luận khiếu nại (BR-M09-12). |
| FR-M09-07.10 | Hệ thống phải cho Admin kết luận mọi khiếu nại, kể cả khiếu nại về xử lý do chính Admin đó ra (BR-M09-12). |
| FR-M09-07.12 | Nếu Mod kết luận một khiếu nại do một Mod gửi, hệ thống phải từ chối (BR-M09-12). |
| BR-M09-01 | Sự kiện |
| BR-M09-02 | Ràng buộc |
| BR-M09-03 | Ràng buộc |
| BR-M09-04 | Tính toán |
| BR-M09-05 | Suy diễn |
| BR-M09-06 | Ràng buộc |
| BR-M09-07 | Ràng buộc |
| BR-M09-08 | Sự kiện |
| BR-M09-09 | Ràng buộc |
| BR-M09-11 | Ràng buộc |
| BR-M09-12 | Ràng buộc |
| BR-M09-13 | Suy diễn |
| BR-M09-14 | Suy diễn |
| BR-M09-21 | Ràng buộc |
| BR-M09-22 | Sự kiện |
| BR-M09-24 | Sự kiện |
| BR-M09-27 | Ràng buộc |
| BR-M09-28 | Sự kiện |
| BR-M09-29 | Suy diễn |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Deadline đúng instant reject; dùng levelAfter lần warning không level current; ảnh 5MB được/5.1MB không.
- IMP-02: Co mb in ed AI chiếm cả 2 identity; cùng ban hai request chỉ một appeal; warning đã overturned không gửi.
- IMP-03: BANNED gửi ban hiện hành được, warning/post bị chặn; own DTO không chứa reporter gốc bất kể ảnh.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M09-001 | NOTE-M09-01; FR-M09-02.01/02; BR-M09-07; FR-M01-05.05/06 | Lối vào và phạm vi chỉ đọc hồ sơ ban đã gửi khi người gửi vẫn BANNED chưa rõ so với màn khóa M01. Đã viết BANNED gửi chính ban và kết quả Ban app+email; xem hồ sơ chuẩn dùng ACTIVE. Không thêm portal/lịch sử rộng hoặc gán một phản ứng từ chối mới cho phần nguồn còn thiếu. | SC-M09-002 / quyền xem khi BANNED | yes | open | - |

| GAP-SC-M09-004 | NOTE-M09-04; FR-M09-08.08/14/18; BR-M09-24/29; BR-M11-28 | Bài còn lần gỡ khác hiệu lực hoặc nhóm đã khóa/ẩn/mất điều kiện khi xét chưa có quy tắc phối hợp đầy đủ M09–M03–M11. Đường hợp lệ giữ đúng một lần xử lý, lớp xóa/Tự ẩn, lần gửi lại và cổng nhóm đang hoạt động/đủ quyền. Không tự ghi đè lần gỡ khác, phát công khai hoặc vượt khóa/ẩn; các tổ hợp chồng này chưa thể nhận đã khép. | SC-M09-005, SC-M09-006 / xử lý chồng nhau | yes | open | - |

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--ai-rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--ai-rejected--desktop.dc.html) | `f3a602d36c8f0d109e4822874952448fc037b59c2e03ff9f98245b8ab67ae1ec` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--banned--desktop.dc.html) | `d121ce0cccd03f11be59f343286417f50acea6942fed19766161fd6af22dd216` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop--dark.dc.html) | `1f347a6c32ce3752b2b3394cb669b890afcdb70949fba4bb59a5b5db600ff9bc` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop.dc.html) | `3030e062127a26e0d1bb07767052f7247e982ae11f457111c0387c40f74506d5` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--forbidden--desktop.dc.html) | `ac4868a184f2672a3d00aefb4799c1f8cc82356c818e796af30da6d05b9b6e75` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--post--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--post--desktop.dc.html) | `295cae28296731c8c3ab8d351db722a370e7beb537f98d473234ae1f2024ff49` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--submitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--submitted--desktop.dc.html) | `b3ec053ff469cd82ca8fa6b90d26cb15befd551f4b26bc5dd86c3cceeee7b3e7` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--validation--desktop.dc.html) | `4f49ddce07d45d4defcfbd2cfc4e7ea5654c16c4a023ef880605ca7a47e9bbfe` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-02--accepted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--accepted--desktop.dc.html) | `5c3e3175b371bd9c4ecd697fb0f3d13fb817657ae10091d12f7d6f887dc48caf` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop--dark.dc.html) | `f65e917f4ed6e1d6f3c5779affb177ada32e53f54bbd9f8c4dc49b75d1513707` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop.dc.html) | `1546b43b2bd12daa8be1541474c613db6f5065c94eef6601c0dfb1c7dbd4f42d` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--empty--desktop.dc.html) | `480e821d1cef04329ba48018e00b2c31c500d097ea0cb38665ba520590df6193` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--loading--desktop.dc.html) | `a778d58d9d7bb4ade9449e4c5f280ce198a0356226bee5a4e7e05eeb6459c40f` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--pending--desktop.dc.html) | `68607ea6c2c1b02ade23a9a6cbaf088020f13c90131cd466474683fc1b81132c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M09-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--rejected--desktop.dc.html) | `a544e0dba26dd1cd715574dd0d4adaff89a84e0a6d17883310891f3ae93825d1` |
| [docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-expired--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-expired--desktop.dc.html) | `a851d23075678ea68675bfb67ed43df6f38e94e8aedd26b056a4b92a15c7a5b1` |
| [docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-pending--desktop.dc.html) | `2959f9f387484d899f89426783ebaa0a1cc85fce9072e7b760aa5c62cbff91b6` |
| [docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--appeal-rejected--desktop.dc.html) | `28dd07ccdbec7d3fc911fb7c05a4cc0ffd0804e4879013a18ba4c8553d645f06` |
| [docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--default--desktop--dark.dc.html) | `5e1101a43f826510f110eb72287a125fe7cb6fc9941a5c0b8e3d990599320e76` |
| [docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-SHARED-05--default--desktop.dc.html) | `c1abfbf039f473ffbf0c0c3eede1273c028d5a00232d46d9f643c16eb6a676ec` |

### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
