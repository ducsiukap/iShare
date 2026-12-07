# Xử lý báo cáo đối với nhóm — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Toàn hành trình hàng chờ→điều tra→claim→biện pháp→kết luận. Mapping inventory không chứng nhận mọi E đã phủ; cần audit source hiện hành.

Boundary cụ thể: `ModReportCasePage`; route và trạng thái theo handoff, kiểm quyền lại ở server.

FR giữ trạng thái đã chốt; US/SC giữ trạng thái chờ duyệt/đang soạn theo header nguồn bên dưới. ARCH v 0.11, ADR-001/003 và PLAN-002 quyết định ownership. Signatures/DTO/mutators/index bổ sung là thiết kế cần implement, không khẳng định entity skeleton đã có service.

### Metadata M08

```text
---
module: M08
ten_module: Moderation
ma_tai_lieu: FR-M08
phien_ban: 1.7
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M08 Moderation

| Mã tài liệu | FR-M08 |
|---|---|
| Dự án | iShare |
| Module | M08 — Moderation |
| Trạng thái | Đã chốt |
| Phiên bản | 1.7 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bước làm thì để d
# Phân tích use case — M08 Moderation

[Vietnamese Doc] — Theo skill use-case-analysis v2.3; giữ thuật ngữ cần thiết, mô tả nghiệp vụ bằng tiếng Việt.

Tài liệu phân tích hai tầng cho M08: **6 UC chính, 17 UC con**, 22 ánh xạ chính–con, hợp đồng/luồng, xử lý tự động, quan hệ UML, truy vết và một sơ đồ chi tiết cho từng UC chính. Chỉ phân tích M08; 
# Kịch bản nghiệp vụ — M08 Moderation

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

**Phạm vi:** 6 UC chính + 17 UC con, 22 mapping; 16 hành trình actor hoàn tất với iShare. Giữ 25 quan hệ US (19 include, 6 extend), hai extension point và 7 SVG nguồn; không suy số BF từ số oval. Có 15 UC sở hữu scenario (UC015 có hai mục tiêu Ẩ
```

Hợp đồng nền bắt buộc: [CONTRACTS.md](../CONTRACTS.md). Đọc cùng tài liệu này khi gen để thống nhất API, lock, audit và side effects.

## 2. Phân tích control → operation → kết quả

| Control / giá trị | Vai trò | State có kiểu / event / owner / đầu ra |
|---|---|---|
| queue and target | out | Case Page/Case Detail View.targetType=GROUP; identity, evidence, history, holder và app li ed M ea su res. |
| claim / commands | sub | Nhận riêng, biện pháp độc lập có hiệu lực ngay; không đợi Submit all. Chỉ co mm an ds đúng GROUP. |
| reason / targetUserId / conclusion | in | string reason; targetUserId bound case/reporter; conclusionunion. Không tin client chọn user bất kỳ. |
| outcome | out | committed outcome/status/projection;409BAN_REQUIRED phải refetch và giữ case OPEN, không coi write failed. |

### SC-M08-002 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai mở hàng chờ báo cáo. | actor=MOD-MAI; bộ K81/K82/K83 | M2 | FR-M08-02.01 |
| M2 | SYSTEM | Hệ thống kiểm vai trò/phạm vi đọc; trả mọi vụ Mở được phép, ưu tiên giảm dần và hòa theo mở trước, đánh dấu người giữ/yêu cầu ban. Không giới hạn thời gian phải xử lý vụ. | K81=16 mở 08:00; K82=16 mở 08:05; K83=9 mở 07:00→K81, K82, K83; K82 do Mod khác giữ; K83 yêu cầu ban | M3 | FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46 |
| M3 | ACT-008 | Mai chọn K81 để điều tra. | Mở đúng vụ P81, chỉ đọc; chưa nhận xử lý | M4 | FR-M08-04.01, BR-M08-11 |
| M4 | SYSTEM | Hệ thống kiểm lại phạm vi và trả từng báo cáo, reporter/lý do/mô tả/ảnh, nội dung đúng vụ, lịch sử vụ đã đóng/kết luận, mức cảnh cáo và chỉ số tập trung. Hiện danh tính thật cho staff nếu bài ẩn danh/tác giả vô hiệu hóa; mục AI hiện Hệ thống (AI) và nhóm AI. Không cấp quyền duyệt nội dung lưu giữ ngoài ngữ cảnh; chỉ xem khi chưa giữ không gia hạn quyền giữ của người khác. | Lan: 6 báo cáo bị bác về chính P81 / 10 báo cáo đã xử lý của Lan trong 90×24 h=0.6; mốc đúng T−90×24 h bị loại; reporter khác 2/10=0.2. Bình LIGHT, hạn 12/11 10:00+07 | END:SUCCESS | FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm lại phạm vi và trả từng báo cáo, reporter/lý do/mô tả/ảnh, nội dung đúng vụ, lịch sử vụ đã đóng/kết luận, mức cảnh cáo và chỉ số tập trung. Hiện danh tính thật cho staff nếu bài ẩn danh/tác giả vô hiệu hóa; mục AI hiện Hệ thống (AI) và nhóm AI. Không cấp quyền duyệt nội dung lưu giữ ngoài ngữ cảnh; chỉ xem khi chưa giữ không gia hạn quyền giữ của người khác. Dữ liệu kết quả theo bước: Lan: 6 báo cáo bị bác về chính P81 / 10 báo cáo đã xử lý của Lan trong 90×24 h=0.6; mốc đúng T−90×24 h bị loại; reporter khác 2/10=0.2. Bình LIGHT, hạn 12/11 10:00+07 |
| E1.1 | SUCCESS | Hệ thống kiểm vụ/lịch sử/khiếu nại liên quan rồi trả bản lưu của đúng nội dung và báo cáo cho Mai đủ quyền; vẫn giữ riêng tư với người bị báo cáo. Không mở tìm kiếm/duyệt toàn bộ nội dung lưu giữ hoặc Nháp/Bị từ chối của người khác. Dữ liệu kết quả theo bước: P81 đã xóa vĩnh viễn; bản lưu liên quan K81; không đổi trạng thái xóa hoặc biến thành nội dung công khai |
| E3.1 | REJECTED | Hệ thống không trả bản lưu ngoài ngữ cảnh được phép; không coi vai trò staff là quyền duyệt tùy ý. Dữ liệu kết quả theo bước: target=P99 không liên quan K81 |
| E4.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-MAI |
| E5.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-HOA |
| E6.4 | SUCCESS | Hệ thống kiểm lại phạm vi và trả từng báo cáo, reporter/lý do/mô tả/ảnh, nội dung đúng vụ, lịch sử vụ đã đóng/kết luận, mức cảnh cáo và chỉ số tập trung. Hiện danh tính thật cho staff nếu bài ẩn danh/tác giả vô hiệu hóa; mục AI hiện Hệ thống (AI) và nhóm AI. Không cấp quyền duyệt nội dung lưu giữ ngoài ngữ cảnh; chỉ xem khi chưa giữ không gia hạn quyền giữ của người khác. Dữ liệu kết quả theo bước: Lan: 6 báo cáo bị bác về chính P81 / 10 báo cáo đã xử lý của Lan trong 90×24 h=0.6; mốc đúng T−90×24 h bị loại; reporter khác 2/10=0.2. Bình LIGHT, hạn 12/11 10:00+07 |
| E7.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E8.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E9.4 | SUCCESS | Hệ thống kiểm lại phạm vi và trả từng báo cáo, reporter/lý do/mô tả/ảnh, nội dung đúng vụ, lịch sử vụ đã đóng/kết luận, mức cảnh cáo và chỉ số tập trung. Hiện danh tính thật cho staff nếu bài ẩn danh/tác giả vô hiệu hóa; mục AI hiện Hệ thống (AI) và nhóm AI. Không cấp quyền duyệt nội dung lưu giữ ngoài ngữ cảnh; chỉ xem khi chưa giữ không gia hạn quyền giữ của người khác. Dữ liệu kết quả theo bước: Lan: 6 báo cáo bị bác về chính P81 / 10 báo cáo đã xử lý của Lan trong 90×24 h=0.6; mốc đúng T−90×24 h bị loại; reporter khác 2/10=0.2. Hoa LIGHT, hạn 12/11 10:00+07 |
| E10.2 | REJECTED | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. Dữ liệu kết quả theo bước: Không trả dữ liệu tố cáo/không áp biện pháp |

### SC-M08-003 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn Nhận xử lý cho K81. | K81: vụ Mở về P81 của Bình/U-BINH (USER, khác người xử lý), 3 báo cáo Mở của Lan, Chi và Hệ thống (AI); ưu tiên 10+2×3=16; không có người giữ. Mai/MOD-MAI là Mod hệ thống. P81 còn thấy hoặc có bản lưu đúng ngữ cảnh vụ; không phải Nháp/Bị từ chối. | M2 | FR-M08-03.01 |
| M2 | SYSTEM | Hệ thống kiểm staff, phạm vi target, vụ còn Mở/chưa ai giữ rồi gắn duy nhất Mai làm người giữ và trả kết quả đã nhận. Bắt đầu mốc hoạt động; không đóng vụ, không ghi log nhận. Mục tiêu độc lập này là nhận quyền, việc giải quyết toàn vụ ở SC004. | holder(K81)=MOD-MAI; activity=T; tự nhả sau 30 phút không thao tác hợp lệ; K81 vẫn Mở | END:SUCCESS | FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm staff, phạm vi target, vụ còn Mở/chưa ai giữ rồi gắn duy nhất Mai làm người giữ và trả kết quả đã nhận. Bắt đầu mốc hoạt động; không đóng vụ, không ghi log nhận. Mục tiêu độc lập này là nhận quyền, việc giải quyết toàn vụ ở SC004. Dữ liệu kết quả theo bước: holder(K81)=MOD-MAI; activity=T; tự nhả sau 30 phút không thao tác hợp lệ; K81 vẫn Mở |
| E1.1 | REJECTED | Hệ thống từ chối nhận chồng; giữ người đang giữ và không cấp quyền xử lý cho Mai. Dữ liệu kết quả theo bước: K81 holder=MOD-HOA |
| E2.1 | REJECTED | Hệ thống từ chối nhận vụ đã đóng; không mở lại vụ. Dữ liệu kết quả theo bước: K81 Đã xử lý |
| E3.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-MAI |
| E4.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-HOA |
| E5.2 | SUCCESS | Hệ thống kiểm staff, phạm vi target, vụ còn Mở/chưa ai giữ rồi gắn duy nhất An làm người giữ và trả kết quả đã nhận. Bắt đầu mốc hoạt động; không đóng vụ, không ghi log nhận. Mục tiêu độc lập này là nhận quyền, việc giải quyết toàn vụ ở SC004. Dữ liệu kết quả theo bước: holder(K81)=ADM-AN; activity=T; tự nhả sau 30 phút không thao tác hợp lệ; K81 vẫn Mở |
| E6.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E7.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E8.2 | SUCCESS | Hệ thống kiểm staff, phạm vi target, vụ còn Mở/chưa ai giữ rồi gắn duy nhất An làm người giữ và trả kết quả đã nhận. Bắt đầu mốc hoạt động; không đóng vụ, không ghi log nhận. Mục tiêu độc lập này là nhận quyền, việc giải quyết toàn vụ ở SC004. Dữ liệu kết quả theo bước: holder(K81)=ADM-AN; activity=T; tự nhả sau 30 phút không thao tác hợp lệ; K81 vẫn Mở |
| E9.2 | REJECTED | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. Dữ liệu kết quả theo bước: Không trả dữ liệu tố cáo/không áp biện pháp |

### SC-M08-004 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn K81 từ hàng chờ để giải quyết. | K81: vụ Mở về P81 của Bình/U-BINH (USER, khác người xử lý), 3 báo cáo Mở của Lan, Chi và Hệ thống (AI); ưu tiên 10+2×3=16; không có người giữ. Mai/MOD-MAI là Mod hệ thống. P81 còn thấy hoặc có bản lưu đúng ngữ cảnh vụ; không phải Nháp/Bị từ chối. | M2 | FR-M08-02.01, FR-M08-03.01 |
| M2 | SYSTEM | Hệ thống kiểm vai trò/phạm vi đọc và khả năng nhận; dùng hàng chờ ưu tiên giảm dần (max trọng số + 2×số báo cáo), hòa theo vụ mở trước, trả K81 Mở, chưa có người giữ và cho Mai chọn nhận. Vụ tự nhắm mình/Mod theo quyền bị loại trước khi xem/nhận. | K81 ưu tiên 16 về Bình USER; Mai khác Bình; chưa giữ | M3 | BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| M3 | ACT-008 | Mai chọn Nhận xử lý và mở K81 để điều tra. | Yêu cầu nắm quyền K81 hiện Mở/chưa giữ | M4 | FR-M08-03.01, FR-M08-04.01 |
| M4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn Mai là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. | K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình | M5 | FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| M5 | ACT-008 | Mai đánh giá không đủ căn cứ, chọn Bác bỏ và nhập lý do để kết luận vụ. | K81 chưa áp biện pháp; lý do=Không đủ căn cứ vi phạm | M6 | FR-M08-05.01, FR-M08-05.03, BR-M08-10 |
| M6 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. | K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor Mai; thời điểm T | END:SUCCESS | FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

| step | result | condition |
| --- | --- | --- |
| M6 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor Mai; thời điểm T |
| E2.1 | REJECTED | Hệ thống từ chối cấp quyền; không cho tác động hoặc kết luận thay người giữ. Dữ liệu kết quả theo bước: K81 holder=MOD-HOA |
| E3.1 | REJECTED | Hệ thống từ chối nhận/giải quyết lại vụ đã đóng. Dữ liệu kết quả theo bước: K81 Đã xử lý |
| E5.1 | REJECTED | Hệ thống từ chối kết luận lần hai; giữ kết quả đã lưu, không phát lại sự kiện thành công mới. Dữ liệu kết quả theo bước: K81 Đã xử lý |
| E7.8 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên C81; actor Mai; thời điểm T |
| E11.8 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên G81; actor Mai; thời điểm T |
| E12.8 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên G81; actor Mai; thời điểm T |
| E14.10 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên C81; actor Mai; thời điểm T |
| E15.2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=các biện pháp đã có, đúng target; actor Mai; thời điểm T |
| E16.8 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên C81; actor Mai; thời điểm T |
| E17.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-MAI |
| E18.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-HOA |
| E19.1 | REJECTED | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. Dữ liệu kết quả theo bước: K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên |
| E26.4 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp hợp lệ đã có; actor Mai; thời điểm T |
| E27.10 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=G81 Bị khóa; Owner có cảnh cáo riêng; actor Mai; thời điểm T |
| E29.6 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T |
| E30.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E31.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E32.6 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Hoa hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T |
| E33.2 | REJECTED | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. Dữ liệu kết quả theo bước: Không trả dữ liệu tố cáo/không áp biện pháp |

### SC-M08-005 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn Bác bỏ, nhập lý do và gửi kết luận K81. | K81 Mở; holder Mai; Không đủ căn cứ vi phạm; chưa áp biện pháp | M2 | FR-M08-05.01, FR-M08-05.03 |
| M2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. | K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor Mai; thời điểm T | END:SUCCESS | FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor Mai; thời điểm T |
| E2.1 | REJECTED | Hệ thống từ chối kết luận lần hai; giữ kết quả đã lưu, không phát lại sự kiện thành công mới. Dữ liệu kết quả theo bước: K81 Đã xử lý |
| E3.2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=P81 đã Bị ẩn, đường khiếu nại cho bài; actor Mai; thời điểm T |
| E4.2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=C81 đã Bị ẩn, không đường khiếu nại cho comment; actor Mai; thời điểm T |
| E5.2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=G81 đã Bị ẩn hoặc Bị khóa, Owner Bình nhận chi tiết, không đường khiếu nại cho nhóm; actor Mai; thời điểm T |
| E6.2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=Bình đã cảnh cáo hoặc ban, có đường khiếu nại cho chế tài; actor Mai; thời điểm T |
| E7.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-MAI |
| E8.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-HOA |
| E9.1 | REJECTED | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. Dữ liệu kết quả theo bước: K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên |
| E11.2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T |
| E12.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E13.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E14.2 | SUCCESS | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Hoa hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. Dữ liệu kết quả theo bước: K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T |
| E15.2 | REJECTED | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. Dữ liệu kết quả theo bước: Không trả dữ liệu tố cáo/không áp biện pháp |

### SC-M08-008 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn cảnh cáo Bình trong K81 và nhập lý do. | target=U-BINH USER; 2/LIGHT; reason=Quấy rối | M2 | FR-M08-10.01 |
| M2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. | Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email | END:SUCCESS | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E1.1 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 0→1, mức mới LIGHT, hạn=T+7×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E2.1 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 1→2, mức mới LIGHT, hạn=T+7×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E3.1 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 3→4, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E4.1 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 4→5, mức mới HEAVY, hạn=T+15×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E5.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Lan: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E6.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình (người bị báo cáo hoặc Owner): số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E7.1 | REJECTED | Hệ thống từ chối cảnh cáo Mod; chỉ Admin được quyết đúng quyền, không tăng số lần. Dữ liệu kết quả theo bước: actor Mai MODERATOR; target MOD-HOA |
| E8.1 | REJECTED | Hệ thống từ chối cảnh cáo Admin với mọi người thao tác. Dữ liệu kết quả theo bước: target U-ADMIN |
| E9.3 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Bình; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở |
| E10.1 | REJECTED | Hệ thống từ chối cảnh cáo mới, giữ số lần hiện hành và đánh dấu yêu cầu ban; không có ban khi con người chưa quyết. Dữ liệu kết quả theo bước: Bình 5 hoặc 6/HEAVY; K81 vẫn Mở; quyền Ban là quyết định riêng |
| E11.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-MAI |
| E12.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-HOA |
| E13.1 | REJECTED | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. Dữ liệu kết quả theo bước: K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên |
| E15.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do An ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=An; K81 Mở; cảnh cáo chỉ app, không email |
| E16.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E17.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E18.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, actor An là Admin, target Hoa là Mod khác An và không phải Admin và chưa HEAVY; ghi cảnh cáo do An ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Hoa: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=An; K81 Mở; cảnh cáo chỉ app, không email |
| E19.2 | REJECTED | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. Dữ liệu kết quả theo bước: Không trả dữ liệu tố cáo/không áp biện pháp |
| E20.2 | REJECTED | Hệ thống từ chối chế tài Admin; không tăng cảnh cáo/tạo ban hoặc thu hồi role. Dữ liệu kết quả theo bước: Admin miễn cảnh cáo/ban |

### SC-M08-010 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn Ban Bình trong K81, nhập lý do vi phạm. | command=Ban; target=U-BINH; reason=Tái phạm đã xác định; số ban trước 0 | M2 | FR-M08-14.01 |
| M2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. | Bình; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở | END:SUCCESS | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Bình; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở |
| E1.1 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Bình; lệnh=Ban; số ban trước tính được=1; thời hạn=90×24 h; bắt đầu T; account→BANNED; K81 Mở |
| E2.1 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Bình; lệnh=Ban; số ban trước tính được=2; thời hạn=vĩnh viễn; bắt đầu T; account→BANNED; K81 Mở |
| E3.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Áp Ban vĩnh viễn thủ công, bỏ leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Bình; lệnh=Ban vĩnh viễn; số ban trước tính được=0; thời hạn=vĩnh viễn; bắt đầu T; account→BANNED; K81 Mở |
| E4.1 | REJECTED | Hệ thống từ chối ban Mod bởi Mod; không ghi ban hoặc thu hồi vai trò. Dữ liệu kết quả theo bước: actor Mai MODERATOR, target MOD-HOA |
| E5.1 | REJECTED | Hệ thống từ chối ban Admin, kể cả lệnh Ban vĩnh viễn. Dữ liệu kết quả theo bước: target U-ADMIN |
| E6.5 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Áp Ban vĩnh viễn thủ công, bỏ leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Bình; lệnh=Ban vĩnh viễn; số ban trước tính được=1; thời hạn=vĩnh viễn; bắt đầu T; account→BANNED; K81 Mở |
| E7.1 | REJECTED | Hệ thống từ chối tạo ban thứ hai; giữ ban hiện tại và tài khoản BANNED. Dữ liệu kết quả theo bước: B80 Đang hiệu lực; không có quyết định gỡ |
| E8.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-MAI |
| E9.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-HOA |
| E10.1 | REJECTED | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. Dữ liệu kết quả theo bước: K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên |
| E12.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. M11 đồng thời chuyển ngay Owner từ Bình sang Group Mod Thảo có thâm niên dài nhất, giữ Bình làm Member và phát sự kiện app cho Owner mới; không tự kết luận K81. Dữ liệu kết quả theo bước: Bình (Owner); lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở; Owner G81 Bình→Thảo; Bình BANNED/Member; K81 Mở, phần kết luận khi Owner đổi còn GAP006 |
| E13.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Bình; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở |
| E14.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E15.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E16.2 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Hoa; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở; Hoa MODERATOR→USER ngay, không khôi phục role khi gỡ/hết hạn |
| E17.2 | REJECTED | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. Dữ liệu kết quả theo bước: Không trả dữ liệu tố cáo/không áp biện pháp |
| E18.2 | REJECTED | Hệ thống từ chối chế tài Admin; không tăng cảnh cáo/tạo ban hoặc thu hồi role. Dữ liệu kết quả theo bước: Admin miễn cảnh cáo/ban |

### SC-M08-013 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn Ẩn nhóm G81 trong K81. | G81 Bình thường; lý do=Nội dung người lớn đã xác định | M2 | FR-M08-18.01 |
| M2 | SYSTEM | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị ẩn, ẩn nhóm và toàn bộ nội dung với mọi người kể cả Owner/thành viên, giữ dữ liệu và không có bỏ ẩn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. | G81 Bình thường→Bị ẩn; K81 Mở do Mai giữ; Owner Bình USER, Mai khác Owner | END:SUCCESS | FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị ẩn, ẩn nhóm và toàn bộ nội dung với mọi người kể cả Owner/thành viên, giữ dữ liệu và không có bỏ ẩn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. Dữ liệu kết quả theo bước: G81 Bình thường→Bị ẩn; K81 Mở do Mai giữ; Owner Bình USER, Mai khác Owner |
| E1.1 | SUCCESS | Hệ thống kiểm quyền giữ K81/vụ sau và trạng thái, cho Ẩn G81 đang Bị khóa; chuyển Bị ẩn, ẩn mọi nội dung với mọi người kể cả Owner/thành viên, giữ dữ liệu/log và trả đã ẩn. Không có bỏ ẩn, không đóng vụ hoặc tự phạt Owner. Dữ liệu kết quả theo bước: G81 Bị khóa→Bị ẩn; K81 là vụ sau, Mở do Mai giữ |
| E2.1 | REJECTED | Hệ thống từ chối ẩn lại hoặc khóa nhóm Bị ẩn; giữ trạng thái Bị ẩn, không cung cấp bỏ ẩn. Dữ liệu kết quả theo bước: G81 Bị ẩn |
| E3.1 | REJECTED | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. Dữ liệu kết quả theo bước: K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên |
| E5.2 | SUCCESS | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị ẩn, ẩn nhóm và toàn bộ nội dung với mọi người kể cả Owner/thành viên, giữ dữ liệu và không có bỏ ẩn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. Dữ liệu kết quả theo bước: G81 Bình thường→Bị ẩn; K81 Mở do An giữ; Owner Bình USER, An khác Owner |
| E6.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E7.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |

### SC-M08-014 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn Khóa nhóm G81 trong K81. | G81 Bình thường; reason=Vi phạm đã xác định | M2 | FR-M08-18.04 |
| M2 | SYSTEM | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị khóa; vẫn đọc theo Public/Private và giữ bookmark/báo cáo, chặn đầy đủ thao tác tại D-LOCK với mọi người kể cả Owner/Group Mod. Member/Group Mod vẫn tự rời, Owner không tự rời; hệ thống vẫn tự chuyển Owner khi mất quyền ngoài ý muốn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. | G81 Bình thường→Bị khóa; K81 Mở do Mai giữ; Owner Bình USER, Mai khác Owner | END:SUCCESS | FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị khóa; vẫn đọc theo Public/Private và giữ bookmark/báo cáo, chặn đầy đủ thao tác tại D-LOCK với mọi người kể cả Owner/Group Mod. Member/Group Mod vẫn tự rời, Owner không tự rời; hệ thống vẫn tự chuyển Owner khi mất quyền ngoài ý muốn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. Dữ liệu kết quả theo bước: G81 Bình thường→Bị khóa; K81 Mở do Mai giữ; Owner Bình USER, Mai khác Owner |
| E1.1 | REJECTED | Hệ thống từ chối ẩn lại hoặc khóa nhóm Bị ẩn; giữ trạng thái Bị ẩn, không cung cấp bỏ ẩn. Dữ liệu kết quả theo bước: G81 Bị ẩn |
| E2.1 | REJECTED | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. Dữ liệu kết quả theo bước: K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên |
| E4.2 | SUCCESS | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị khóa; vẫn đọc theo Public/Private và giữ bookmark/báo cáo, chặn đầy đủ thao tác tại D-LOCK với mọi người kể cả Owner/Group Mod. Member/Group Mod vẫn tự rời, Owner không tự rời; hệ thống vẫn tự chuyển Owner khi mất quyền ngoài ý muốn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. Dữ liệu kết quả theo bước: G81 Bình thường→Bị khóa; K81 Mở do An giữ; Owner Bình USER, An khác Owner |
| E5.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E6.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ModReportCasePage {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -reason String
        -evidences List~File~
        -selectedTargetId Long nullable
        -fieldErrors Map~String_String~
        -view CaseCommandOutcome nullable
        +queue(input) Promise~CasePage~
        +detail(input) Promise~CaseDetailView~
        +claim(input) Promise~CaseDetailView~
        +measure(input) Promise~CaseCommandOutcome~
        +conclude(input) Promise~CaseConclusionReceipt~
      }
    }
    namespace API {
      class AdministrationApi {
        +queue(input) Promise~CasePage~
        +detail(input) Promise~CaseDetailView~
        +claim(input) Promise~CaseDetailView~
        +measure(input) Promise~CaseCommandOutcome~
        +conclude(input) Promise~CaseConclusionReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class CaseCommandOutcome {
        +caseId Long
        +status ReportStatus
        +holderId Long nullable
        +banRequested boolean
        +appliedMeasures List~MeasureView~
        +reason DomainReason nullable
      }
    }
    ModReportCasePage --> AdministrationApi
    AdministrationApi --> SharedApi
    ModReportCasePage --> CaseCommandOutcome
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M08-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop--dark.dc.html): đã đọc control/label: “M”, “Hàng chờ báo cáo”, “Đối tượng”, “Nguồn”.
- [SCR-M08-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ báo cáo”, “Đối tượng”, “Nguồn”.
- [SCR-M08-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--empty--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ báo cáo”, “Đối tượng”, “Nguồn”, “Không còn vụ nào đang mở”.
- [SCR-M08-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--flagged--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ báo cáo”, “Đối tượng”, “Nguồn”.
- [SCR-M08-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--loading--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ báo cáo”, “Đối tượng”, “Nguồn”.
- [SCR-M08-03--ban-active--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-active--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--ban-required--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-required--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--concluded--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--concluded--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Kết luận”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”, “Lịch sử báo cáo”, “Tác giả”, “Chỉ số báo cáo sai (90 ngày)”.
- [SCR-M08-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop--dark.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--deleted--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Giữ nội dung”, “Ẩn nội dung”, “Cảnh cáo tác giả”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”, “Lịch sử báo cáo”.
- [SCR-M08-03--flagged-comment--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged-comment--desktop.dc.html): đã đọc control/label: “M”, “Vụ K82 · Bình luận C82”, “Biện pháp”, “Giữ nội dung”, “Ẩn nội dung”, “Cảnh cáo tác giả”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Các báo cáo”, “Lịch sử báo cáo”, “Tác giả”.
- [SCR-M08-03--held-by-other--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--held-by-other--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Nhận xử lý”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”, “Lịch sử báo cáo”, “Tác giả”, “Chỉ số báo cáo sai (90 ngày)”.
- [SCR-M08-03--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--pending--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Nhận xử lý”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”, “Lịch sử báo cáo”, “Tác giả”, “Chỉ số báo cáo sai (90 ngày)”.
- [SCR-M08-03--released--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--released--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Nhận xử lý”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”, “Lịch sử báo cáo”, “Tác giả”, “Chỉ số báo cáo sai (90 ngày)”.
- [SCR-M08-03--target-admin--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-admin--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--target-anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-anonymous--desktop.dc.html): đã đọc control/label: “M”, “Vụ K86 · Bài P86 (ẩn danh)”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--target-comment--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-comment--desktop.dc.html): đã đọc control/label: “M”, “Vụ K82 · Bình luận C82”, “Biện pháp”, “Ẩn bình luận”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Các báo cáo”, “Lịch sử báo cáo”.
- [SCR-M08-03--target-group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group--desktop.dc.html): đã đọc control/label: “M”, “Vụ K79 · Nhóm “CLB Giải trí 12A””, “Biện pháp”, “Ẩn nhóm”, “Khóa nhóm”, “Cảnh cáo Owner”, “Ban Owner”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “CLB Giải trí 12A”.
- [SCR-M08-03--target-group-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group-locked--desktop.dc.html): đã đọc control/label: “M”, “Vụ K79 · Nhóm “CLB Giải trí 12A””, “Biện pháp”, “Ẩn nhóm”, “Cảnh cáo Owner”, “Ban Owner”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “CLB Giải trí 12A”, “Các báo cáo”.
- [SCR-M08-03--target-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-mod--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-03--target-user--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-user--desktop.dc.html): đã đọc control/label: “M”, “Vụ K83 · Tài khoản @t rolling_99”, “Biện pháp”, “Cảnh cáo”, “Ban”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Các báo cáo”, “Lịch sử báo cáo”, “Người dùng”, “Chỉ số báo cáo sai (90 ngày)”.
- [SCR-M08-04--conclude--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--conclude--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop--dark.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--validation--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.
- [SCR-M08-04--warn--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--warn--desktop.dc.html): đã đọc control/label: “M”, “Vụ K81 · Bài P81”, “Biện pháp”, “Ẩn bài”, “Cảnh cáo tác giả”, “Ban tác giả”, “Cảnh cáo người báo cáo ác ý”, “Kết luận: Có xử lý”, “Kết luận: Bác bỏ”, “Đối tượng”, “Ai giải hộ mình bài này với, mai nộp rồi”, “Các báo cáo”.

## 4. Server: declaring owner, implementation và entity

Boundary là `ModReportControllerAndModerationWorkflowController`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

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
        +reportCase ReportCase nullable
        +warning Warning nullable
        +ban Ban nullable
      }
    }
    namespace Entry {
      class ModReportControllerAndModerationWorkflowController {
        +execute(principal,input) CaseCommandOutcome
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) CaseCommandOutcome
      }
      class CaseResolutionService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, reportCase ReportCase) ReportCase
        +reportCaseRepositoryFindForUpdateStep(context FlowContext, caseId Long) ReportCase
        +reportCaseClaimStep(context FlowContext, actor UserRef, now Instant) void
        +reportCaseConcludeStep(context FlowContext, conclusion ReportConclusion, reason String, actor UserRef, now Instant) void
        +reportCaseRepositorySaveStep(context FlowContext, reportCase ReportCase) ReportCase
      }
      class ReportQueueService {
        <<interface>>
        +queue(actor ActorContext, page PageInput) CasePage
        +detail(actor ActorContext, caseId Long) CaseDetailView
      }
      class SanctionService {
        <<interface>>
        +warnOrRequestBan(context HeldCaseContext, targetUserId Long, reason String) CommittedSanctionOutcome
        +ban(context HeldCaseContext, input BanInput) BanOutcome
      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) CaseCommandOutcome
      }
      class CaseResolutionServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, reportCase ReportCase) ReportCase
        +reportCaseRepositoryFindForUpdateStep(context FlowContext, caseId Long) ReportCase
        +reportCaseClaimStep(context FlowContext, actor UserRef, now Instant) void
        +reportCaseConcludeStep(context FlowContext, conclusion ReportConclusion, reason String, actor UserRef, now Instant) void
        +reportCaseRepositorySaveStep(context FlowContext, reportCase ReportCase) ReportCase
      }
      class ReportQueueServiceImpl {
        +queue(actor ActorContext, page PageInput) CasePage
        +detail(actor ActorContext, caseId Long) CaseDetailView
      }
      class SanctionServiceImpl {
        +warnOrRequestBan(context HeldCaseContext, targetUserId Long, reason String) CommittedSanctionOutcome
        +ban(context HeldCaseContext, input BanInput) BanOutcome
      }
    }
    namespace Repository {
      class ReportCaseRepository {
        +findForUpdate(caseId Long) ReportCase
        +save(reportCase ReportCase) ReportCase
      }
    }
    namespace Entities {
      class ReportCase {
        -Long id
        -ReportTargetType targetType
        -ReportStatus status
        -Instant openedAt
        -boolean isBanRequest
        -Instant lastHolderActionAt
        -ReportConclusion conclusion
        -String conclusionReason
        -Instant concludedAt
        -Post post
        -Comment comment
        -User reportedUser
        -Group group
        -User holder
        -User concludedBy
        -List~Report~ reports
        -List~Warning~ warningsByReportCase
        -List~Ban~ bansByReportCase
        -Appeal appealByReportCase
        +ReportCase(ReportTargetType targetType, ReportStatus status, Instant openedAt, boolean isBanRequest, Instant lastHolderActionAt, ReportConclusion conclusion, String conclusionReason, Instant concludedAt, Post post, Comment comment, User reportedUser, Group group, User holder, User concludedBy)
        +claim(actor UserRef, now Instant) void
        +conclude(conclusion ReportConclusion, reason String, actor UserRef, now Instant) void
      }
      class Warning {
        -Long id
        -String reason
        -Instant issuedAt
        -boolean isIssuedByAi
        -WarningStatus status
        -WarningLevel levelAfter
        -ReportCase reportCase
        -User warnedUser
        -User issuedBy
        -Post post
        -Comment comment
        -Notification notificationByWarning
        -Appeal appealByWarning
        +Warning(String reason, Instant issuedAt, boolean isIssuedByAi, WarningStatus status, WarningLevel levelAfter, ReportCase reportCase, User warnedUser, User issuedBy, Post post, Comment comment)
      }
      class Ban {
        -Long id
        -BanKind kind
        -Integer duration
        -Instant startedAt
        -String reason
        -BanStatus status
        -ReportCase reportCase
        -User bannedUser
        -User bannedBy
        -List~Notification~ notificationsByBan
        -Appeal appealByBan
        +Ban(BanKind kind, Integer duration, Instant startedAt, String reason, BanStatus status, ReportCase reportCase, User bannedUser, User bannedBy)
      }
    }
    namespace OwnerPorts {
      class GroupModerationService {
        +applyGroupMeasure(context HeldCaseContext, input MeasureInput) GroupModerationOutcome
      }
      class GroupOwnerSuccessionService {
        +handleOwnerUnavailable(banOutcome BanOutcome) SuccessionOutcome
      }
      class AdministrationAuditAdapter {
        +append(entry AuditEntry) AuditRef
      }
      class NotificationService {
        +prepare(event CaseOrSanctionEvent) DeliveryPlan
      }
      class AdministrationDelivery {
        +afterCommit(plan DeliveryPlan) void
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    CaseResolutionServiceImpl ..|> CaseResolutionService
    ReportQueueServiceImpl ..|> ReportQueueService
    SanctionServiceImpl ..|> SanctionService
    ModerationWorkflowService --> CaseResolutionService
    ModerationWorkflowService --> ReportQueueService
    CaseResolutionService --> ReportCaseRepository
    CaseResolutionService --> ReportCase
    ModerationWorkflowService --> GroupModerationService
    ModerationWorkflowService --> SanctionService
    ModerationWorkflowService --> GroupOwnerSuccessionService
    ModerationWorkflowService --> AdministrationAuditAdapter
    ModerationWorkflowService --> NotificationService
    ModerationWorkflowService --> AdministrationDelivery
    ModReportControllerAndModerationWorkflowController --> ModerationWorkflowService

    ReportCase "0..1" <-- "0..*" Warning
    ReportCase "0..1" <-- "0..*" Ban
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `queue` — `GET /api/v1/mod/reports` | `ReportFilter` | `CasePage` | Mở hàng chờ |
| `detail` — `GET /api/v1/mod/reports/{caseId}` | `caseId Long` | `CaseDetailView` | Điều tra vụ |
| `claim` — `POST /api/v1/mod/reports/{caseId}/claim` | `empty` | `CaseDetailView` | Nhận xử lý |
| `measure` — `POST /api/v1/mod/reports/{caseId}/content-hide or /flag-review or /warnings or /bans or /group-moderation` | `MeasureInput discriminated union` | `CaseCommandOutcome` | Áp một biện pháp hợp target |
| `conclude` — `POST /api/v1/mod/reports/{caseId}/conclude` | `{conclusion, reason}` | `CaseConclusionReceipt` | Kết luận vụ |

Controllers đọc/claim `ModReportController`, mutation orchestration `ModerationWorkflowController` theo baseline workflow. Không tạo endpoint cho mỗi target. `/content-hide` chỉ POST/COMMENT; `/group-moderation` chỉ GROUP; USER chỉ warnings/bans. `MeasureInput` union exact: Hide{reason}; Flag{decision, reason?, warn Author}; Warn{targetUserId, reason}; Ban{targetUserId, kind?, reason}; Group{action:HIDE|LOCK, reason}. Case Conclusion Receipt{case Id, status:RESOLVED, conclusion, reason, app li ed M ea su res}. Numeric ApiResponse theo ADR, string business reason trong data.reason; không RFC9457. Correction bắt buộc: bỏ probation 90 d; không revokeallsessions khi ban; User/content locks trước case theo protocol toàn workflow thay local Case→Content không đủ chứng minh de ad lock safe. Concentration tử số dismissed reports về đúng target/mẫu số mọi report đã xử lý reporter trong cửa sổ(T−90 d, T], không hồsơ OPEN; khôngautomaticpenalty.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → CaseCommandOutcome`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `CaseResolutionService.execute(actor ActorContext, input CaseCommand) → CaseCommandOutcome`: Hành trình đầy đủ: hàng chờ → xem → nhận → áp biện pháp từng command → kết luận. Đây là bản align me n t của journey cũ, không thêm một journey hoặc xóa tài liệu báo cáo.

3. `ReportQueueService.queue(actor ActorContext, page PageInput) → CasePage`: Mọi OPEN case trong scope, max(reason Weight)+2*count Report DESC, openedAt ASC; đánh dấu holder và ban request. AI flags OFF không ngăn xử lý.

4. `ReportQueueService.detail(actor ActorContext, caseId Long) → CaseDetailView`: Cùng scope list/detail/claim/action/conclude. Trả reports, reporter/evidence, retained target đúng context, historical conclusions, warninglevel và concentration 90×24 h; mẫu số 0 còn GAP001. Hiện thật tác giả anonymous/DEACTIVATED cho staff, không public DTO.

5. `ReportCaseRepository.findForUpdate(caseId Long) → ReportCase`: Transaction action riêng khóa theo CONTRACTS sau User/content owner locks; row do ORM hydrate implicit. Guard targetType=GROUP, OPEN, current scope và holder chưa expired; read-only queue không vào transaction mutation.

6. `ReportCase.claim(actor UserRef, now Instant) → void`: Chỉ request POST claim: unheld/expired nhận nguyên tử, lastHolderActionAt=now; giữ OPEN. Chưa nhận chỉ đọc. Chính holder mở refresh, người khác không refresh; claim/nhả không log.

7. `GroupModerationService.applyGroupMeasure(context HeldCaseContext, input MeasureInput) → GroupModerationOutcome`: Ẩn hoặc khóa qua Group owner; HIDDEN không có unhide. LOCKED vẫn đọc đúng Private/Public nhưng chặn thao tác nguồn với mọi role. Không tự cảnh cáo/ban Owner vì khóa/ẩn; warning/ban Owner là command riêng có đủ scope.

8. `SanctionService.warnOrRequestBan(context HeldCaseContext, targetUserId Long, reason String) → CommittedSanctionOutcome`: Chỉ request warnings có guard: count dưới HEAVY thêm warning, levelAfter 1–2 LIGHT7 d,3–4 MEDIUM10 d,5–6 HEAVY15 d; reset deadline theo mức. HEAVY commit isBanRequest và trả 409 BAN_REQUIRED, không tăng count; không dùng 90 ngày cũ. Command /bans riêng do người giữ chủ động chọn.

9. `SanctionService.ban(context HeldCaseContext, input BanInput) → BanOutcome`: Chỉ request bans: target khôngAdmin, Mod target chỉ Admin, không active ban;0 ban trước→30 d,1→90 d, sau→permanent; manual permanent được chọn. History loại OVERTURNED, vẫn tính EXPIRED/LIFTED. BANNED/thu Mod→USER, snapshot roleAtAction trước thu; không revokeallsessions để cấm login vì BANNED cần login appeal.

10. `GroupOwnerSuccessionService.handleOwnerUnavailable(banOutcome BanOutcome) → SuccessionOutcome`: Workflow chỉ gọi nếu ban target có nhóm Owner; Group owner chuyển ngay hoặc soft delete nếu sole owner, kể cả Group flag OFF/LOCKED. Không tự chọn tie-break/ACTIVE candidates chưa chốt. Kết luận case GROUP sau Owner change còn GAP006.

11. `ReportCase.conclude(conclusion ReportConclusion, reason String, actor UserRef, now Instant) → void`: Chỉ request conclude: reason bắt buộc, OPEN/holder/current scope. ACTION_TAKEN hoặc DISMISSED; sau biện pháp rồi DISMISSED và chỉ phạt reporter còn GAP005 không rollback hay ép kết luận thay stakeholder. Kết luận không bịa field status Report; case status RESOLVED làm effective status cho reports.

12. `ReportCaseRepository.save(reportCase ReportCase) → ReportCase`: Persist biện pháp/claim/conclusion của đúng request; audit/Notification/ledger required writes đồng tx. Khôngômtransactiontrọnphiênđiềutra.

13. `AdministrationAuditAdapter.append(entry AuditEntry) → AuditRef`: Append biện pháp và conclusion đúng list M08; actor Admin thêm AdminLog; không claim/read/auto-release. Reason optional chỉ khi owner cho phép.

14. `NotificationService.prepare(event CaseOrSanctionEvent) → DeliveryPlan`: Warning/ban/gỡ ban phát ở command riêng theo nguồn; report result chỉ lúc conclude. Reporters người dùng nhận cùng kết quả chung, không mức phạt; ACTION_TAKEN mới target reason/mức, DISMISSED không target. Nhóm Owner recipient còn GAP006 khi đổi Owner. Khôngleakreporter/evidence, comment/group không appeal hide/lock.

15. `AdministrationDelivery.afterCommit(plan DeliveryPlan) → void`: Commit xong mới push/email theo M07; cảnh cáo app, ban/gỡ ban app+email. Không direct SMTP trong transaction hoặc“session.revoked”đáBANNEDkhỏiloginwhitelist.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as ModReportCasePage
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Mở hàng chờ
    U->>P: queue(input)
    P->>A: queue(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/mod/reports
    alt valid result
    S-->>H: CasePage
    H-->>A: typed data
    A-->>P: CasePage
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Điều tra vụ
    U->>P: detail(input)
    P->>A: detail(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/mod/reports/{caseId}
    alt valid result
    S-->>H: CaseDetailView
    H-->>A: typed data
    A-->>P: CaseDetailView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Nhận xử lý
    U->>P: claim(input)
    P->>A: claim(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/reports/{caseId}/claim
    alt valid result
    S-->>H: CaseDetailView
    H-->>A: typed data
    A-->>P: CaseDetailView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Áp một biện pháp hợp target
    U->>P: measure(input)
    P->>A: measure(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/reports/{caseId}/content-hide or /flag-review or /warnings or /bans or /group-moderation
    alt valid result
    S-->>H: CaseCommandOutcome
    H-->>A: typed data
    A-->>P: CaseCommandOutcome
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Kết luận vụ
    U->>P: conclude(input)
    P->>A: conclude(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/reports/{caseId}/conclude
    alt valid result
    S-->>H: CaseConclusionReceipt
    H-->>A: typed data
    A-->>P: CaseConclusionReceipt
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Mở hàng chờ; page lấy Report Filter từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/mod/reports; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Điều tra vụ; page lấy case Id Long từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng GET /api/v 1/mod/reports/{case Id}; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

14. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

15. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

16. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

17. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

18. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

19. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

20. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

21. Người thực hiện chọn control Nhận xử lý; page lấy empty từ state trong mục 2, không lấy actor/role từ input.

22. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

23. Feature API dùng POST /api/v 1/mod/reports/{case Id}/claim; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

24. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

25. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

26. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

27. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

28. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

29. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

30. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

31. Người thực hiện chọn control Áp một biện pháp hợp target; page lấy M ea su re Input di scrim in at ed union từ state trong mục 2, không lấy actor/role từ input.

32. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

33. Feature API dùng POST /api/v 1/mod/reports/{case Id}/content-hide or /flag-review or /warnings or /bans or /group-moderation; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

34. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

35. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

36. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

37. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

38. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

39. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

40. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

41. Người thực hiện chọn control Kết luận vụ; page lấy {conclusion, reason} từ state trong mục 2, không lấy actor/role từ input.

42. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

43. Feature API dùng POST /api/v 1/mod/reports/{case Id}/conclude; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

44. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

45. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

46. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

47. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

48. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

49. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

50. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

<!-- sequence-steps:authored:end -->

## 8. Sequence server — execution contract

```mermaid
sequenceDiagram
    autonumber
    participant E as ModReportControllerAndModerationWorkflowController
    participant C1 as ModerationWorkflowService
    participant C2 as CaseResolutionService
    participant C3 as ReportQueueService
    participant C4 as ReportCaseRepository
    participant C5 as ReportCase
    participant C6 as GroupModerationService
    participant C7 as SanctionService
    participant C8 as GroupOwnerSuccessionService
    participant C9 as AdministrationAuditAdapter
    participant C10 as NotificationService
    participant C11 as AdministrationDelivery
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input CaseCommand)
    C2-->>C1: FlowPlan
    C1->>C3: queue(actor ActorContext, page PageInput)
    C3-->>C1: CasePage
    C1->>C3: detail(actor ActorContext, caseId Long)
    C3-->>C1: CaseDetailView
    opt matching mutation request only, recheck current guards
    C1->>C2: reportCaseRepositoryFindForUpdateStep(context FlowContext, caseId Long)
    C2->>C4: findForUpdate(caseId Long)
    C4-->>C2: ReportCase
    C2-->>C1: ReportCase
    end
    opt explicit POST claim only
    C1->>C2: reportCaseClaimStep(context FlowContext, actor UserRef, now Instant)
    C2->>C5: claim(actor UserRef, now Instant)
    C2-->>C1: step applied
    end
    C1->>C6: applyGroupMeasure(context HeldCaseContext, input MeasureInput)
    C6-->>C1: GroupModerationOutcome
    C1->>C7: warnOrRequestBan(context HeldCaseContext, targetUserId Long, reason String)
    C7-->>C1: CommittedSanctionOutcome
    C1->>C7: ban(context HeldCaseContext, input BanInput)
    C7-->>C1: BanOutcome
    C1->>C8: handleOwnerUnavailable(banOutcome BanOutcome)
    C8-->>C1: SuccessionOutcome
    opt matching mutation request only, recheck current guards
    C1->>C2: reportCaseConcludeStep(context FlowContext, conclusion ReportConclusion, reason String, actor UserRef, now Instant)
    C2->>C5: conclude(conclusion ReportConclusion, reason String, actor UserRef, now Instant)
    C2-->>C1: step applied
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: reportCaseRepositorySaveStep(context FlowContext, reportCase ReportCase)
    C2->>C4: save(reportCase ReportCase)
    C4-->>C2: ReportCase
    C2-->>C1: ReportCase
    end
    C1->>C9: append(entry AuditEntry)
    C9-->>C1: AuditRef
    opt matching committed mutation outcome only
    C1->>C10: prepare(event CaseOrSanctionEvent)
    C10-->>C1: DeliveryPlan
    end
    opt matching committed mutation outcome only
    C1->>C11: afterCommit(plan DeliveryPlan)
    end
    C1-->>E: CaseCommandOutcome
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu CaseResolutionService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. CaseResolutionService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. Mọi OPEN case trong scope, max(reason Weight)+2*count Report DESC, openedAt ASC; đánh dấu holder và ban request. AI flags OFF không ngăn xử lý.

5. `ReportQueueService` trả Case Page cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Cùng scope list/detail/claim/action/conclude. Trả reports, reporter/evidence, retained target đúng context, historical conclusions, warninglevel và concentration 90×24 h; mẫu số 0 còn GAP001. Hiện thật tác giả anonymous/DEACTIVATED cho staff, không public DTO.

7. `ReportQueueService` trả Case Detail View cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Workflow gọi CaseResolutionService.reportCaseRepositoryFindForUpdateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

9. Transaction action riêng khóa theo CONTRACTS sau User/content owner locks; row do ORM hydrate implicit. Guard targetType=GROUP, OPEN, current scope và holder chưa expired; read-only queue không vào transaction mutation.

10. `ReportCaseRepository` trả ReportCase cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

11. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

12. Workflow gọi CaseResolutionService.reportCaseClaimStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

13. Chỉ request POST claim: unheld/expired nhận nguyên tử, lastHolderActionAt=now; giữ OPEN. Chưa nhận chỉ đọc. Chính holder mở refresh, người khác không refresh; claim/nhả không log.

14. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

15. Ẩn hoặc khóa qua Group owner; HIDDEN không có unhide. LOCKED vẫn đọc đúng Private/Public nhưng chặn thao tác nguồn với mọi role. Không tự cảnh cáo/ban Owner vì khóa/ẩn; warning/ban Owner là command riêng có đủ scope.

16. `GroupModerationService` trả Group Moderation Outcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

17. Chỉ request warnings có guard: count dưới HEAVY thêm warning, levelAfter 1–2 LIGHT7 d,3–4 MEDIUM10 d,5–6 HEAVY15 d; reset deadline theo mức. HEAVY commit isBanRequest và trả 409 BAN_REQUIRED, không tăng count; không dùng 90 ngày cũ. Command /bans riêng do người giữ chủ động chọn.

18. `SanctionService` trả CommittedSanctionOutcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

19. Chỉ request bans: target khôngAdmin, Mod target chỉ Admin, không active ban;0 ban trước→30 d,1→90 d, sau→permanent; manual permanent được chọn. History loại OVERTURNED, vẫn tính EXPIRED/LIFTED. BANNED/thu Mod→USER, snapshot roleAtAction trước thu; không revokeallsessions để cấm login vì BANNED cần login appeal.

20. `SanctionService` trả Ban Outcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

21. Workflow chỉ gọi nếu ban target có nhóm Owner; Group owner chuyển ngay hoặc soft delete nếu sole owner, kể cả Group flag OFF/LOCKED. Không tự chọn tie-break/ACTIVE candidates chưa chốt. Kết luận case GROUP sau Owner change còn GAP006.

22. `GroupOwnerSuccessionService` trả Success io n Outcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

23. Workflow gọi CaseResolutionService.reportCaseConcludeStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

24. Chỉ request conclude: reason bắt buộc, OPEN/holder/current scope. ACTION_TAKEN hoặc DISMISSED; sau biện pháp rồi DISMISSED và chỉ phạt reporter còn GAP005 không rollback hay ép kết luận thay stakeholder. Kết luận không bịa field status Report; case status RESOLVED làm effective status cho reports.

25. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

26. Workflow gọi CaseResolutionService.reportCaseRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

27. Persist biện pháp/claim/conclusion của đúng request; audit/Notification/ledger required writes đồng tx. Khôngômtransactiontrọnphiênđiềutra.

28. `ReportCaseRepository` trả ReportCase cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

29. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

30. Append biện pháp và conclusion đúng list M08; actor Admin thêm AdminLog; không claim/read/auto-release. Reason optional chỉ khi owner cho phép.

31. `AdministrationAuditAdapter` trả Audit Ref cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

32. Warning/ban/gỡ ban phát ở command riêng theo nguồn; report result chỉ lúc conclude. Reporters người dùng nhận cùng kết quả chung, không mức phạt; ACTION_TAKEN mới target reason/mức, DISMISSED không target. Nhóm Owner recipient còn GAP006 khi đổi Owner. Khôngleakreporter/evidence, comment/group không appeal hide/lock.

33. `NotificationService` trả Delivery Plan cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

34. Commit xong mới push/email theo M07; cảnh cáo app, ban/gỡ ban app+email. Không direct SMTP trong transaction hoặc“session.revoked”đáBANNEDkhỏiloginwhitelist.

35. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M08-002

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M4 | Nội dung vụ đã tự ẩn, xóa hoặc xóa vĩnh viễn nhưng có bản lưu đúng ngữ cảnh | E1.1 | FR-M08-04.02, FR-M08-04.03, FR-M08-04.06, FR-M08-04.07, BR-M08-14, BR-M08-15 |
| E2 | system | M2 | AI tổng hoặc Moderation đang tắt | E2.1 | FR-M08-02.01, FR-M08-02.05, FR-M08-02.07, BR-M08-07, BR-M08-26 |
| E3 | system | M4 | Đòi duyệt nội dung người khác đã xóa/ẩn ngoài vụ, lịch sử hoặc khiếu nại liên quan | E3.1 | FR-M08-04.07, BR-M08-15 |
| E4 | system | M2 | Mai yêu cầu xem/nhận/xử lý vụ nhắm bài, bình luận hoặc tài khoản của chính Mai | E4.1 | FR-M08-02.06, FR-M08-03.07, BR-M08-46 |
| E5 | system | M2 | Mod yêu cầu vụ nhắm bài, bình luận hoặc tài khoản của Mod khác | E5.1 | FR-M08-02.09, FR-M08-03.09, BR-M08-46 |
| E6 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46, FR-M08-04.01, BR-M08-11, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E7 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46, BR-M08-44 |
| E8 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46, BR-M08-44 |
| E9 | system | M1 | ACT-007 — An Admin xử lý vụ về Hoa Mod khác mình; chỉ An thấy/nhận/áp chế tài khi đủ quyền giữ, không target Admin; thay actor, target và người giữ nhất quán. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46, FR-M08-04.01, BR-M08-11, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E10 | system | M1 | ACT-007 — An Admin yêu cầu vụ nhắm post/comment/account của chính An; lệnh cấm tự xử lý vẫn áp, không mở rộng sang nhóm chưa chốt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M08-02.01, FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

#### SC-M08-002/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm vụ/lịch sử/khiếu nại liên quan rồi trả bản lưu của đúng nội dung và báo cáo cho Mai đủ quyền; vẫn giữ riêng tư với người bị báo cáo. Không mở tìm kiếm/duyệt toàn bộ nội dung lưu giữ hoặc Nháp/Bị từ chối của người khác. — P81 đã xóa vĩnh viễn; bản lưu liên quan K81; không đổi trạng thái xóa hoặc biến thành nội dung công khai — END:SUCCESS — FR-M08-04.02, FR-M08-04.03, FR-M08-04.06, FR-M08-04.07, BR-M08-14, BR-M08-15 |

#### SC-M08-002/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống vẫn kiểm quyền và trả hàng chờ Mở đúng thứ tự/phạm vi, gồm backlog AI đã tồn tại và vụ thủ công; không xóa vụ hoặc ngừng giải quyết chỉ vì cờ tắt. — AI tổng=false hoặc Moderation=false; K81=16, K82=16, K83=9; thứ tự theo mốc mở — M3 — FR-M08-02.01, FR-M08-02.05, FR-M08-02.07, BR-M08-07, BR-M08-26 |

#### SC-M08-002/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống không trả bản lưu ngoài ngữ cảnh được phép; không coi vai trò staff là quyền duyệt tùy ý. — target=P99 không liên quan K81 — END:REJECTED — FR-M08-04.07, BR-M08-15 |

#### SC-M08-002/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-MAI — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46 |

#### SC-M08-002/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-HOA — END:REJECTED — FR-M08-02.09, FR-M08-03.09, BR-M08-46 |

#### SC-M08-002/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-007 | An mở hàng chờ báo cáo. — actor=ADM-AN; bộ K81/K82/K83 — E6.2 — FR-M08-02.01 |
| E6.2 | SYSTEM | Hệ thống kiểm vai trò/phạm vi đọc; trả mọi vụ Mở được phép, ưu tiên giảm dần và hòa theo mở trước, đánh dấu người giữ/yêu cầu ban. Không giới hạn thời gian phải xử lý vụ. — K81=16 mở 08:00; K82=16 mở 08:05; K83=9 mở 07:00→K81, K82, K83; K82 do Mod khác giữ; K83 yêu cầu ban — E6.3 — FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46 |
| E6.3 | ACT-007 | An chọn K81 để điều tra. — Mở đúng vụ P81, chỉ đọc; chưa nhận xử lý — E6.4 — FR-M08-04.01, BR-M08-11 |
| E6.4 | SYSTEM | Hệ thống kiểm lại phạm vi và trả từng báo cáo, reporter/lý do/mô tả/ảnh, nội dung đúng vụ, lịch sử vụ đã đóng/kết luận, mức cảnh cáo và chỉ số tập trung. Hiện danh tính thật cho staff nếu bài ẩn danh/tác giả vô hiệu hóa; mục AI hiện Hệ thống (AI) và nhóm AI. Không cấp quyền duyệt nội dung lưu giữ ngoài ngữ cảnh; chỉ xem khi chưa giữ không gia hạn quyền giữ của người khác. — Lan: 6 báo cáo bị bác về chính P81 / 10 báo cáo đã xử lý của Lan trong 90×24 h=0.6; mốc đúng T−90×24 h bị loại; reporter khác 2/10=0.2. Bình LIGHT, hạn 12/11 10:00+07 — END:SUCCESS — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |

#### SC-M08-002/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | ACT-002 | Người yêu cầu chọn tra cứu hàng chờ và điều tra chi tiết vụ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E7.2 — FR-M08-02.01 |
| E7.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46, BR-M08-44 |

#### SC-M08-002/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | ACT-001 | Người yêu cầu chọn tra cứu hàng chờ và điều tra chi tiết vụ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E8.2 — FR-M08-02.01 |
| E8.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46, BR-M08-44 |

#### SC-M08-002/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | ACT-007 | An mở hàng chờ báo cáo. — actor=ADM-AN; bộ K81/K82/K83 — E9.2 — FR-M08-02.01 |
| E9.2 | SYSTEM | Hệ thống kiểm vai trò/phạm vi đọc; trả mọi vụ Mở được phép, ưu tiên giảm dần và hòa theo mở trước, đánh dấu người giữ/yêu cầu ban. Không giới hạn thời gian phải xử lý vụ. — K81=16 mở 08:00; K82=16 mở 08:05; K83=9 mở 07:00→K81, K82, K83; K82 do Mod khác giữ; K83 yêu cầu ban — E9.3 — FR-M08-02.01, FR-M08-02.02, FR-M08-02.03, FR-M08-02.04, FR-M08-02.05, FR-M08-02.06, FR-M08-02.07, FR-M08-02.08, FR-M08-02.09, BR-M08-06, BR-M08-07, BR-M08-46 |
| E9.3 | ACT-007 | An chọn K81 để điều tra. — Mở đúng vụ P81, chỉ đọc; chưa nhận xử lý — E9.4 — FR-M08-04.01, BR-M08-11 |
| E9.4 | SYSTEM | Hệ thống kiểm lại phạm vi và trả từng báo cáo, reporter/lý do/mô tả/ảnh, nội dung đúng vụ, lịch sử vụ đã đóng/kết luận, mức cảnh cáo và chỉ số tập trung. Hiện danh tính thật cho staff nếu bài ẩn danh/tác giả vô hiệu hóa; mục AI hiện Hệ thống (AI) và nhóm AI. Không cấp quyền duyệt nội dung lưu giữ ngoài ngữ cảnh; chỉ xem khi chưa giữ không gia hạn quyền giữ của người khác. — Lan: 6 báo cáo bị bác về chính P81 / 10 báo cáo đã xử lý của Lan trong 90×24 h=0.6; mốc đúng T−90×24 h bị loại; reporter khác 2/10=0.2. Hoa LIGHT, hạn 12/11 10:00+07 — END:SUCCESS — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |

#### SC-M08-002/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | ACT-007 | An yêu cầu tra cứu hàng chờ và điều tra chi tiết vụ đối với vụ của chính mình. — target type=post/comment/account; owner=ADM-AN; không phải nhóm — E10.2 — FR-M08-02.01 |
| E10.2 | SYSTEM | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. — Không trả dữ liệu tố cáo/không áp biện pháp — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

### SC-M08-003

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Vụ do người khác giữ | E1.1 | FR-M08-03.02, BR-M08-08 |
| E2 | system | M2 | Vụ đã được kết luận trước lúc nhận | E2.1 | FR-M08-03.05, BR-M08-05 |
| E3 | system | M2 | Mai yêu cầu xem/nhận/xử lý vụ nhắm bài, bình luận hoặc tài khoản của chính Mai | E3.1 | FR-M08-02.06, FR-M08-03.07, BR-M08-46 |
| E4 | system | M2 | Mod yêu cầu vụ nhắm bài, bình luận hoặc tài khoản của Mod khác | E4.1 | FR-M08-02.09, FR-M08-03.09, BR-M08-46 |
| E5 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46 |
| E6 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46, BR-M08-44 |
| E7 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46, BR-M08-44 |
| E8 | system | M1 | ACT-007 — An Admin xử lý vụ về Hoa Mod khác mình; chỉ An thấy/nhận/áp chế tài khi đủ quyền giữ, không target Admin; thay actor, target và người giữ nhất quán. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46 |
| E9 | system | M1 | ACT-007 — An Admin yêu cầu vụ nhắm post/comment/account của chính An; lệnh cấm tự xử lý vẫn áp, không mở rộng sang nhóm chưa chốt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M08-03.01, FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

#### SC-M08-003/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống từ chối nhận chồng; giữ người đang giữ và không cấp quyền xử lý cho Mai. — K81 holder=MOD-HOA — END:REJECTED — FR-M08-03.02, BR-M08-08 |

#### SC-M08-003/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống từ chối nhận vụ đã đóng; không mở lại vụ. — K81 Đã xử lý — END:REJECTED — FR-M08-03.05, BR-M08-05 |

#### SC-M08-003/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-MAI — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46 |

#### SC-M08-003/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-HOA — END:REJECTED — FR-M08-02.09, FR-M08-03.09, BR-M08-46 |

#### SC-M08-003/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-007 | An chọn Nhận xử lý cho K81. — K81: vụ Mở về P81 của Bình/U-BINH (USER, khác người xử lý), 3 báo cáo Mở của Lan, Chi và Hệ thống (AI); ưu tiên 10+2×3=16; không có người giữ. An/ADM-AN là Mod hệ thống. P81 còn thấy hoặc có bản lưu đúng ngữ cảnh vụ; không phải Nháp/Bị từ chối. — E5.2 — FR-M08-03.01 |
| E5.2 | SYSTEM | Hệ thống kiểm staff, phạm vi target, vụ còn Mở/chưa ai giữ rồi gắn duy nhất An làm người giữ và trả kết quả đã nhận. Bắt đầu mốc hoạt động; không đóng vụ, không ghi log nhận. Mục tiêu độc lập này là nhận quyền, việc giải quyết toàn vụ ở SC004. — holder(K81)=ADM-AN; activity=T; tự nhả sau 30 phút không thao tác hợp lệ; K81 vẫn Mở — END:SUCCESS — FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46 |

#### SC-M08-003/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-002 | Người yêu cầu chọn nhận quyền xử lý duy nhất của một vụ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E6.2 — FR-M08-03.01 |
| E6.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46, BR-M08-44 |

#### SC-M08-003/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | ACT-001 | Người yêu cầu chọn nhận quyền xử lý duy nhất của một vụ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E7.2 — FR-M08-03.01 |
| E7.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46, BR-M08-44 |

#### SC-M08-003/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | ACT-007 | An chọn Nhận xử lý cho K81. — K81: vụ Mở về P81 của Hoa/MOD-HOA (MODERATOR, khác người xử lý), 3 báo cáo Mở của Lan, Chi và Hệ thống (AI); ưu tiên 10+2×3=16; không có người giữ. An/ADM-AN là Mod hệ thống. P81 còn thấy hoặc có bản lưu đúng ngữ cảnh vụ; không phải Nháp/Bị từ chối. — E8.2 — FR-M08-03.01 |
| E8.2 | SYSTEM | Hệ thống kiểm staff, phạm vi target, vụ còn Mở/chưa ai giữ rồi gắn duy nhất An làm người giữ và trả kết quả đã nhận. Bắt đầu mốc hoạt động; không đóng vụ, không ghi log nhận. Mục tiêu độc lập này là nhận quyền, việc giải quyết toàn vụ ở SC004. — holder(K81)=ADM-AN; activity=T; tự nhả sau 30 phút không thao tác hợp lệ; K81 vẫn Mở — END:SUCCESS — FR-M08-03.01, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.08, FR-M08-03.09, FR-M08-16.07, BR-M08-08, BR-M08-09, BR-M08-46 |

#### SC-M08-003/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | ACT-007 | An yêu cầu nhận quyền xử lý duy nhất của một vụ đối với vụ của chính mình. — target type=post/comment/account; owner=ADM-AN; không phải nhóm — E9.2 — FR-M08-03.01 |
| E9.2 | SYSTEM | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. — Không trả dữ liệu tố cáo/không áp biện pháp — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

### SC-M08-004

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Mai đã là người giữ hợp lệ lúc chọn giải quyết | E1.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19 |
| E2 | system | M4 | Người khác nhận K81 trước lúc xử lý yêu cầu nhận của Mai | E2.1 | FR-M08-03.02, FR-M08-03.03, BR-M08-08 |
| E3 | system | M4 | Vụ đã đóng trước lúc Mai nhận | E3.1 | FR-M08-03.05 |
| E4 | system | M6 | Thiếu lý do kết luận; quyền giữ/vụ vẫn hợp lệ | E4.1 | FR-M08-05.09, FR-M08-05.01 |
| E5 | system | M6 | Vụ đã được đóng trước xử lý kết luận | E5.1 | FR-M08-05.08 |
| E6 | user-choice | M5 | Tại EP-CASE-ACTION, người giữ chọn Ẩn bài vi phạm với target đúng vụ và guard của biện pháp hợp lệ | E6.1 | FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, BR-M08-48, FR-M12-02.10, FR-M12-02.11 |
| E7 | user-choice | M1 | Chọn từ đầu vụ về C81 với mọi guard nhận/biện pháp/kết luận hợp lệ; Tại EP-CASE-ACTION, người giữ chọn Ẩn bình luận vi phạm với target đúng vụ và guard của biện pháp hợp lệ | E7.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-06.02, FR-M08-06.01, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, FR-M12-02.10, FR-M12-02.11, FR-M08-05.11, FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E8 | user-choice | M5 | Tại EP-CASE-ACTION, người giữ chọn Cảnh cáo tác giả theo đánh giá con người với target đúng vụ và guard của biện pháp hợp lệ | E8.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E9 | user-choice | M5 | Tại EP-CASE-ACTION, người giữ chọn Ban theo lịch sử với target đúng vụ và guard của biện pháp hợp lệ | E9.1 | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E10 | user-choice | M5 | Tại EP-CASE-ACTION, người giữ chọn Ban vĩnh viễn thủ công với target đúng vụ và guard của biện pháp hợp lệ | E10.1 | FR-M08-14.02, FR-M08-14.01, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E11 | user-choice | M1 | Chọn từ đầu vụ về G81 với mọi guard nhận/biện pháp/kết luận hợp lệ; Tại EP-CASE-ACTION, người giữ chọn Ẩn nhóm vi phạm với target đúng vụ và guard của biện pháp hợp lệ | E11.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-50, BR-M11-28, FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E12 | user-choice | M1 | Chọn từ đầu vụ về G81 với mọi guard nhận/biện pháp/kết luận hợp lệ; Tại EP-CASE-ACTION, người giữ chọn Khóa nhóm vi phạm với target đúng vụ và guard của biện pháp hợp lệ | E12.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-18.04, FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-50, BR-M11-28, FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E13 | user-choice | M5 | Tại EP-CASE-ACTION, người giữ chọn Xét bài đang bị gắn cờ, quyết định không vi phạm với target đúng vụ và guard của biện pháp hợp lệ | E13.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E14 | user-choice | M1 | Chọn từ đầu vụ về C81 với mọi guard nhận/biện pháp/kết luận hợp lệ; Tại EP-CASE-ACTION, người giữ chọn Xét comment trung bình và chọn cảnh cáo với target đúng vụ và guard của biện pháp hợp lệ | E14.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-07.04, FR-M08-07.05, BR-M08-23, FR-M12-02.21, FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-53, FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E15 | user-choice | M5 | Đã áp biện pháp đối với người bị báo cáo/nội dung/nhóm và Mai chọn Có xử lý để hoàn tất vụ | E15.1 | FR-M08-05.01, FR-M08-05.03, BR-M08-10, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E16 | user-choice | M1 | Chọn từ đầu vụ về C81 với mọi guard nhận/biện pháp/kết luận hợp lệ; Chỉ xét nội dung đang chờ và xác định vi phạm, không chọn cảnh cáo | E16.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-07.04, FR-M08-07.05, BR-M08-23, FR-M12-02.21, FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E17 | system | M2 | Mai yêu cầu xem/nhận/xử lý vụ nhắm bài, bình luận hoặc tài khoản của chính Mai | E17.1 | FR-M08-02.06, FR-M08-03.07, BR-M08-46 |
| E18 | system | M2 | Mod yêu cầu vụ nhắm bài, bình luận hoặc tài khoản của Mod khác | E18.1 | FR-M08-02.09, FR-M08-03.09, BR-M08-46 |
| E19 | system | M6 | Vụ không do actor giữ tại lúc tác động (do người khác đang giữ hoặc không có vụ liên quan) | E19.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E20 | user-choice | M6 | Vụ tự nhả 30 phút, còn Mở/chưa ai giữ và Mai chọn nhận lại trước tiếp tục | E20.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-03.01, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07 |
| E21 | user-choice | M5 | Tại EP-CASE-ACTION, Nội dung đã ẩn khi người giữ chọn biện pháp | E21.1 | FR-M08-06.05 |
| E22 | user-choice | M5 | Tại EP-CASE-ACTION, Nội dung không còn chờ xét khi người giữ chọn biện pháp | E22.1 | FR-M08-07.07 |
| E23 | user-choice | M5 | Tại EP-CASE-ACTION, Target đã HEAVY khi người giữ chọn biện pháp | E23.1 | FR-M08-10.10, FR-M08-14.11, BR-M08-36 |
| E24 | user-choice | M5 | Tại EP-CASE-ACTION, Mod đòi chế tài Mod khác khi người giữ chọn biện pháp | E24.1 | FR-M08-10.08, FR-M08-14.09, BR-M08-46 |
| E25 | user-choice | M5 | Tại EP-CASE-ACTION, Target có ban Đang hiệu lực khi người giữ chọn biện pháp | E25.1 | FR-M08-14.13, BR-M08-52 |
| E26 | user-choice | M5 | Sau biện pháp hợp lệ, Mai chọn Có xử lý nhưng quên lý do | E26.1 | FR-M08-05.01, FR-M08-05.09, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E27 | user-choice | M1 | Vụ từ đầu về nhóm G81, người giữ chọn Khóa nhóm rồi cảnh cáo Owner Bình USER (khác Mai, chưa HEAVY) | E27.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-18.04, FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-50, BR-M11-28, FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-53, FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E28 | user-choice | M5 | Vụ P81 từ đầu, tại EP-CASE-ACTION Mai xét bài gắn cờ điểm trung bình và chọn Ẩn bài + cảnh cáo tác giả | E28.1 | FR-M08-07.02, FR-M08-07.05, BR-M08-23, FR-M08-07.01, FR-M08-07.03, FR-M08-07.04, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, FR-M12-02.10, FR-M12-02.11, FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-43, BR-M08-53 |
| E29 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E29.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-05.01, FR-M08-05.03, BR-M08-10, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E30 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E30.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E31 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E31.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E32 | system | M1 | ACT-007 — An Admin xử lý vụ về Hoa Mod khác mình; chỉ An thấy/nhận/áp chế tài khi đủ quyền giữ, không target Admin; thay actor, target và người giữ nhất quán. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E32.1 | FR-M08-02.01, FR-M08-03.01, BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07, FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-05.01, FR-M08-05.03, BR-M08-10, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-12, BR-M08-13, BR-M08-39, BR-M08-40 |
| E33 | system | M1 | ACT-007 — An Admin yêu cầu vụ nhắm post/comment/account của chính An; lệnh cấm tự xử lý vẫn áp, không mở rộng sang nhóm chưa chốt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E33.1 | FR-M08-02.01, FR-M08-03.01, FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

#### SC-M08-004/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm K81 Mở và quyền giữ hiện tại của Mai; cho mở chi tiết, không bắt nhận lại. — K81 holder Mai, chưa mất quyền — E1.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E1.2 | ACT-008 | Mai mở chi tiết K81 để tiếp tục điều tra. — Chính người giữ mở lại vụ — E1.3 — FR-M08-04.01 |
| E1.3 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. — K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — M5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |

#### SC-M08-004/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống từ chối cấp quyền; không cho tác động hoặc kết luận thay người giữ. — K81 holder=MOD-HOA — END:REJECTED — FR-M08-03.02, FR-M08-03.03, BR-M08-08 |

#### SC-M08-004/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống từ chối nhận/giải quyết lại vụ đã đóng. — K81 Đã xử lý — END:REJECTED — FR-M08-03.05 |

#### SC-M08-004/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống từ chối kết luận thiếu lý do; vụ và các báo cáo vẫn Mở, giữ hiệu ứng hợp lệ đã có. — reason=trống; holder Mai; K81 Mở — E4.2 — FR-M08-05.09 |
| E4.2 | ACT-008 | Mai nhập lý do và gửi lại cùng lựa chọn kết luận. — Bác bỏ, Không đủ căn cứ vi phạm; chưa có biện pháp — M6 — FR-M08-05.01, FR-M08-05.09 |

#### SC-M08-004/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống từ chối kết luận lần hai; giữ kết quả đã lưu, không phát lại sự kiện thành công mới. — K81 Đã xử lý — END:REJECTED — FR-M08-05.08 |

#### SC-M08-004/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-008 | Mai chọn Ẩn P81 trong K81 vì vi phạm. — P81 Đã đăng/Bình thường; lý do=Quấy rối — E6.2 — FR-M08-06.01 |
| E6.2 | SYSTEM | Hệ thống kiểm staff, phạm vi và còn giữ K81, đúng target chưa ẩn; chuyển P81 sang Bị ẩn (Bị Mod ẩn theo M03), giữ dữ liệu, ghi log actor/target/lý do/thời điểm. Áp hiển thị và trừ ngay phần điểm từ upvote hiệu lực theo M12, ghi số điểm đã trừ; trả đã ẩn. Không xóa bài người khác hoặc tự đóng vụ. — P81→Bị ẩn; tác giả có 100 điểm, P81 có 5 Post Star × 2 điểm/Star = 10 điểm hiệu lực → 90, ghi khoản đã trừ 10 điểm cho P81; K81 vẫn Mở — M5 — FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, BR-M08-48, FR-M12-02.10, FR-M12-02.11, FR-M12-02.01, BR-M12-05 |

#### SC-M08-004/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | ACT-008 | Mai chọn giải quyết K81 về C81 từ hàng chờ. — Ngay từ đầu K81 là vụ Mở về C81 của Bình USER, không phải vụ của P81; 3 báo cáo, ưu tiên 16; chưa ai giữ — E7.2 — FR-M08-02.01, FR-M08-03.01 |
| E7.2 | SYSTEM | Hệ thống kiểm staff/phạm vi, thứ tự ưu tiên và vụ Mở/chưa giữ; trả đúng vụ của C81 để nhận, không chuyển sang target khác. — Mai khác tác giả/Owner Bình; nếu nhóm thì Owner không là Admin — E7.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E7.3 | ACT-008 | Mai chọn Nhận xử lý và mở chi tiết K81 về C81. — Đúng target của vụ vừa chọn, chưa ai giữ — E7.4 — FR-M08-03.01, FR-M08-04.01 |
| E7.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn Mai là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. — K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — E7.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E7.5 | ACT-008 | Mai chọn Ẩn C81 trong K81 vì vi phạm. — C81 chưa Bị ẩn; K81 Mở về C81 do Mai giữ, Bình USER — E7.6 — FR-M08-06.02 |
| E7.6 | SYSTEM | Hệ thống kiểm staff/phạm vi/giữ/target và chưa ẩn; chuyển C81 Bị ẩn, ghi log và áp trừ phần điểm từ upvote hiệu lực theo M12, trả đã ẩn. Không xóa bình luận hoặc tự đóng vụ; thông báo kết luận comment không có khiếu nại. — C81 Bình thường→Bị ẩn; 3 điểm upvote hiệu lực→trừ 3; K81 Mở — E7.7 — FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, BR-M08-48, FR-M12-02.10, FR-M12-02.11, FR-M08-05.11 |
| E7.7 | ACT-008 | Mai chọn Có xử lý, nhập lý do Vi phạm đã xác định và kết luận K81. — Target vẫn C81; biện pháp vừa áp trong K81; Mai vẫn giữ — E7.8 — FR-M08-05.01, FR-M08-05.03 |
| E7.8 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên C81; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | ACT-008 | Mai chọn cảnh cáo Bình trong K81 và nhập lý do. — target=U-BINH USER; 2/LIGHT; reason=Quấy rối — E8.2 — FR-M08-10.01 |
| E8.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — M5 — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-004/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | ACT-008 | Mai chọn Ban Bình trong K81, nhập lý do vi phạm. — command=Ban; target=U-BINH; reason=Tái phạm đã xác định; số ban trước 0 — E9.2 — FR-M08-14.01 |
| E9.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở — M5 — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-004/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | ACT-008 | Mai chọn Ban vĩnh viễn Bình trong K81 và nhập lý do. — Lịch sử được tính 0; không có ban Đang hiệu lực; lựa chọn thủ công — E10.2 — FR-M08-14.02 |
| E10.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Áp Ban vĩnh viễn thủ công, bỏ leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban vĩnh viễn; số ban trước tính được=0; thời hạn=vĩnh viễn; bắt đầu T; account→BANNED; K81 Mở — M5 — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-004/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | ACT-008 | Mai chọn giải quyết K81 về G81 từ hàng chờ. — Ngay từ đầu K81 là vụ Mở về G81 của Bình USER, không phải vụ của P81; 3 báo cáo, ưu tiên 16; chưa ai giữ — E11.2 — FR-M08-02.01, FR-M08-03.01 |
| E11.2 | SYSTEM | Hệ thống kiểm staff/phạm vi, thứ tự ưu tiên và vụ Mở/chưa giữ; trả đúng vụ của G81 để nhận, không chuyển sang target khác. — Mai khác tác giả/Owner Bình; nếu nhóm thì Owner không là Admin — E11.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E11.3 | ACT-008 | Mai chọn Nhận xử lý và mở chi tiết K81 về G81. — Đúng target của vụ vừa chọn, chưa ai giữ — E11.4 — FR-M08-03.01, FR-M08-04.01 |
| E11.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn Mai là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. — K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — E11.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E11.5 | ACT-008 | Mai chọn Ẩn nhóm G81 trong K81. — G81 Bình thường; lý do=Nội dung người lớn đã xác định — E11.6 — FR-M08-18.01 |
| E11.6 | SYSTEM | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị ẩn, ẩn nhóm và toàn bộ nội dung với mọi người kể cả Owner/thành viên, giữ dữ liệu và không có bỏ ẩn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. — G81 Bình thường→Bị ẩn; K81 Mở do Mai giữ; Owner Bình USER, Mai khác Owner — E11.7 — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |
| E11.7 | ACT-008 | Mai chọn Có xử lý, nhập lý do Vi phạm đã xác định và kết luận K81. — Target vẫn G81; biện pháp vừa áp trong K81; Mai vẫn giữ — E11.8 — FR-M08-05.01, FR-M08-05.03 |
| E11.8 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên G81; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | ACT-008 | Mai chọn giải quyết K81 về G81 từ hàng chờ. — Ngay từ đầu K81 là vụ Mở về G81 của Bình USER, không phải vụ của P81; 3 báo cáo, ưu tiên 16; chưa ai giữ — E12.2 — FR-M08-02.01, FR-M08-03.01 |
| E12.2 | SYSTEM | Hệ thống kiểm staff/phạm vi, thứ tự ưu tiên và vụ Mở/chưa giữ; trả đúng vụ của G81 để nhận, không chuyển sang target khác. — Mai khác tác giả/Owner Bình; nếu nhóm thì Owner không là Admin — E12.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E12.3 | ACT-008 | Mai chọn Nhận xử lý và mở chi tiết K81 về G81. — Đúng target của vụ vừa chọn, chưa ai giữ — E12.4 — FR-M08-03.01, FR-M08-04.01 |
| E12.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn Mai là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. — K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — E12.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E12.5 | ACT-008 | Mai chọn Khóa nhóm G81 trong K81. — G81 Bình thường; reason=Vi phạm đã xác định — E12.6 — FR-M08-18.04 |
| E12.6 | SYSTEM | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị khóa; vẫn đọc theo Public/Private và giữ bookmark/báo cáo, chặn đầy đủ thao tác tại D-LOCK với mọi người kể cả Owner/Group Mod. Member/Group Mod vẫn tự rời, Owner không tự rời; hệ thống vẫn tự chuyển Owner khi mất quyền ngoài ý muốn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. — G81 Bình thường→Bị khóa; K81 Mở do Mai giữ; Owner Bình USER, Mai khác Owner — E12.7 — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |
| E12.7 | ACT-008 | Mai chọn Có xử lý, nhập lý do Vi phạm đã xác định và kết luận K81. — Target vẫn G81; biện pháp vừa áp trong K81; Mai vẫn giữ — E12.8 — FR-M08-05.01, FR-M08-05.03 |
| E12.8 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên G81; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | ACT-008 | Mai mở nội dung đang chờ xét của K81. — P81 Bị gắn cờ; holder Mai — E13.2 — FR-M08-07.06 |
| E13.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ, vụ và nội dung còn chờ xét; trả nội dung, loại/điểm AI và các quyết định tương ứng, không tự tăng cảnh cáo. — P81 Bị gắn cờ; nhóm Quấy rối, điểm minh họa 0.7 — E13.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E13.3 | ACT-008 | Mai quyết định giữ bài vì không vi phạm. — P81; giữ bài, không cảnh cáo — E13.4 — FR-M08-07.01 |
| E13.4 | SYSTEM | Hệ thống kiểm lại guard, chuyển P81 về Bình thường và trả kết quả đã xét. Không tự kết luận vụ hoặc đồng nhất quyết định nội dung với chế tài tác giả. — P81 Bị gắn cờ→Bình thường; K81 vẫn Mở, holder Mai; số cảnh cáo không tăng — M5 — FR-M08-07.01, FR-M08-07.05, FR-M08-07.07, BR-M08-23, BR-M08-48 |

#### SC-M08-004/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | ACT-008 | Mai chọn giải quyết K81 về C81 từ hàng chờ. — Ngay từ đầu K81 là vụ Mở về C81 của Bình USER, không phải vụ của P81; 3 báo cáo, ưu tiên 16; chưa ai giữ — E14.2 — FR-M08-02.01, FR-M08-03.01 |
| E14.2 | SYSTEM | Hệ thống kiểm staff/phạm vi, thứ tự ưu tiên và vụ Mở/chưa giữ; trả đúng vụ của C81 để nhận, không chuyển sang target khác. — Mai khác tác giả/Owner Bình; nếu nhóm thì Owner không là Admin — E14.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E14.3 | ACT-008 | Mai chọn Nhận xử lý và mở chi tiết K81 về C81. — Đúng target của vụ vừa chọn, chưa ai giữ — E14.4 — FR-M08-03.01, FR-M08-04.01 |
| E14.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn Mai là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. — K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — E14.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E14.5 | ACT-008 | Mai kết luận C81 vi phạm và chọn có cảnh cáo tác giả. — C81 Bị ẩn do AI 0.7, đang chờ; Bình USER 2/LIGHT; K81 Mai giữ — E14.6 — FR-M08-07.04, FR-M08-07.05, BR-M08-23 |
| E14.6 | SYSTEM | Hệ thống kiểm lại quyền/trạng thái chờ, giữ C81 Bị ẩn, áp trừ điểm upvote hiệu lực tại lúc xác định vi phạm và trả quyết định nội dung; cung cấp lựa chọn cảnh cáo tách riêng, không tự tăng số lần. — C81 Bị ẩn; 3 điểm upvote hiệu lực→trừ 3; Bình vẫn 2/LIGHT trước chọn cảnh cáo — E14.7 — FR-M08-07.04, FR-M08-07.05, FR-M12-02.21 |
| E14.7 | ACT-008 | Mai chọn Cảnh cáo Bình, nhập lý do vi phạm của C81. — K81 vẫn do Mai giữ; lý do Quấy rối; Bình chưa HEAVY — E14.8 — FR-M08-10.01 |
| E14.8 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — E14.9 — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E14.9 | ACT-008 | Mai chọn Có xử lý, nhập lý do Vi phạm đã xác định và kết luận K81. — Target vẫn C81; biện pháp vừa áp trong K81; Mai vẫn giữ — E14.10 — FR-M08-05.01, FR-M08-05.03 |
| E14.10 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên C81; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | ACT-008 | Mai chọn Có xử lý, ghi lý do kết luận và gửi đóng K81. — Biện pháp đã có và đúng target: ẩn bài/comment, cảnh cáo, ban hoặc ẩn/khóa nhóm; lý do=Vi phạm đã xác định — E15.2 — FR-M08-05.01, FR-M08-05.03, BR-M08-10 |
| E15.2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=các biện pháp đã có, đúng target; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E16 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E16.1 | ACT-008 | Mai chọn giải quyết K81 về C81 từ hàng chờ. — Ngay từ đầu K81 là vụ Mở về C81 của Bình USER, không phải vụ của P81; 3 báo cáo, ưu tiên 16; chưa ai giữ — E16.2 — FR-M08-02.01, FR-M08-03.01 |
| E16.2 | SYSTEM | Hệ thống kiểm staff/phạm vi, thứ tự ưu tiên và vụ Mở/chưa giữ; trả đúng vụ của C81 để nhận, không chuyển sang target khác. — Mai khác tác giả/Owner Bình; nếu nhóm thì Owner không là Admin — E16.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E16.3 | ACT-008 | Mai chọn Nhận xử lý và mở chi tiết K81 về C81. — Đúng target của vụ vừa chọn, chưa ai giữ — E16.4 — FR-M08-03.01, FR-M08-04.01 |
| E16.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn Mai là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. — K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — E16.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E16.5 | ACT-008 | Mai chọn xét C81 AI 0.7 và quyết định vi phạm, không cảnh cáo. — C81 Bị ẩn trung bình, chờ xét; K81 Mở do Mai giữ; Bình USER chưa HEAVY — E16.6 — FR-M08-07.04, FR-M08-07.05, BR-M08-23 |
| E16.6 | SYSTEM | Hệ thống kiểm lại quyền/trạng thái, giữ C81 Bị ẩn, áp điểm upvote hiệu lực theo M12 và trả đã xét; không tăng cảnh cáo, vẫn phải kết luận vụ. — C81 Bị ẩn, xác định vi phạm; K81 Mở; quay lại lựa chọn biện pháp/kết luận — E16.7 — FR-M08-07.04, FR-M08-07.05, FR-M12-02.21 |
| E16.7 | ACT-008 | Mai chọn Có xử lý, nhập lý do Vi phạm đã xác định và kết luận K81. — Target vẫn C81; biện pháp vừa áp trong K81; Mai vẫn giữ — E16.8 — FR-M08-05.01, FR-M08-05.03 |
| E16.8 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp vừa áp trên C81; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E17 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E17.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-MAI — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46 |

#### SC-M08-004/E18 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E18.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-HOA — END:REJECTED — FR-M08-02.09, FR-M08-03.09, BR-M08-46 |

#### SC-M08-004/E19 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E19.1 | SYSTEM | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. — K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên — END:REJECTED — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |

#### SC-M08-004/E20 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E20.1 | SYSTEM | Hệ thống từ chối quyền cũ, giữ biện pháp đã có, cho biết vụ Mở chưa ai giữ; không tự đóng vụ. — holder=trống sau 30 phút không hoạt động hợp lệ — E20.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E20.2 | ACT-008 | Mai chọn Nhận xử lý lại K81. — Mai vẫn đủ quyền/phạm vi, vụ chưa bị người khác nhận — E20.3 — FR-M08-03.01 |
| E20.3 | SYSTEM | Hệ thống kiểm lại điều kiện nhận và gắn duy nhất Mai làm người giữ, trả quyền hiện tại; không log nhận. — holder Mai; activity=T; biện pháp đã có không bị rollback — M5 — FR-M08-03.01, FR-M08-03.02, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07, BR-M08-08 |

#### SC-M08-004/E21 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E21.1 | ACT-008 | Mai yêu cầu Ẩn P81 trong vụ đang xử lý. — P81 Bị ẩn — E21.2 — FR-M08-06.05 |
| E21.2 | SYSTEM | Hệ thống kiểm điều kiện và từ chối biện pháp bị cấm, giữ biện pháp cũ/vụ Mở; trả quyền lựa chọn hợp lệ tiếp theo. Không áp biện pháp thành công giả. — P81 Bị ẩn — M5 — FR-M08-06.05 |

#### SC-M08-004/E22 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E22.1 | ACT-008 | Mai yêu cầu Xét P81 trong vụ đang xử lý. — P81 không còn Bị gắn cờ — E22.2 — FR-M08-07.07 |
| E22.2 | SYSTEM | Hệ thống kiểm điều kiện và từ chối biện pháp bị cấm, giữ biện pháp cũ/vụ Mở; trả quyền lựa chọn hợp lệ tiếp theo. Không áp biện pháp thành công giả. — P81 không còn Bị gắn cờ — M5 — FR-M08-07.07 |

#### SC-M08-004/E23 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E23.1 | ACT-008 | Mai yêu cầu Cảnh cáo Bình trong vụ đang xử lý. — Bình 5/HEAVY; không tăng số lần, đánh dấu yêu cầu ban — E23.2 — FR-M08-10.10, FR-M08-14.11, BR-M08-36 |
| E23.2 | SYSTEM | Hệ thống kiểm điều kiện và từ chối biện pháp bị cấm, giữ biện pháp cũ/vụ Mở; trả quyền lựa chọn hợp lệ tiếp theo. Đánh dấu yêu cầu ban để con người quyết, không tự ban. — Bình 5/HEAVY; không tăng số lần, đánh dấu yêu cầu ban — M5 — FR-M08-10.10, FR-M08-14.11, BR-M08-36 |

#### SC-M08-004/E24 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E24.1 | ACT-008 | Mai yêu cầu Cảnh cáo hoặc Ban reporter Hoa Mod trong vụ về Bình USER trong vụ đang xử lý. — Mai là Mod, reporter Hoa Mod; không suy rằng được chế tài vì target chính là User — E24.2 — FR-M08-10.08, FR-M08-14.09, BR-M08-46 |
| E24.2 | SYSTEM | Hệ thống kiểm điều kiện và từ chối biện pháp bị cấm, giữ biện pháp cũ/vụ Mở; trả quyền lựa chọn hợp lệ tiếp theo. Không áp biện pháp thành công giả. — Mai là Mod, reporter Hoa Mod; không suy rằng được chế tài vì target chính là User — M5 — FR-M08-10.08, FR-M08-14.09, BR-M08-46 |

#### SC-M08-004/E25 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E25.1 | ACT-008 | Mai yêu cầu Ban Bình trong vụ đang xử lý. — B80 Đang hiệu lực; không có quyết định gỡ — E25.2 — FR-M08-14.13, BR-M08-52 |
| E25.2 | SYSTEM | Hệ thống kiểm điều kiện và từ chối biện pháp bị cấm, giữ biện pháp cũ/vụ Mở; trả quyền lựa chọn hợp lệ tiếp theo. Không áp biện pháp thành công giả. — B80 Đang hiệu lực; không có quyết định gỡ — M5 — FR-M08-14.13, BR-M08-52 |

#### SC-M08-004/E26 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E26.1 | ACT-008 | Mai gửi kết luận Có xử lý thiếu lý do. — K81 Mai giữ; đã có biện pháp hợp lệ đối với target; reason=trống — E26.2 — FR-M08-05.01, FR-M08-05.09 |
| E26.2 | SYSTEM | Hệ thống từ chối kết luận thiếu lý do; giữ vụ Mở và biện pháp đã có. — Không rollback biện pháp — E26.3 — FR-M08-05.09 |
| E26.3 | ACT-008 | Mai bổ sung lý do Vi phạm đã xác định và gửi lại Có xử lý. — K81 vẫn Mở và Mai còn giữ — E26.4 — FR-M08-05.01, FR-M08-05.09 |
| E26.4 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=biện pháp hợp lệ đã có; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E27 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E27.1 | ACT-008 | Mai chọn giải quyết K81 về G81 từ hàng chờ. — Ngay từ đầu K81 là vụ Mở về G81 của Bình USER, không phải vụ của P81; 3 báo cáo, ưu tiên 16; chưa ai giữ — E27.2 — FR-M08-02.01, FR-M08-03.01 |
| E27.2 | SYSTEM | Hệ thống kiểm staff/phạm vi, thứ tự ưu tiên và vụ Mở/chưa giữ; trả đúng vụ của G81 để nhận, không chuyển sang target khác. — Mai khác tác giả/Owner Bình; nếu nhóm thì Owner không là Admin — E27.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E27.3 | ACT-008 | Mai chọn Nhận xử lý và mở chi tiết K81 về G81. — Đúng target của vụ vừa chọn, chưa ai giữ — E27.4 — FR-M08-03.01, FR-M08-04.01 |
| E27.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn Mai là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính Mai đang giữ. — K81 Mở, holder Mai; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — E27.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E27.5 | ACT-008 | Mai chọn Khóa nhóm G81 trong K81. — G81 Bình thường; reason=Vi phạm đã xác định — E27.6 — FR-M08-18.04 |
| E27.6 | SYSTEM | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị khóa; vẫn đọc theo Public/Private và giữ bookmark/báo cáo, chặn đầy đủ thao tác tại D-LOCK với mọi người kể cả Owner/Group Mod. Member/Group Mod vẫn tự rời, Owner không tự rời; hệ thống vẫn tự chuyển Owner khi mất quyền ngoài ý muốn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. — G81 Bình thường→Bị khóa; K81 Mở do Mai giữ; Owner Bình USER, Mai khác Owner — E27.7 — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |
| E27.7 | ACT-008 | Mai chọn cảnh cáo Owner Bình trong cùng vụ nhóm, nhập lý do đã đánh giá. — Bình USER 2/LIGHT; khác Mai, không Admin; K81 vẫn do Mai giữ; không tự suy cảnh cáo từ việc khóa nhóm — E27.8 — FR-M08-10.01, FR-M08-04.10, BR-M08-50 |
| E27.8 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình (Owner): số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — E27.9 — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E27.9 | ACT-008 | Mai chọn Có xử lý, ghi lý do và kết luận vụ nhóm. — K81 vẫn Mở do Mai giữ; nhóm đã khóa, Owner đã cảnh cáo; lý do=Vi phạm đã xác định — E27.10 — FR-M08-05.01, FR-M08-05.03 |
| E27.10 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=G81 Bị khóa; Owner có cảnh cáo riêng; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E28 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E28.1 | ACT-008 | Mai xác định P81 điểm 0.7 vi phạm, chọn Ẩn bài và có cảnh cáo tác giả. — P81 Bị gắn cờ, đúng K81 do Mai giữ; Bình USER 2/LIGHT, chưa HEAVY — E28.2 — FR-M08-07.02, FR-M08-07.05, BR-M08-23 |
| E28.2 | SYSTEM | Hệ thống kiểm lại quyền giữ/phạm vi/trạng thái chờ, chuyển P81 Bị ẩn, ghi log ẩn và trừ ngay 10 điểm từ 5 Post Star × 2 điểm/Star, ghi số điểm đã trừ; trả quyết định nội dung và lựa chọn cảnh cáo riêng. Chưa tự tăng cảnh cáo. — P81 Bị gắn cờ→Bị ẩn; điểm Bình 100→90, khoản trừ P81=10 điểm (5 Post Star × 2); số lần vẫn 2/LIGHT trước chọn cảnh cáo — E28.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, FR-M12-02.10, FR-M12-02.11, FR-M12-02.01, BR-M12-05 |
| E28.3 | ACT-008 | Mai chọn Cảnh cáo Bình và ghi lý do vi phạm đã xác định. — K81 vẫn Mở do Mai giữ; Bình USER, chưa HEAVY; lý do=Quấy rối — E28.4 — FR-M08-10.01 |
| E28.4 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — M5 — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-004/E29 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E29.1 | ACT-007 | An chọn K81 từ hàng chờ để giải quyết. — K81: vụ Mở về P81 của Bình/U-BINH (USER, khác người xử lý), 3 báo cáo Mở của Lan, Chi và Hệ thống (AI); ưu tiên 10+2×3=16; không có người giữ. An/ADM-AN là Mod hệ thống. P81 còn thấy hoặc có bản lưu đúng ngữ cảnh vụ; không phải Nháp/Bị từ chối. — E29.2 — FR-M08-02.01, FR-M08-03.01 |
| E29.2 | SYSTEM | Hệ thống kiểm vai trò/phạm vi đọc và khả năng nhận; dùng hàng chờ ưu tiên giảm dần (max trọng số + 2×số báo cáo), hòa theo vụ mở trước, trả K81 Mở, chưa có người giữ và cho An chọn nhận. Vụ tự nhắm mình/Mod theo quyền bị loại trước khi xem/nhận. — K81 ưu tiên 16 về Bình USER; An khác Bình; chưa giữ — E29.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E29.3 | ACT-007 | An chọn Nhận xử lý và mở K81 để điều tra. — Yêu cầu nắm quyền K81 hiện Mở/chưa giữ — E29.4 — FR-M08-03.01, FR-M08-04.01 |
| E29.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn An là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính An đang giữ. — K81 Mở, holder An; Lan 6/10=0.6, mẫu số dương; Bình USER LIGHT; dữ liệu tố cáo không đưa cho Bình — E29.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E29.5 | ACT-007 | An đánh giá không đủ căn cứ, chọn Bác bỏ và nhập lý do để kết luận vụ. — K81 chưa áp biện pháp; lý do=Không đủ căn cứ vi phạm — E29.6 — FR-M08-05.01, FR-M08-05.03, BR-M08-10 |
| E29.6 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E30 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E30.1 | ACT-002 | Người yêu cầu chọn giải quyết hoàn chỉnh một vụ báo cáo. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E30.2 — FR-M08-02.01, FR-M08-03.01 |
| E30.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |

#### SC-M08-004/E31 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E31.1 | ACT-001 | Người yêu cầu chọn giải quyết hoàn chỉnh một vụ báo cáo. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E31.2 — FR-M08-02.01, FR-M08-03.01 |
| E31.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |

#### SC-M08-004/E32 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E32.1 | ACT-007 | An chọn K81 từ hàng chờ để giải quyết. — K81: vụ Mở về P81 của Hoa/MOD-HOA (MODERATOR, khác người xử lý), 3 báo cáo Mở của Lan, Chi và Hệ thống (AI); ưu tiên 10+2×3=16; không có người giữ. An/ADM-AN là Mod hệ thống. P81 còn thấy hoặc có bản lưu đúng ngữ cảnh vụ; không phải Nháp/Bị từ chối. — E32.2 — FR-M08-02.01, FR-M08-03.01 |
| E32.2 | SYSTEM | Hệ thống kiểm vai trò/phạm vi đọc và khả năng nhận; dùng hàng chờ ưu tiên giảm dần (max trọng số + 2×số báo cáo), hòa theo vụ mở trước, trả K81 Mở, chưa có người giữ và cho An chọn nhận. Vụ tự nhắm mình/Mod theo quyền bị loại trước khi xem/nhận. — K81 ưu tiên 16 về Hoa MODERATOR; An khác Hoa; chưa giữ — E32.3 — BR-M08-44, BR-M08-46, BR-M08-48, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, BR-M08-06, BR-M08-07 |
| E32.3 | ACT-007 | An chọn Nhận xử lý và mở K81 để điều tra. — Yêu cầu nắm quyền K81 hiện Mở/chưa giữ — E32.4 — FR-M08-03.01, FR-M08-04.01 |
| E32.4 | SYSTEM | Hệ thống kiểm lại quyền/phạm vi và gắn An là người giữ duy nhất nếu vừa nhận; mở hồ sơ điều tra: từng báo cáo/người gửi/lý do/mô tả/ảnh, nội dung và bản lưu đúng vụ, lịch sử đã kết luận, mức cảnh cáo, chỉ số tập trung theo 90×24 h. Hiện danh tính thật cho staff và nhãn Hệ thống (AI) đúng dữ liệu; cập nhật mốc xem vụ của chính An đang giữ. — K81 Mở, holder An; Lan 6/10=0.6, mẫu số dương; Hoa MODERATOR LIGHT; dữ liệu tố cáo không đưa cho Hoa — E32.5 — FR-M08-04.01, FR-M08-04.02, FR-M08-04.03, FR-M08-04.04, FR-M08-04.05, FR-M08-04.06, FR-M08-04.07, FR-M08-04.08, FR-M08-04.09, FR-M08-04.10, BR-M08-11, BR-M08-14, BR-M08-15, BR-M08-19, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, BR-M08-44, BR-M08-46, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09 |
| E32.5 | ACT-007 | An đánh giá không đủ căn cứ, chọn Bác bỏ và nhập lý do để kết luận vụ. — K81 chưa áp biện pháp; lý do=Không đủ căn cứ vi phạm — E32.6 — FR-M08-05.01, FR-M08-05.03, BR-M08-10 |
| E32.6 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Hoa hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-004/E33 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E33.1 | ACT-007 | An yêu cầu giải quyết hoàn chỉnh một vụ báo cáo đối với vụ của chính mình. — target type=post/comment/account; owner=ADM-AN; không phải nhóm — E33.2 — FR-M08-02.01, FR-M08-03.01 |
| E33.2 | SYSTEM | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. — Không trả dữ liệu tố cáo/không áp biện pháp — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

### SC-M08-005

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Thiếu lý do kết luận; quyền giữ/vụ vẫn hợp lệ | E1.1 | FR-M08-05.09, FR-M08-05.01 |
| E2 | system | M2 | Vụ đã được đóng trước xử lý kết luận | E2.1 | FR-M08-05.08 |
| E3 | user-choice | M1 | Mai kết luận Có xử lý sau biện pháp hợp lệ với bài viết | E3.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E4 | user-choice | M1 | Mai kết luận Có xử lý sau biện pháp hợp lệ với bình luận | E4.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E5 | user-choice | M1 | Mai kết luận Có xử lý sau biện pháp hợp lệ với nhóm | E5.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E6 | user-choice | M1 | Mai kết luận Có xử lý sau biện pháp hợp lệ với tài khoản | E6.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E7 | system | M2 | Mai yêu cầu xem/nhận/xử lý vụ nhắm bài, bình luận hoặc tài khoản của chính Mai | E7.1 | FR-M08-02.06, FR-M08-03.07, BR-M08-46 |
| E8 | system | M2 | Mod yêu cầu vụ nhắm bài, bình luận hoặc tài khoản của Mod khác | E8.1 | FR-M08-02.09, FR-M08-03.09, BR-M08-46 |
| E9 | system | M2 | Vụ không do actor giữ tại lúc tác động (do người khác đang giữ hoặc không có vụ liên quan) | E9.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E10 | user-choice | M2 | Quyền giữ đã tự nhả sau đủ 30 phút không hoạt động; K81 vẫn Mở/chưa ai nhận, Mai còn đủ phạm vi và chọn nhận lại | E10.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07, FR-M08-03.01, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-05.01, FR-M08-05.03 |
| E11 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E12 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40, BR-M08-44 |
| E13 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40, BR-M08-44 |
| E14 | system | M1 | ACT-007 — An Admin xử lý vụ về Hoa Mod khác mình; chỉ An thấy/nhận/áp chế tài khi đủ quyền giữ, không target Admin; thay actor, target và người giữ nhất quán. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-05.02, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |
| E15 | system | M1 | ACT-007 — An Admin yêu cầu vụ nhắm post/comment/account của chính An; lệnh cấm tự xử lý vẫn áp, không mở rộng sang nhóm chưa chốt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E15.1 | FR-M08-05.01, FR-M08-05.03, FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

#### SC-M08-005/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống từ chối kết luận thiếu lý do; vụ và các báo cáo vẫn Mở, giữ hiệu ứng hợp lệ đã có. — reason=trống; holder Mai; K81 Mở — E1.2 — FR-M08-05.09 |
| E1.2 | ACT-008 | Mai nhập lý do và gửi lại cùng lựa chọn kết luận. — Bác bỏ, Không đủ căn cứ vi phạm; chưa có biện pháp — M2 — FR-M08-05.01, FR-M08-05.09 |

#### SC-M08-005/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống từ chối kết luận lần hai; giữ kết quả đã lưu, không phát lại sự kiện thành công mới. — K81 Đã xử lý — END:REJECTED — FR-M08-05.08 |

#### SC-M08-005/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-008 | Mai chọn Có xử lý, nhập lý do kết luận và gửi K81. — P81 đã Bị ẩn, đường khiếu nại cho bài; K81 Mở do Mai giữ; lý do=Vi phạm đã xác định, có thể khác lý do reporter — E3.2 — FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11 |
| E3.2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=P81 đã Bị ẩn, đường khiếu nại cho bài; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-005/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-008 | Mai chọn Có xử lý, nhập lý do kết luận và gửi K81. — C81 đã Bị ẩn, không đường khiếu nại cho comment; K81 Mở do Mai giữ; lý do=Vi phạm đã xác định, có thể khác lý do reporter — E4.2 — FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11 |
| E4.2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=C81 đã Bị ẩn, không đường khiếu nại cho comment; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-005/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-008 | Mai chọn Có xử lý, nhập lý do kết luận và gửi K81. — G81 đã Bị ẩn hoặc Bị khóa, Owner Bình nhận chi tiết, không đường khiếu nại cho nhóm; K81 Mở do Mai giữ; lý do=Vi phạm đã xác định, có thể khác lý do reporter — E5.2 — FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11 |
| E5.2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=G81 đã Bị ẩn hoặc Bị khóa, Owner Bình nhận chi tiết, không đường khiếu nại cho nhóm; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-005/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-008 | Mai chọn Có xử lý, nhập lý do kết luận và gửi K81. — Bình đã cảnh cáo hoặc ban, có đường khiếu nại cho chế tài; K81 Mở do Mai giữ; lý do=Vi phạm đã xác định, có thể khác lý do reporter — E6.2 — FR-M08-05.01, FR-M08-05.03, FR-M08-05.11, FR-M08-18.11 |
| E6.2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Có xử lý cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “đã có biện pháp xử lý”; người bị báo cáo (Owner nếu nhóm) nhận lý do/mức xử lý, không nhận danh tính/lý do/mô tả/ảnh tố cáo. Chỉ cảnh cáo, ban, bài ẩn có đường khiếu nại; comment/nhóm ẩn-khóa không có. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Có xử lý; lý do=Vi phạm đã xác định; biện pháp=Bình đã cảnh cáo hoặc ban, có đường khiếu nại cho chế tài; actor Mai; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-005/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-MAI — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46 |

#### SC-M08-005/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-HOA — END:REJECTED — FR-M08-02.09, FR-M08-03.09, BR-M08-46 |

#### SC-M08-005/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. — K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên — END:REJECTED — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |

#### SC-M08-005/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống từ chối yêu cầu theo quyền giữ cũ, cho biết K81 Mở chưa ai giữ; không tự gắn lại Mai hoặc ghi log tự nhả. — lastActivity=T−30 phút; người khác chỉ xem không làm mới mốc; holder=trống — E10.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07 |
| E10.2 | ACT-008 | Mai chọn Nhận xử lý lại K81. — K81 còn Mở/chưa ai giữ; Mai đủ quyền — E10.3 — FR-M08-03.01 |
| E10.3 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/trạng thái/chưa giữ, gắn duy nhất Mai giữ K81, trả đã nhận; không log nhận. — holder=Mai; activity=T — E10.4 — FR-M08-03.01, FR-M08-03.02, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07, BR-M08-08 |
| E10.4 | ACT-008 | Mai chọn Bác bỏ, nhập lý do và gửi kết luận K81. — K81 Mở; holder Mai; Không đủ căn cứ vi phạm; chưa áp biện pháp; quyền vừa nhận lại còn hợp lệ — M2 — FR-M08-05.01, FR-M08-05.03 |

#### SC-M08-005/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | ACT-007 | An chọn Bác bỏ, nhập lý do và gửi kết luận K81. — K81 Mở; holder An; Không đủ căn cứ vi phạm; chưa áp biện pháp — E11.2 — FR-M08-05.01, FR-M08-05.03 |
| E11.2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Bình hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-005/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | ACT-002 | Người yêu cầu chọn kết luận một vụ đang giữ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E12.2 — FR-M08-05.01, FR-M08-05.03 |
| E12.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40, BR-M08-44 |

#### SC-M08-005/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | ACT-001 | Người yêu cầu chọn kết luận một vụ đang giữ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E13.2 — FR-M08-05.01, FR-M08-05.03 |
| E13.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40, BR-M08-44 |

#### SC-M08-005/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | ACT-007 | An chọn Bác bỏ, nhập lý do và gửi kết luận K81. — K81 Mở; holder An; Không đủ căn cứ vi phạm; chưa áp biện pháp — E14.2 — FR-M08-05.01, FR-M08-05.03 |
| E14.2 | SYSTEM | Hệ thống kiểm lại vai trò/phạm vi, vụ Mở, quyền giữ và lý do; lưu kết luận Bác bỏ cùng lý do/người làm/thời điểm, đóng vụ và toàn bộ báo cáo Mở cùng kết quả, ghi nhật ký bất biến. Mọi reporter người dùng chỉ nhận kết quả chung “không phát hiện vi phạm”; không gửi kết quả cho Hoa hoặc mục AI. Trả vụ đã giải quyết; câu chữ thông báo cuối theo thiết kế M07. — K81 và mọi báo cáo Mở→Đã xử lý; kết quả=Bác bỏ; lý do=Không đủ căn cứ vi phạm; biện pháp=không có biện pháp; actor An; thời điểm T — END:SUCCESS — FR-M08-05.01, FR-M08-05.02, FR-M08-05.03, FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.07, FR-M08-05.08, FR-M08-05.09, FR-M08-05.10, FR-M08-05.11, FR-M08-16.01, FR-M08-16.03, FR-M08-16.06, FR-M08-18.11, BR-M08-10, BR-M08-12, BR-M08-13, BR-M08-14, BR-M08-39, BR-M08-40 |

#### SC-M08-005/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | ACT-007 | An yêu cầu kết luận một vụ đang giữ đối với vụ của chính mình. — target type=post/comment/account; owner=ADM-AN; không phải nhóm — E15.2 — FR-M08-05.01, FR-M08-05.03 |
| E15.2 | SYSTEM | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. — Không trả dữ liệu tố cáo/không áp biện pháp — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

### SC-M08-008

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Target chưa HEAVY, số lần hiện tại 0 | E1.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E2 | system | M2 | Target chưa HEAVY, số lần hiện tại 1 | E2.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E3 | system | M2 | Target chưa HEAVY, số lần hiện tại 3 | E3.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E4 | system | M2 | Target chưa HEAVY, số lần hiện tại 4 | E4.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E5 | user-choice | M1 | Mai xác định reporter cố ý báo cáo ác ý trong vụ sau đánh giá con người | E5.1 | FR-M08-10.04, FR-M08-10.05, BR-M08-18, BR-M08-19, FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E6 | user-choice | M1 | Vụ về tài khoản hoặc nhóm, staff chọn cảnh cáo người bị báo cáo/Owner riêng | E6.1 | FR-M08-10.01, FR-M08-10.06, FR-M08-04.10, BR-M08-17, BR-M08-50, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E7 | system | M2 | Mod chọn cảnh cáo Mod khác | E7.1 | FR-M08-10.08, BR-M08-46 |
| E8 | system | M2 | Target là Admin | E8.1 | FR-M08-10.09, BR-M08-46, BR-M08-55 |
| E9 | user-choice | M2 | Bình đã HEAVY; Mai chọn Ban sau khi cảnh cáo mới bị từ chối | E9.1 | FR-M08-10.10, FR-M08-14.11, BR-M08-36, FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E10 | system | M2 | Bình đã HEAVY, Mai không chọn Ban | E10.1 | FR-M08-10.10, FR-M08-14.11, BR-M08-36 |
| E11 | system | M2 | Mai yêu cầu xem/nhận/xử lý vụ nhắm bài, bình luận hoặc tài khoản của chính Mai | E11.1 | FR-M08-02.06, FR-M08-03.07, BR-M08-46 |
| E12 | system | M2 | Mod yêu cầu vụ nhắm bài, bình luận hoặc tài khoản của Mod khác | E12.1 | FR-M08-02.09, FR-M08-03.09, BR-M08-46 |
| E13 | system | M2 | Vụ không do actor giữ tại lúc tác động (do người khác đang giữ hoặc không có vụ liên quan) | E13.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E14 | user-choice | M2 | Quyền giữ đã tự nhả sau đủ 30 phút không hoạt động; K81 vẫn Mở/chưa ai nhận, Mai còn đủ phạm vi và chọn nhận lại | E14.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07, FR-M08-03.01, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-10.01 |
| E15 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E15.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E16 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E16.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53, BR-M08-44 |
| E17 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E17.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53, BR-M08-44 |
| E18 | system | M1 | ACT-007 — An Admin xử lý vụ về Hoa Mod khác mình; chỉ An thấy/nhận/áp chế tài khi đủ quyền giữ, không target Admin; thay actor, target và người giữ nhất quán. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E18.1 | FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |
| E19 | system | M1 | ACT-007 — An Admin yêu cầu vụ nhắm post/comment/account của chính An; lệnh cấm tự xử lý vẫn áp, không mở rộng sang nhóm chưa chốt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E19.1 | FR-M08-10.01, FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |
| E20 | system | M1 | ACT-007 — Ngay cả Admin không được cảnh cáo/ban Admin khác. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E20.1 | FR-M08-10.01, FR-M08-10.09, FR-M08-14.10, BR-M08-46, BR-M08-55 |

#### SC-M08-008/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 0→1, mức mới LIGHT, hạn=T+7×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 1→2, mức mới LIGHT, hạn=T+7×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 3→4, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 4→5, mức mới HEAVY, hạn=T+15×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-008 | Mai chọn cảnh cáo Lan là reporter của K81 vì cố ý báo cáo ác ý và ghi lý do. — Lan USER; hiện 2/LIGHT; chỉ số 6/10 là tham khảo, không đủ tự kết tội; Mai đã đánh giá bằng chứng — E5.2 — FR-M08-10.04, FR-M08-10.05, BR-M08-18, BR-M08-19 |
| E5.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Lan: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-008 | Mai chọn cảnh cáo Bình trong vụ về tài khoản hoặc nhóm và nhập lý do đã xác định. — Bình USER 2/LIGHT; nếu nhóm thì Bình là Owner, Mai khác Owner; K81 Mở do Mai giữ — E6.2 — FR-M08-10.01, FR-M08-10.06, FR-M08-04.10, BR-M08-17, BR-M08-50 |
| E6.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình (người bị báo cáo hoặc Owner): số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống từ chối cảnh cáo Mod; chỉ Admin được quyết đúng quyền, không tăng số lần. — actor Mai MODERATOR; target MOD-HOA — END:REJECTED — FR-M08-10.08, BR-M08-46 |

#### SC-M08-008/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống từ chối cảnh cáo Admin với mọi người thao tác. — target U-ADMIN — END:REJECTED — FR-M08-10.09, BR-M08-46, BR-M08-55 |

#### SC-M08-008/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống từ chối tăng cảnh cáo, đánh dấu yêu cầu ban trên K81 và trả lựa chọn để con người cân nhắc; không tự ban. — Bình 5/HEAVY, giữ 5; K81 Mai giữ; không có ban Đang hiệu lực — E9.2 — FR-M08-10.10, FR-M08-14.11, BR-M08-36 |
| E9.2 | ACT-008 | Mai chọn Ban trong K81 và nhập lý do tái phạm. — Bình USER; lịch sử 0; kiểm lại quyền giữ khi ban — E9.3 — FR-M08-14.01 |
| E9.3 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-008/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống từ chối cảnh cáo mới, giữ số lần hiện hành và đánh dấu yêu cầu ban; không có ban khi con người chưa quyết. — Bình 5 hoặc 6/HEAVY; K81 vẫn Mở; quyền Ban là quyết định riêng — END:REJECTED — FR-M08-10.10, FR-M08-14.11, BR-M08-36 |

#### SC-M08-008/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-MAI — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46 |

#### SC-M08-008/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-HOA — END:REJECTED — FR-M08-02.09, FR-M08-03.09, BR-M08-46 |

#### SC-M08-008/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | SYSTEM | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. — K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên — END:REJECTED — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |

#### SC-M08-008/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | SYSTEM | Hệ thống từ chối yêu cầu theo quyền giữ cũ, cho biết K81 Mở chưa ai giữ; không tự gắn lại Mai hoặc ghi log tự nhả. — lastActivity=T−30 phút; người khác chỉ xem không làm mới mốc; holder=trống — E14.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07 |
| E14.2 | ACT-008 | Mai chọn Nhận xử lý lại K81. — K81 còn Mở/chưa ai giữ; Mai đủ quyền — E14.3 — FR-M08-03.01 |
| E14.3 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/trạng thái/chưa giữ, gắn duy nhất Mai giữ K81, trả đã nhận; không log nhận. — holder=Mai; activity=T — E14.4 — FR-M08-03.01, FR-M08-03.02, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07, BR-M08-08 |
| E14.4 | ACT-008 | Mai chọn cảnh cáo Bình trong K81 và nhập lý do. — target=U-BINH USER; 2/LIGHT; reason=Quấy rối; quyền vừa nhận lại còn hợp lệ — M2 — FR-M08-10.01 |

#### SC-M08-008/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | ACT-007 | An chọn cảnh cáo Bình trong K81 và nhập lý do. — target=U-BINH USER; 2/LIGHT; reason=Quấy rối — E15.2 — FR-M08-10.01 |
| E15.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do An ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=An; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E16 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E16.1 | ACT-002 | Người yêu cầu chọn cảnh cáo người vi phạm được xác định trong vụ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E16.2 — FR-M08-10.01 |
| E16.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53, BR-M08-44 |

#### SC-M08-008/E17 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E17.1 | ACT-001 | Người yêu cầu chọn cảnh cáo người vi phạm được xác định trong vụ. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E17.2 — FR-M08-10.01 |
| E17.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53, BR-M08-44 |

#### SC-M08-008/E18 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E18.1 | ACT-007 | An chọn cảnh cáo Hoa trong K81 và nhập lý do. — target=MOD-HOA MODERATOR; 2/LIGHT; reason=Quấy rối — E18.2 — FR-M08-10.01 |
| E18.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, actor An là Admin, target Hoa là Mod khác An và không phải Admin và chưa HEAVY; ghi cảnh cáo do An ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Hoa: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=An; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-008/E19 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E19.1 | ACT-007 | An yêu cầu cảnh cáo người vi phạm được xác định trong vụ đối với vụ của chính mình. — target type=post/comment/account; owner=ADM-AN; không phải nhóm — E19.2 — FR-M08-10.01 |
| E19.2 | SYSTEM | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. — Không trả dữ liệu tố cáo/không áp biện pháp — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

#### SC-M08-008/E20 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E20.1 | ACT-007 | An chọn cảnh cáo Admin khác. — target=ADM-BAO ADMIN — E20.2 — FR-M08-10.01 |
| E20.2 | SYSTEM | Hệ thống từ chối chế tài Admin; không tăng cảnh cáo/tạo ban hoặc thu hồi role. — Admin miễn cảnh cáo/ban — END:REJECTED — FR-M08-10.09, FR-M08-14.10, BR-M08-46, BR-M08-55 |

### SC-M08-010

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Lệnh Ban với 1 ban trước được tính, không có ban Đang hiệu lực | E1.1 | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E2 | system | M2 | Lệnh Ban với 2 ban trước được tính, không có ban Đang hiệu lực | E2.1 | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E3 | user-choice | M1 | Người giữ chọn Ban vĩnh viễn thay Ban | E3.1 | FR-M08-14.02, FR-M08-14.01, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E4 | system | M2 | Mod chọn ban Mod khác | E4.1 | FR-M08-14.09, BR-M08-46 |
| E5 | system | M2 | Target là Admin | E5.1 | FR-M08-14.10, BR-M08-46, BR-M08-55 |
| E6 | user-choice | M2 | Target đang có ban Đang hiệu lực, Mai muốn thay bằng ban vĩnh viễn | E6.1 | FR-M08-14.13, BR-M08-52, FR-M08-15.01, FR-M08-15.05, FR-M08-15.02, FR-M08-16.05, BR-M08-34, BR-M08-38, FR-M10-06.02, FR-M08-14.02, FR-M08-14.01, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.14, BR-M08-33, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53, FR-M10-06.01 |
| E7 | system | M2 | Target có ban Đang hiệu lực và không chọn gỡ trước | E7.1 | FR-M08-14.13, BR-M08-52 |
| E8 | system | M2 | Mai yêu cầu xem/nhận/xử lý vụ nhắm bài, bình luận hoặc tài khoản của chính Mai | E8.1 | FR-M08-02.06, FR-M08-03.07, BR-M08-46 |
| E9 | system | M2 | Mod yêu cầu vụ nhắm bài, bình luận hoặc tài khoản của Mod khác | E9.1 | FR-M08-02.09, FR-M08-03.09, BR-M08-46 |
| E10 | system | M2 | Vụ không do actor giữ tại lúc tác động (do người khác đang giữ hoặc không có vụ liên quan) | E10.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E11 | user-choice | M2 | Quyền giữ đã tự nhả sau đủ 30 phút không hoạt động; K81 vẫn Mở/chưa ai nhận, Mai còn đủ phạm vi và chọn nhận lại | E11.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07, FR-M08-03.01, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-14.01 |
| E12 | user-choice | M1 | Vụ từ đầu về nhóm G81, Mai chọn Ban Owner Bình USER riêng với biện pháp nhóm | E12.1 | FR-M08-04.10, FR-M08-14.01, BR-M08-48, BR-M08-50, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-52, BR-M08-53, FR-M10-06.01, FR-M11-11.01, FR-M11-11.05, FR-M11-11.06, FR-M11-11.07 |
| E13 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E14 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01, BR-M08-44 |
| E15 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E15.1 | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01, BR-M08-44 |
| E16 | system | M1 | ACT-007 — An Admin xử lý vụ về Hoa Mod khác mình; chỉ An thấy/nhận/áp chế tài khi đủ quyền giữ, không target Admin; thay actor, target và người giữ nhất quán. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E16.1 | FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |
| E17 | system | M1 | ACT-007 — An Admin yêu cầu vụ nhắm post/comment/account của chính An; lệnh cấm tự xử lý vẫn áp, không mở rộng sang nhóm chưa chốt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E17.1 | FR-M08-14.01, FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |
| E18 | system | M1 | ACT-007 — Ngay cả Admin không được cảnh cáo/ban Admin khác. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E18.1 | FR-M08-14.01, FR-M08-10.09, FR-M08-14.10, BR-M08-46, BR-M08-55 |

#### SC-M08-010/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban; số ban trước tính được=1; thời hạn=90×24 h; bắt đầu T; account→BANNED; K81 Mở — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-010/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban; số ban trước tính được=2; thời hạn=vĩnh viễn; bắt đầu T; account→BANNED; K81 Mở — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-010/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-008 | Mai chọn Ban vĩnh viễn Bình trong K81 và nhập lý do. — Lịch sử được tính 0; không có ban Đang hiệu lực; lựa chọn thủ công — E3.2 — FR-M08-14.02 |
| E3.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Áp Ban vĩnh viễn thủ công, bỏ leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban vĩnh viễn; số ban trước tính được=0; thời hạn=vĩnh viễn; bắt đầu T; account→BANNED; K81 Mở — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-010/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống từ chối ban Mod bởi Mod; không ghi ban hoặc thu hồi vai trò. — actor Mai MODERATOR, target MOD-HOA — END:REJECTED — FR-M08-14.09, BR-M08-46 |

#### SC-M08-010/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống từ chối ban Admin, kể cả lệnh Ban vĩnh viễn. — target U-ADMIN — END:REJECTED — FR-M08-14.10, BR-M08-46, BR-M08-55 |

#### SC-M08-010/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống từ chối ban chồng, cho biết phải gỡ ban cũ trước rồi mới thực hiện Ban vĩnh viễn nếu vẫn đủ quyền giữ vụ. — B80 Đang hiệu lực, ban tạm; K81 do Mai giữ — E6.2 — FR-M08-14.13, BR-M08-52 |
| E6.2 | ACT-008 | Mai chọn Gỡ ban B80 trực tiếp. — B80 Đang hiệu lực; không cần vụ cho riêng gỡ ban — E6.3 — FR-M08-15.01, FR-M08-15.05 |
| E6.3 | SYSTEM | Hệ thống kiểm staff/ban hiện tại, chuyển B80 Đã gỡ, account ACTIVE; giữ lịch sử, không khôi phục Mod; ghi log và sự kiện app+email, trả đã gỡ. — B80 Đã gỡ vẫn tính lịch sử; account ACTIVE — E6.4 — FR-M08-15.01, FR-M08-15.02, FR-M08-15.05, FR-M08-16.05, BR-M08-34, BR-M08-38, FR-M10-06.02 |
| E6.4 | ACT-008 | Mai chọn Ban vĩnh viễn trong K81 và nhập lý do. — K81 vẫn Mở và do Mai giữ; không còn ban Đang hiệu lực; B80 tính lịch sử — E6.5 — FR-M08-14.02 |
| E6.5 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Áp Ban vĩnh viễn thủ công, bỏ leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban vĩnh viễn; số ban trước tính được=1; thời hạn=vĩnh viễn; bắt đầu T; account→BANNED; K81 Mở — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-010/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống từ chối tạo ban thứ hai; giữ ban hiện tại và tài khoản BANNED. — B80 Đang hiệu lực; không có quyết định gỡ — END:REJECTED — FR-M08-14.13, BR-M08-52 |

#### SC-M08-010/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-MAI — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46 |

#### SC-M08-010/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-HOA — END:REJECTED — FR-M08-02.09, FR-M08-03.09, BR-M08-46 |

#### SC-M08-010/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. — K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên — END:REJECTED — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |

#### SC-M08-010/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | SYSTEM | Hệ thống từ chối yêu cầu theo quyền giữ cũ, cho biết K81 Mở chưa ai giữ; không tự gắn lại Mai hoặc ghi log tự nhả. — lastActivity=T−30 phút; người khác chỉ xem không làm mới mốc; holder=trống — E11.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07 |
| E11.2 | ACT-008 | Mai chọn Nhận xử lý lại K81. — K81 còn Mở/chưa ai giữ; Mai đủ quyền — E11.3 — FR-M08-03.01 |
| E11.3 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/trạng thái/chưa giữ, gắn duy nhất Mai giữ K81, trả đã nhận; không log nhận. — holder=Mai; activity=T — E11.4 — FR-M08-03.01, FR-M08-03.02, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07, BR-M08-08 |
| E11.4 | ACT-008 | Mai chọn Ban Bình trong K81, nhập lý do vi phạm. — command=Ban; target=U-BINH; reason=Tái phạm đã xác định; số ban trước 0; quyền vừa nhận lại còn hợp lệ — M2 — FR-M08-14.01 |

#### SC-M08-010/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | ACT-008 | Mai chọn Ban Owner Bình trong vụ K81 về nhóm G81 và nhập lý do vi phạm đã đánh giá. — K81 Mở do Mai giữ; Owner Bình USER khác Mai, không Admin, không có ban hiệu lực; lịch sử 0; nhóm không tự bị ẩn/khóa từ Ban; G81 có Group Mod Thảo thâm niên dài nhất từ 01/09/2026 — E12.2 — FR-M08-04.10, FR-M08-14.01, BR-M08-48, BR-M08-50 |
| E12.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. M11 đồng thời chuyển ngay Owner từ Bình sang Group Mod Thảo có thâm niên dài nhất, giữ Bình làm Member và phát sự kiện app cho Owner mới; không tự kết luận K81. — Bình (Owner); lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở; Owner G81 Bình→Thảo; Bình BANNED/Member; K81 Mở, phần kết luận khi Owner đổi còn GAP006 — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01, FR-M11-11.01, FR-M11-11.05, FR-M11-11.06, FR-M11-11.07 |

#### SC-M08-010/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | ACT-007 | An chọn Ban Bình trong K81, nhập lý do vi phạm. — command=Ban; target=U-BINH; reason=Tái phạm đã xác định; số ban trước 0 — E13.2 — FR-M08-14.01 |
| E13.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Bình; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-010/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | ACT-002 | Người yêu cầu chọn ban người vi phạm trong vụ theo quyết định con người. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E14.2 — FR-M08-14.01 |
| E14.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01, BR-M08-44 |

#### SC-M08-010/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | ACT-001 | Người yêu cầu chọn ban người vi phạm trong vụ theo quyết định con người. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E15.2 — FR-M08-14.01 |
| E15.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01, BR-M08-44 |

#### SC-M08-010/E16 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E16.1 | ACT-007 | An chọn Ban Hoa trong K81, nhập lý do vi phạm. — command=Ban; target=MOD-HOA; reason=Tái phạm đã xác định; số ban trước 0 — E16.2 — FR-M08-14.01 |
| E16.2 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Admin, Mod chỉ do Admin xử lý và không có ban Đang hiệu lực. Đếm lịch sử mọi ban từng hiệu lực, gồm đã gỡ/vĩnh viễn thủ công, loại Bị lật; áp thời hạn leo thang. Ghi ban Đang hiệu lực với lý do/người làm/mốc bắt đầu, đặt account BANNED; nếu target là Mod thì thu hồi vai trò về USER. Ghi log, phát sự kiện app+email lý do/đường khiếu nại, trả đã ban; không reset cảnh cáo/thử thách hoặc tự đóng vụ. — Hoa; lệnh=Ban; số ban trước tính được=0; thời hạn=30×24 h; bắt đầu T; account→BANNED; K81 Mở; Hoa MODERATOR→USER ngay, không khôi phục role khi gỡ/hết hạn — END:SUCCESS — FR-M08-14.01, FR-M08-14.02, FR-M08-14.03, FR-M08-14.04, FR-M08-14.05, FR-M08-14.06, FR-M08-14.07, FR-M08-14.08, FR-M08-14.09, FR-M08-14.10, FR-M08-14.11, FR-M08-14.12, FR-M08-14.13, FR-M08-14.14, BR-M08-33, BR-M08-34, BR-M08-35, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-52, BR-M08-53, FR-M10-06.01 |

#### SC-M08-010/E17 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E17.1 | ACT-007 | An yêu cầu ban người vi phạm trong vụ theo quyết định con người đối với vụ của chính mình. — target type=post/comment/account; owner=ADM-AN; không phải nhóm — E17.2 — FR-M08-14.01 |
| E17.2 | SYSTEM | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. — Không trả dữ liệu tố cáo/không áp biện pháp — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

#### SC-M08-010/E18 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E18.1 | ACT-007 | An chọn Ban vĩnh viễn Admin khác. — target=ADM-BAO ADMIN — E18.2 — FR-M08-14.01 |
| E18.2 | SYSTEM | Hệ thống từ chối chế tài Admin; không tăng cảnh cáo/tạo ban hoặc thu hồi role. — Admin miễn cảnh cáo/ban — END:REJECTED — FR-M08-10.09, FR-M08-14.10, BR-M08-46, BR-M08-55 |

### SC-M08-013

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Nhóm đang Bị khóa, đây là vụ báo cáo sau | E1.1 | FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.08, BR-M08-50 |
| E2 | system | M2 | Nhóm đã Bị ẩn | E2.1 | FR-M08-18.09, BR-M08-50 |
| E3 | system | M2 | Vụ không do actor giữ tại lúc tác động (do người khác đang giữ hoặc không có vụ liên quan) | E3.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E4 | user-choice | M2 | Quyền giữ đã tự nhả sau đủ 30 phút không hoạt động; K81 vẫn Mở/chưa ai nhận, Mai còn đủ phạm vi và chọn nhận lại | E4.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07, FR-M08-03.01, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-18.01 |
| E5 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |
| E6 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |
| E7 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

#### SC-M08-013/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm quyền giữ K81/vụ sau và trạng thái, cho Ẩn G81 đang Bị khóa; chuyển Bị ẩn, ẩn mọi nội dung với mọi người kể cả Owner/thành viên, giữ dữ liệu/log và trả đã ẩn. Không có bỏ ẩn, không đóng vụ hoặc tự phạt Owner. — G81 Bị khóa→Bị ẩn; K81 là vụ sau, Mở do Mai giữ — END:SUCCESS — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.08, BR-M08-50 |

#### SC-M08-013/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống từ chối ẩn lại hoặc khóa nhóm Bị ẩn; giữ trạng thái Bị ẩn, không cung cấp bỏ ẩn. — G81 Bị ẩn — END:REJECTED — FR-M08-18.09, BR-M08-50 |

#### SC-M08-013/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. — K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên — END:REJECTED — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |

#### SC-M08-013/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống từ chối yêu cầu theo quyền giữ cũ, cho biết K81 Mở chưa ai giữ; không tự gắn lại Mai hoặc ghi log tự nhả. — lastActivity=T−30 phút; người khác chỉ xem không làm mới mốc; holder=trống — E4.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07 |
| E4.2 | ACT-008 | Mai chọn Nhận xử lý lại K81. — K81 còn Mở/chưa ai giữ; Mai đủ quyền — E4.3 — FR-M08-03.01 |
| E4.3 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/trạng thái/chưa giữ, gắn duy nhất Mai giữ K81, trả đã nhận; không log nhận. — holder=Mai; activity=T — E4.4 — FR-M08-03.01, FR-M08-03.02, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07, BR-M08-08 |
| E4.4 | ACT-008 | Mai chọn Ẩn nhóm G81 trong K81. — G81 Bình thường; lý do=Nội dung người lớn đã xác định; quyền vừa nhận lại còn hợp lệ — M2 — FR-M08-18.01 |

#### SC-M08-013/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-007 | An chọn Ẩn nhóm G81 trong K81. — G81 Bình thường; lý do=Nội dung người lớn đã xác định — E5.2 — FR-M08-18.01 |
| E5.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị ẩn, ẩn nhóm và toàn bộ nội dung với mọi người kể cả Owner/thành viên, giữ dữ liệu và không có bỏ ẩn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. — G81 Bình thường→Bị ẩn; K81 Mở do An giữ; Owner Bình USER, An khác Owner — END:SUCCESS — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

#### SC-M08-013/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-002 | Người yêu cầu chọn ẩn nhóm vi phạm và toàn bộ nội dung của nhóm. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E6.2 — FR-M08-18.01 |
| E6.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

#### SC-M08-013/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | ACT-001 | Người yêu cầu chọn ẩn nhóm vi phạm và toàn bộ nội dung của nhóm. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E7.2 — FR-M08-18.01 |
| E7.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

### SC-M08-014

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Nhóm đã Bị ẩn | E1.1 | FR-M08-18.09, BR-M08-50 |
| E2 | system | M2 | Vụ không do actor giữ tại lúc tác động (do người khác đang giữ hoặc không có vụ liên quan) | E2.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E3 | user-choice | M2 | Quyền giữ đã tự nhả sau đủ 30 phút không hoạt động; K81 vẫn Mở/chưa ai nhận, Mai còn đủ phạm vi và chọn nhận lại | E3.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07, FR-M08-03.01, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-18.04 |
| E4 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M08-18.04, FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |
| E5 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M08-18.04, FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |
| E6 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M08-18.04, FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

#### SC-M08-014/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống từ chối ẩn lại hoặc khóa nhóm Bị ẩn; giữ trạng thái Bị ẩn, không cung cấp bỏ ẩn. — G81 Bị ẩn — END:REJECTED — FR-M08-18.09, BR-M08-50 |

#### SC-M08-014/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. — K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên — END:REJECTED — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |

#### SC-M08-014/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống từ chối yêu cầu theo quyền giữ cũ, cho biết K81 Mở chưa ai giữ; không tự gắn lại Mai hoặc ghi log tự nhả. — lastActivity=T−30 phút; người khác chỉ xem không làm mới mốc; holder=trống — E3.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-16.07 |
| E3.2 | ACT-008 | Mai chọn Nhận xử lý lại K81. — K81 còn Mở/chưa ai giữ; Mai đủ quyền — E3.3 — FR-M08-03.01 |
| E3.3 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/trạng thái/chưa giữ, gắn duy nhất Mai giữ K81, trả đã nhận; không log nhận. — holder=Mai; activity=T — E3.4 — FR-M08-03.01, FR-M08-03.02, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07, BR-M08-08 |
| E3.4 | ACT-008 | Mai chọn Khóa nhóm G81 trong K81. — G81 Bình thường; reason=Vi phạm đã xác định; quyền vừa nhận lại còn hợp lệ — M2 — FR-M08-18.04 |

#### SC-M08-014/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-007 | An chọn Khóa nhóm G81 trong K81. — G81 Bình thường; reason=Vi phạm đã xác định — E4.2 — FR-M08-18.04 |
| E4.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/còn giữ vụ nhóm và trạng thái cho phép; chuyển nhóm Bị khóa; vẫn đọc theo Public/Private và giữ bookmark/báo cáo, chặn đầy đủ thao tác tại D-LOCK với mọi người kể cả Owner/Group Mod. Member/Group Mod vẫn tự rời, Owner không tự rời; hệ thống vẫn tự chuyển Owner khi mất quyền ngoài ý muốn. Ghi log và trả biện pháp đã áp; không tự cảnh cáo/ban Owner hoặc đóng vụ. — G81 Bình thường→Bị khóa; K81 Mở do An giữ; Owner Bình USER, An khác Owner — END:SUCCESS — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

#### SC-M08-014/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-002 | Người yêu cầu chọn khóa hoạt động một nhóm vi phạm. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E5.2 — FR-M08-18.04 |
| E5.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

#### SC-M08-014/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-001 | Người yêu cầu chọn khóa hoạt động một nhóm vi phạm. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E6.2 — FR-M08-18.04 |
| E6.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-18.01, FR-M08-18.02, FR-M08-18.03, FR-M08-18.04, FR-M08-18.05, FR-M08-18.06, FR-M08-18.07, FR-M08-18.08, FR-M08-18.09, FR-M08-18.10, BR-M08-44, BR-M08-48, BR-M08-50, BR-M11-28 |

## 10. AUT và rule đầu vào

### AUT-M08-006


**UC chính liên quan:** UC-M08-025.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | Thao tác cảnh cáo/bỏ AI, ban/gỡ ban, ẩn nội dung, kết luận vụ, ẩn/khóa/mở khóa nhóm hoặc sự kiện Tag/Topic được liệt kê từ M05. |
| Điều kiện/trạng thái trước | Một thao tác thuộc BR-M08-39 có người làm, loại, đối tượng, lý do, thời điểm; không phải nhận/tự nhả vụ. |
| Hành vi | Ghi một dòng gồm người làm Mod/Admin/AI, loại thao tác, đối tượng, lý do, thời điểm. Ghi thao tác M05 vô hiệu/kích hoạt Tag, đổi Topic/Tag trên bài người khác. Thao tác Admin còn thuộc nhật ký Admin M10 song song theo owner. |
| Kết quả/trạng thái sau | Mọi dòng giữ vĩnh viễn, không sửa/xóa. Người làm DELETED hiển thị [Người dùng đã xóa], vẫn tra qua username; UC-M08-017 giới hạn phạm vi đọc. |
| Quy tắc dữ liệu/ngoại lệ | Không tự ghi nhận/tự nhả vụ, không thêm loại log không được nguồn liệt kê; nhật ký quyết định AI thô thuộc M13, không thay nhau. Không chốt cơ chế giao dịch/rollback hay định dạng lưu trữ. |
| Nguồn | FR-M08-16, BR-M08-39, BR-M08-40, FR-M01-12.10, FR-M10-14.03 |



### AUT-M08-007


**UC chính liên quan:** UC-M08-021.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | Vụ được kết luận, AI ẩn comment, cảnh cáo, ban hoặc gỡ ban được thực hiện. |
| Điều kiện/trạng thái trước | Có sự kiện/người nhận/kết quả từ M08; M07 sở hữu kênh giao, M09 sở hữu đường khiếu nại và thông báo gộp AI từ chối+cảnh cáo. |
| Hành vi | Kết luận vụ: mọi reporter là User nhận cùng kết quả chung Có xử lý→đã có biện pháp xử lý, Bác bỏ→không phát hiện vi phạm; không biết mức xử lý, mục AI không có người nhận reporter. Chỉ Có xử lý báo người bị báo cáo lý do/mức xử lý, nhóm gửi Owner; Bác bỏ không báo họ. Danh tính reporter/lý do họ chọn/mô tả/chứng cứ không lộ cho người bị báo cáo. |
| Kết quả/trạng thái sau | Cảnh cáo/ban/bài bị ẩn kèm đường khiếu nại; comment ẩn/nhóm ẩn-khóa không có đường này. Cảnh cáo chỉ app; ban/gỡ ban app+email; AI ẩn comment chỉ app theo nguồn. Không dùng luồng thông báo để cấp quyền xem đối tượng ngoài M03/M04/M11. |
| Quy tắc dữ liệu/ngoại lệ | Giữ tách sự kiện tại thao tác cảnh cáo/ban và kết luận vụ theo FR; không tự thêm quy tắc gộp khử trùng ngoài trường hợp M09 đã chốt. Câu chữ kết quả chung chốt ở thiết kế; M07 lọc người nhận/kênh theo quy định của nó. |
| Nguồn | FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.10, FR-M08-05.11, FR-M08-08.07, FR-M08-09.05, FR-M08-10.03, FR-M08-14.04, FR-M08-15.02, FR-M08-18.11, BR-M08-12, BR-M08-13, BR-M08-14 |



### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|
| FR-M08-02.01 | Khi Mod hoặc Admin mở hàng chờ báo cáo, hệ thống phải hiển thị mọi vụ đang Mở, gồm cả vụ do AI tạo, xếp theo điểm ưu tiên từ cao xuống thấp (BR-M08-06, BR-M08-07). |
| FR-M08-02.02 | Hệ thống phải đánh dấu trong hàng chờ các vụ đang được giữ. |
| FR-M08-02.03 | Hệ thống phải giữ vụ trong hàng chờ cho tới khi vụ được kết luận, không đặt hạn xử lý. |
| FR-M08-02.04 | Nếu người mở hàng chờ không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-02.05 | Trong khi công tắc AI tổng hoặc công tắc Moderation tắt, hệ thống phải vẫn cho Mod, Admin xử lý các vụ trong hàng chờ báo cáo. |
| FR-M08-02.06 | Hệ thống phải không hiển thị cho một Mod hoặc Admin các vụ nhắm vào bài viết, bình luận hoặc tài khoản của chính người đó (BR-M08-46). |
| FR-M08-02.07 | Nếu hai vụ có cùng điểm ưu tiên, hệ thống phải xếp vụ mở trước đứng trước (BR-M08-07). |
| FR-M08-02.08 | Hệ thống phải đánh dấu trong hàng chờ các vụ là yêu cầu ban (BR-M08-36). |
| FR-M08-02.09 | Hệ thống phải chỉ hiển thị cho Admin các vụ nhắm vào bài viết, bình luận hoặc tài khoản của một Mod, không hiển thị cho các Mod khác (BR-M08-46). |
| FR-M08-03.01 | Khi Mod hoặc Admin chọn "Nhận xử lý" một vụ Mở chưa ai giữ, hệ thống phải ghi người đó là người giữ vụ. |
| FR-M08-03.02 | Nếu vụ đang được người khác giữ, hệ thống phải từ chối "Nhận xử lý" (BR-M08-08). |
| FR-M08-03.03 | Nếu người không giữ vụ thực hiện thao tác xử lý (ẩn, cảnh cáo, ban, kết luận) trên một vụ, hệ thống phải từ chối thao tác đó (BR-M08-08). |
| FR-M08-03.04 | Khi người giữ không có thao tác nào trên vụ trong 30 phút, hệ thống phải nhả vụ về trạng thái chưa ai giữ (BR-M08-09). |
| FR-M08-03.05 | Nếu vụ đã được kết luận, hệ thống phải từ chối "Nhận xử lý". |
| FR-M08-03.06 | Nếu người chọn "Nhận xử lý" không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-03.07 | Nếu một Mod hoặc Admin chọn "Nhận xử lý" một vụ nhắm vào bài viết, bình luận hoặc tài khoản của chính mình, hệ thống phải từ chối (BR-M08-46). |
| FR-M08-03.08 | Hệ thống phải tính 30 phút không thao tác từ thao tác cuối của người giữ trên vụ: mở xem vụ, ẩn nội dung, cảnh cáo, ban, kết luận (BR-M08-09). |
| FR-M08-03.09 | Nếu một Mod chọn "Nhận xử lý" một vụ nhắm vào bài viết, bình luận hoặc tài khoản của một Mod khác, hệ thống phải từ chối (BR-M08-46). |
| FR-M08-04.01 | Khi Mod hoặc Admin mở một vụ, hệ thống phải hiển thị từng báo cáo trong vụ với người báo cáo, lý do, mô tả và bằng chứng. |
| FR-M08-04.02 | Khi Mod hoặc Admin mở một vụ, hệ thống phải hiển thị đối tượng bị báo cáo, kể cả khi bài viết, bình luận đó đã bị tác giả xóa, đã xóa hẳn hoặc đang Tự ẩn (BR-M08-15). |
| FR-M08-04.03 | Khi Mod hoặc Admin mở một vụ, hệ thống phải hiển thị lịch sử báo cáo của đối tượng: các vụ đã kết luận trước đó và kết luận của chúng (BR-M08-11). |
| FR-M08-04.04 | Khi Mod hoặc Admin mở một vụ, hệ thống phải hiển thị chỉ số tập trung của từng người báo cáo trong vụ, tính cho đối tượng của vụ đó (BR-M08-19). |
| FR-M08-04.05 | Khi Mod hoặc Admin mở một vụ, hệ thống phải hiển thị mức cảnh cáo hiện tại của người bị báo cáo. |
| FR-M08-04.06 | Nếu đối tượng là bài đăng ẩn danh hoặc của tác giả đang DEACTIVATED, hệ thống phải hiển thị danh tính thật của tác giả cho Mod, Admin. |
| FR-M08-04.07 | Hệ thống phải không cho Mod, Admin xem nội dung đã xóa, tự ẩn, đã xóa hẳn của người khác ngoài vụ, lịch sử báo cáo và khiếu nại liên quan tới chính nội dung đó (BR-M08-15). |
| FR-M08-04.08 | Nếu người mở vụ không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-04.09 | Khi vụ có mục do AI tạo, hệ thống phải hiển thị người báo cáo của mục đó là "Hệ thống (AI)" và lý do là nhóm vi phạm AI phát hiện (BR-M08-49). |
| FR-M08-04.10 | Khi đối tượng là một nhóm, hệ thống phải hiển thị Owner của nhóm là người bị báo cáo (BR-M08-50). |
| FR-M08-05.01 | Khi người giữ vụ kết luận Có xử lý hoặc Bác bỏ kèm lý do kết luận, hệ thống phải chuyển vụ sang Đã xử lý và lưu kết luận, lý do kết luận, người kết luận, thời điểm kết luận. |
| FR-M08-05.02 | Khi vụ chuyển sang Đã xử lý, hệ thống phải chuyển mọi báo cáo Mở trong vụ sang Đã xử lý với kết luận của vụ (BR-M08-10). |
| FR-M08-05.03 | Hệ thống phải cho lý do kết luận khác với lý do người báo cáo đã chọn. |
| FR-M08-05.04 | Khi vụ chuyển sang Đã xử lý, hệ thống phải gửi cho mọi người báo cáo là người dùng trong vụ cùng một kết quả chung theo BR-M08-12 (qua M07). |
| FR-M08-05.05 | Khi vụ được kết luận Có xử lý, hệ thống phải gửi cho người bị báo cáo thông báo gồm lý do kết luận và mức xử lý (BR-M08-13, qua M07). |
| FR-M08-05.06 | Hệ thống phải không cho người bị báo cáo thấy danh tính người báo cáo, lý do họ chọn, mô tả và bằng chứng (BR-M08-14). |
| FR-M08-05.07 | Nếu người kết luận khác người đang giữ vụ, hệ thống phải từ chối kết luận (BR-M08-08). |
| FR-M08-05.08 | Nếu vụ đã ở Đã xử lý, hệ thống phải từ chối kết luận lại. |
| FR-M08-05.09 | Nếu người giữ vụ kết luận mà không nhập lý do kết luận, hệ thống phải từ chối kết luận. |
| FR-M08-05.10 | Khi vụ được kết luận Bác bỏ, hệ thống phải không gửi thông báo cho người bị báo cáo (BR-M08-13). |
| FR-M08-05.11 | Khi thông báo cho người bị báo cáo về một cảnh cáo, một ban hoặc một bài viết bị ẩn, hệ thống phải kèm đường dẫn khiếu nại (M09); với bình luận bị ẩn, nhóm bị ẩn hoặc bị khóa thì không kèm (BR-M08-13). |
| FR-M08-06.01 | Khi Mod hoặc Admin đang giữ vụ ẩn bài viết của vụ, hệ thống phải chuyển trạng thái kiểm duyệt của bài sang Bị ẩn (BR-M08-16). |
| FR-M08-06.02 | Khi Mod hoặc Admin đang giữ vụ ẩn bình luận của vụ, hệ thống phải chuyển trạng thái kiểm duyệt của bình luận sang Bị ẩn (BR-M08-16). |
| FR-M08-06.03 | Hệ thống phải không cho Mod, Admin xóa bài viết, bình luận của người khác (BR-M08-16). |
| FR-M08-06.04 | Nếu người ẩn không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-06.05 | Nếu bài viết, bình luận đã ở trạng thái Bị ẩn, hệ thống phải từ chối ẩn lại. |
| FR-M08-06.06 | Nếu Mod, Admin ẩn bài viết, bình luận ngoài một vụ mình đang giữ, hệ thống phải từ chối (BR-M08-48). |
| FR-M08-07.01 | Khi Mod hoặc Admin xét một bài viết Bị gắn cờ và giữ bài, hệ thống phải chuyển bài về trạng thái kiểm duyệt Bình thường. |
| FR-M08-07.02 | Khi Mod hoặc Admin xét một bài viết Bị gắn cờ và ẩn bài, hệ thống phải chuyển bài sang Bị ẩn. |
| FR-M08-07.03 | Khi Mod hoặc Admin xét một bình luận bị AI ẩn với điểm quét từ 0,5 đến dưới 0,9 và kết luận không vi phạm, hệ thống phải chuyển bình luận về Bình thường. |
| FR-M08-07.04 | Khi Mod hoặc Admin xét một bình luận bị AI ẩn với điểm quét từ 0,5 đến dưới 0,9 và kết luận vi phạm, hệ thống phải giữ bình luận ở Bị ẩn. |
| FR-M08-07.05 | Khi Mod hoặc Admin xét nội dung có điểm quét từ 0,5 đến dưới 0,9, hệ thống phải cho Mod, Admin quyết có cảnh cáo tác giả hay không (BR-M08-23). |
| FR-M08-07.06 | Hệ thống phải hiển thị nội dung bị gắn cờ của người khác cho Mod, Admin khi xét. |
| FR-M08-07.07 | Nếu nội dung không còn ở trạng thái chờ xét, hệ thống phải từ chối thao tác xét. |
| FR-M08-07.08 | Nếu người xét không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-07.09 | Khi một bài viết chuyển sang Bị gắn cờ sau khi quét lại (M03), hệ thống phải thêm một mục do "Hệ thống (AI)" tạo vào vụ đang Mở của bài, hoặc mở vụ mới nếu bài không có vụ Mở (BR-M08-49). |
| FR-M08-07.10 | Hệ thống phải không đổi trạng thái kiểm duyệt của bài viết, bình luận khi nhận báo cáo của người dùng (BR-M08-48). |
| FR-M08-09.11 | Nếu tác giả đang ở mức HEAVY, hệ thống phải không ra cảnh cáo mới mà tạo yêu cầu ban theo FR-M08-14.11 (BR-M08-36). |
| FR-M08-10.01 | Khi Mod hoặc Admin đang giữ vụ cảnh cáo người vi phạm, hệ thống phải lưu một cảnh cáo với người ra là Mod hoặc Admin đó, lý do và vụ liên quan. |
| FR-M08-10.02 | Khi Mod hoặc Admin ra một cảnh cáo, hệ thống phải cập nhật số lần cảnh cáo, mức cảnh cáo và thời gian thử thách của người bị cảnh cáo theo BR-M08-28, BR-M08-29. |
| FR-M08-10.03 | Khi Mod hoặc Admin ra một cảnh cáo, hệ thống phải gửi cho người bị cảnh cáo thông báo cảnh cáo trong ứng dụng kèm đường dẫn khiếu nại (qua M07). |
| FR-M08-10.04 | Hệ thống phải cho Mod, Admin cảnh cáo người báo cáo của vụ khi đánh giá người đó báo cáo ác ý (BR-M08-18). |
| FR-M08-10.05 | Hệ thống phải không tự cảnh cáo hay phạt người báo cáo có báo cáo bị Bác bỏ (BR-M08-18). |
| FR-M08-10.06 | Khi xử lý vụ báo cáo người dùng, hệ thống phải chỉ cho Mod, Admin cảnh cáo hoặc ban, không cho gỡ, sửa avatar, bio của người đó (BR-M08-17). |
| FR-M08-10.07 | Nếu người ra cảnh cáo không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-10.08 | Nếu người bị cảnh cáo có vai trò Mod mà người ra cảnh cáo là Mod, hệ thống phải từ chối cảnh cáo (BR-M08-46). |
| FR-M08-10.09 | Nếu người bị cảnh cáo có vai trò Admin, hệ thống phải từ chối cảnh cáo (BR-M08-46). |
| FR-M08-10.10 | Nếu người vi phạm đang ở mức HEAVY, hệ thống phải từ chối cảnh cáo mới và để Mod, Admin chọn Ban (BR-M08-36). |
| FR-M08-10.11 | Nếu Mod, Admin cảnh cáo ngoài một vụ mình đang giữ, hệ thống phải từ chối (BR-M08-48). |
| FR-M08-14.01 | Khi Mod hoặc Admin đang giữ vụ chọn "Ban" người vi phạm, hệ thống phải tạo một ban Đang hiệu lực với thời hạn theo số lần đã bị ban (BR-M08-34), lý do, người ban và thời điểm bắt đầu. |
| FR-M08-14.02 | Khi Mod hoặc Admin đang giữ vụ chọn "Ban vĩnh viễn" người vi phạm, hệ thống phải tạo một ban vĩnh viễn Đang hiệu lực, không theo cách tính leo thang (BR-M08-35). |
| FR-M08-14.03 | Khi một ban được tạo, hệ thống phải chuyển tài khoản bị ban sang BANNED (M01). |
| FR-M08-14.04 | Khi một ban được tạo, hệ thống phải gửi cho người bị ban thông báo ban trong ứng dụng và email, kèm lý do và đường dẫn khiếu nại (qua M07). |
| FR-M08-14.05 | Khi Mod hoặc Admin ban một tài khoản có vai trò Mod, hệ thống phải thu hồi vai trò Mod của tài khoản đó. |
| FR-M08-14.06 | Hệ thống phải không cho AI tạo ban (BR-M08-33). |
| FR-M08-14.07 | Nếu người ban không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-14.08 | Khi ban tạm thời hết thời hạn, hệ thống phải chuyển ban sang Hết hạn (BR-M08-37). |
| FR-M08-14.09 | Nếu người bị ban có vai trò Mod mà người ban là Mod, hệ thống phải từ chối ban (BR-M08-46). |
| FR-M08-14.10 | Nếu người bị ban có vai trò Admin, hệ thống phải từ chối ban (BR-M08-46). |
| FR-M08-14.11 | Khi người đang ở mức HEAVY bị xác định vi phạm tiếp (AI cho điểm từ 0,9 trở lên, hoặc Mod kết luận vi phạm trong vụ), hệ thống phải đánh dấu vụ của nội dung đó là yêu cầu ban, mở vụ nếu nội dung chưa có vụ Mở (BR-M08-36). |
| FR-M08-14.12 | Hệ thống phải tính số lần đã bị ban gồm mọi ban từng có hiệu lực, kể cả ban được gỡ sớm và ban vĩnh viễn, trừ ban bị lật do khiếu nại (BR-M08-34). |
| FR-M08-14.13 | Nếu tài khoản đang có một ban Đang hiệu lực, hệ thống phải từ chối ban mới (BR-M08-52). |
| FR-M08-14.14 | Nếu Mod, Admin ban ngoài một vụ mình đang giữ, hệ thống phải từ chối (BR-M08-48). |
| FR-M08-15.01 | Khi Mod hoặc Admin gỡ một ban Đang hiệu lực, hệ thống phải chuyển ban sang Đã gỡ và chuyển tài khoản về ACTIVE (M01) (BR-M08-38). |
| FR-M08-15.02 | Khi một ban được gỡ, hệ thống phải gửi cho người được gỡ ban thông báo gỡ ban trong ứng dụng và email (qua M07). |
| FR-M08-15.05 | Hệ thống phải cho Mod, Admin gỡ ban trực tiếp trên tài khoản, không cần vụ (BR-M08-48). |
| FR-M08-16.01 | Khi Mod, Admin hoặc AI cảnh cáo, ban, ẩn nội dung hoặc kết luận vụ, hệ thống phải ghi một dòng nhật ký gồm người làm, loại thao tác, đối tượng, lý do và thời điểm (BR-M08-39). |
| FR-M08-16.03 | Hệ thống phải giữ mọi dòng nhật ký kiểm duyệt vĩnh viễn, không xóa (BR-M08-40). |
| FR-M08-16.05 | Khi Mod hoặc Admin gỡ ban, bỏ cảnh cáo do AI ra, ẩn, khóa hoặc mở khóa nhóm, hệ thống phải ghi một dòng nhật ký (BR-M08-39). |
| FR-M08-16.06 | Hệ thống phải không cho sửa dòng nhật ký kiểm duyệt (BR-M08-40). |
| FR-M08-16.07 | Hệ thống phải không ghi nhật ký việc nhận và tự nhả vụ (BR-M08-39). |
| FR-M08-18.01 | Khi Mod hoặc Admin đang giữ vụ về một nhóm chọn "Ẩn nhóm", hệ thống phải chuyển trạng thái kiểm duyệt của nhóm sang Bị ẩn (BR-M08-50). |
| FR-M08-18.02 | Trong khi nhóm ở trạng thái Bị ẩn, hệ thống phải không hiển thị nhóm và mọi nội dung của nhóm với bất kỳ ai, kể cả thành viên và Owner (M11) (BR-M08-50). |
| FR-M08-18.03 | Hệ thống phải không có thao tác bỏ ẩn nhóm (BR-M08-50). |
| FR-M08-18.04 | Khi Mod hoặc Admin đang giữ vụ về một nhóm chọn "Khóa nhóm", hệ thống phải chuyển trạng thái kiểm duyệt của nhóm sang Bị khóa (BR-M08-50). |
| FR-M08-18.05 | Trong khi nhóm ở trạng thái Bị khóa, hệ thống phải chặn với mọi người, kể cả Owner và Group Mod, các thao tác trong nhóm theo danh sách của M11 (BR-M11-28), gồm đăng bài, bình luận, upvote, bình chọn poll, tham gia và mời thành viên (BR-M08-50). |
| FR-M08-18.06 | Trong khi nhóm ở trạng thái Bị khóa, hệ thống phải vẫn cho người được phép xem nhóm đọc nội dung, lưu bài và báo cáo (BR-M08-50). |
| FR-M08-18.07 | Khi Mod hoặc Admin mở khóa một nhóm Bị khóa, hệ thống phải chuyển nhóm về Bình thường mà không cần vụ (BR-M08-50). |
| FR-M08-18.08 | Hệ thống phải cho Mod, Admin ẩn một nhóm đang Bị khóa trong một vụ sau (BR-M08-50). |
| FR-M08-18.09 | Nếu nhóm đã ở trạng thái Bị ẩn, hệ thống phải từ chối khóa, ẩn lại hoặc mở khóa nhóm. |
| FR-M08-18.10 | Nếu người thực hiện không có vai trò Mod hoặc Admin, hệ thống phải từ chối ẩn, khóa, mở khóa nhóm. |
| FR-M08-18.11 | Khi vụ về một nhóm được kết luận Có xử lý, hệ thống phải gửi thông báo kết quả cho Owner của nhóm, không kèm đường dẫn khiếu nại (BR-M08-13, BR-M08-50). |
| BR-M08-05 | Kích hoạt |
| BR-M08-06 | Tính toán |
| BR-M08-07 | Ràng buộc |
| BR-M08-08 | Ràng buộc |
| BR-M08-09 | Kích hoạt |
| BR-M08-10 | Sự kiện |
| BR-M08-11 | Sự kiện |
| BR-M08-12 | Sự kiện |
| BR-M08-13 | Sự kiện |
| BR-M08-14 | Ràng buộc |
| BR-M08-15 | Ràng buộc |
| BR-M08-16 | Ràng buộc |
| BR-M08-17 | Ràng buộc |
| BR-M08-18 | Sự kiện |
| BR-M08-19 | Tính toán |
| BR-M08-23 | Suy diễn |
| BR-M08-26 | Suy diễn |
| BR-M08-28 | Tính toán |
| BR-M08-29 | Ràng buộc |
| BR-M08-31 | Ràng buộc |
| BR-M08-32 | Ràng buộc |
| BR-M08-33 | Sự kiện |
| BR-M08-34 | Tính toán |
| BR-M08-35 | Ràng buộc |
| BR-M08-36 | Kích hoạt |
| BR-M08-38 | Sự kiện |
| BR-M08-39 | Sự kiện |
| BR-M08-40 | Ràng buộc |
| BR-M08-43 | Ràng buộc |
| BR-M08-44 | Sự kiện |
| BR-M08-46 | Ràng buộc |
| BR-M08-48 | Sự kiện |
| BR-M08-49 | Kích hoạt |
| BR-M08-50 | Ràng buộc |
| BR-M08-52 | Ràng buộc |
| BR-M08-53 | Sự kiện |
| BR-M08-55 | Ràng buộc |
| FR-M10-06.01 | Khi một tài khoản có vai trò MODERATOR bị ban (M08), hệ thống phải đổi vai trò của tài khoản đó thành USER ngay (BR-M10-09). |
| FR-M10-06.02 | Khi ban của một tài khoản từng là Mod hết hạn hoặc được gỡ (M08), hệ thống phải giữ vai trò USER của tài khoản đó; trường hợp ban bị lật do khiếu nại theo quy định của M09 (BR-M10-09). |
| FR-M11-11.01 | Khi tài khoản Owner bị ban (tạm thời hoặc vĩnh viễn), bị vô hiệu hóa (kể cả tự vô hiệu hóa) hoặc bị xóa, hệ thống phải chuyển ngay vai trò Owner cho Group Mod có thâm niên Group Mod dài nhất (BR-M11-26). |
| FR-M11-11.05 | Khi tự chuyển vai trò Owner, hệ thống phải giữ Owner cũ trong nhóm với vai trò Member, kể cả khi tài khoản đó hoạt động trở lại (BR-M11-26). |
| FR-M11-11.06 | Hệ thống phải tính thâm niên Group Mod từ lần bổ nhiệm gần nhất (BR-M11-26). |
| FR-M11-11.07 | Khi một thành viên trở thành Owner do hệ thống tự chuyển, hệ thống phải gửi thông báo trong ứng dụng cho người đó (M07) (BR-M11-37). |
| BR-M11-28 | Kích hoạt |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: End-to-end target GROUP:queue→detail→claim→valid m ea su re→ACTION_TAKEN reason→case RESOLVED và payload reporter/target đúng.
- IMP-02: DISMISSED khi chưa áp biện pháp:chỉ reporters; case/claim stale 409 no write; HEAVY warnings 409 ban Request ed committed khác.
- IMP-03: Không copy Problem Detail/90 d/session revoked từ detail cũ; schema/historic snapshot phải bổ sung theo CONTRACTS.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M08-001 | NOTE-M08-01; BR-M08-19; UC003/021 | Mẫu số chỉ số tập trung bằng 0 chưa có cách hiển thị/xử lý. Đường điều tra minh họa dùng mẫu số dương, không gán 0/100%, báo lỗi hoặc từ chối xem do agent đặt. Chưa thể khép riêng nhánh chỉ số này; các quyền/chi tiết độc lập vẫn giữ. | UC-M08-003, UC-M08-021 / chỉ số tập trung | yes | open | - |

| GAP-SC-M08-005 | NOTE-M08-06; FR-M08-05, FR-M08-10.04; UC021/005 | Sau khi đã áp biện pháp rồi chọn Bác bỏ, hoặc chỉ cảnh cáo reporter ác ý nhưng kết luận về người bị báo cáo: chưa chốt ý nghĩa kết luận/hệ quả. Không rollback, tự ép Có xử lý hoặc tự báo target vi phạm. Luồng chuẩn Bác bỏ chưa có biện pháp, Có xử lý sau biện pháp đúng target; cảnh cáo reporter có mục tiêu độc lập, riêng kết luận phần này còn thiếu hợp đồng. | SC-M08-004, SC-M08-005 / kết luận sau biện pháp | yes | open | - |

| GAP-SC-M08-004 | NOTE-M08-04; BR-M08-46/47/50; UC020/006/015 | Self-report/self-handle vụ nhóm của chính staff chưa được nêu như post/comment/account. Dùng Owner khác actor trong đường hợp lệ; không tự cho phép hoặc cấm rộng mọi nhóm Owner Mod. Nhóm Owner Admin không được report đã chốt riêng. Cần chốt phần tự nhắm nhóm, không mở lại quyền đã rõ. | UC-M08-020, UC-M08-006, UC-M08-015 / nhóm của staff | yes | open | - |

| GAP-SC-M08-006 | Đối chiếu FR-M08-04.10/18.11, BR-M08-50 với FR-M11-11.01/05/07, BR-M11-26 | Ban Owner khiến M11 chuyển Owner ngay (hoặc xóa mềm nhóm nếu chỉ có Owner), kể cả nhóm đang khóa. M08 chưa nêu mốc ràng buộc Owner trong hồ sơ vụ: Owner lúc báo cáo/xử lý hay Owner hiện tại, và người nhận/mức chi tiết kết luận sau thay đổi. Đã viết Ban Owner đến hiệu lực cùng chuyển quyền theo M11; chưa tự chốt kết luận toàn vụ sau thay đổi Owner, không gán thông báo/kết tội Owner mới hoặc giả định giữ snapshot Owner cũ. Phần giải quyết toàn vụ ở tổ hợp này cần hợp đồng M08–M11; nhánh Khóa + cảnh cáo Owner không đổi quyền vẫn viết đầy đủ. | SC-M08-004, SC-M08-010 / đổi Owner sau ban | yes | open | - |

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
| [.agents/.gemini/system_analysis/output/class-design/M08-report-handling/M08_common/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_common/detail.md) | `fb65817c26b5753d285b64196e2e13afca6e716e1452c6a5fbcd2824263485af` |
| [.agents/.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/analysis-design.md](../../../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/analysis-design.md) | `b98917a82b69ab71182d6aecdf58a00af7332b1a423d48ffa03358b01070127e` |
| [.agents/.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/detail.md) | `0a16157e2cea81824033c33137dffda66455e9dff3382dabb0e7727d53c9cfb2` |
| [.agents/.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/report.md](../../../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/report.md) | `10a2e1df80dc8dd6ca7e03a9732559c2931d4811a80c0d7a6a65d6cf3af95074` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop--dark.dc.html) | `4a15d706b8afcc50db533f975a5c7d980e779ecfbae09078683681272d126684` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop.dc.html) | `e84bbfb30825b974fa91fcfa89fe7f7040e266ade3c357fcaa936589cd5718c0` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--empty--desktop.dc.html) | `a80a1b3fca03852fe29b7f91744fd225bd3edfef66d698717cacd14a04b962e3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--flagged--desktop.dc.html) | `4875b27dab3f6eeb2eeb632be5240ac7886151be634dd40c8e4d129f2de95d1e` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--loading--desktop.dc.html) | `7e88608a96f21a937edfa65fde799333ede3e2a4a42a063fde6ec35336475949` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-active--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-active--desktop.dc.html) | `49161f6b24dc4e48ff115abf373241f7b2eb0cff4f831e6b14b6277337dafd11` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-required--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-required--desktop.dc.html) | `c67a414d7cf0e838038f61c2aac65684b473cdf41db9e9f03c2fdbe11b03342c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--concluded--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--concluded--desktop.dc.html) | `37525be54d462e62a54b194073d2550d0064f0d207b882a51e2daf50bec60d04` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop--dark.dc.html) | `619c9bee9c7b619d60e6b514d364f73026a2e9272f04d24230a1985dcf467ce2` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop.dc.html) | `ff0e639ae7688579a88fec5fc7a7671d4401f371b30a04f76832b996a388d911` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--deleted--desktop.dc.html) | `8b9c129c27b96a34cc69bd2fab3919883acf10259624772d3d26f91d53a4ba85` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged--desktop.dc.html) | `70a0f4a6e62ee5978da9d81d6e5d3dd0ad8a38b3bb4e1c67b76200faa9479220` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged-comment--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged-comment--desktop.dc.html) | `80dc7b4417ea1be94c663bcd44ecd64d4ea2a2a8abf3b092882d495e38e120e1` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--held-by-other--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--held-by-other--desktop.dc.html) | `82ee19a2a94e50cbd2c5f66f9a10488fdf722e5856071ec955387f41e6bc5702` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--pending--desktop.dc.html) | `ec4c949665521f7b42f339dd254af39d1b8019a1c9585f38f0a96ed81b9b0502` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--released--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--released--desktop.dc.html) | `6f373754eb5938d25adf48a3eeb5dc296c4c46302d7ead092758335ffd0db817` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-admin--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-admin--desktop.dc.html) | `1c6714e9ababa0dd7e49c09043988aa32f800b884bcbd3ce3278228234095ab0` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-anonymous--desktop.dc.html) | `433bed1eee36954f690a61f27c458c5658ed7a3cfbb14916defc9a2c76b6f626` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-comment--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-comment--desktop.dc.html) | `8d16200bc6647a8d282ba4e5c24457c77b4fb02ae63eb87051c930b3284897ef` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group--desktop.dc.html) | `53555a4e0d19e8673fa44f1d609454e26b2fc2bcb32b1671a21727469b8319f8` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group-locked--desktop.dc.html) | `c7427832a18e6b4a92cd2e2dd573a29a21e47c0f3dc7d8ec01bd981da1f91439` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-mod--desktop.dc.html) | `b4e423e52082ac1795cd6d096d5310e14d7e30ee17e7f3b5e0482cbabb904dae` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-user--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-user--desktop.dc.html) | `c2672d68f0a7ac6d31dae19455352fe66bc490cb90c6a24a8c203e6099b90734` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-04--conclude--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--conclude--desktop.dc.html) | `045207490bb912958fc09dd6748f102a370cabfea57988ac24c88bc1c18cbc9d` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop--dark.dc.html) | `59928a602cab69078ad36bbfc9e868622a67798dfd06769794f1653d81749033` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop.dc.html) | `3703f7ee120e86d82a0430d95701b562f951ccc1ca64268864a3e7156ffee220` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--validation--desktop.dc.html) | `c19076c09ed0191d73c104f04742cd8e19c2ec0fcdb5446be8d910ff8d742bea` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-04--warn--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--warn--desktop.dc.html) | `4e0951864288fad158f181673abf574e019194b948702366bb404353fd586dfb` |

### Adapter audit và source Common thực

`AdministrationAuditAdapter.append(AuditEntry)` là adapter đề xuất của workflow, không tạo Common AuditService trùng. Adapter gọi `AuditCommandService.moderation(ModerationEntry)` và/hoặc `admin(AdminEntry)` theo đúng danh sách/actor nguồn. Hai method Common thực trả void; `AuditRef` chỉ là descriptor `{kind,targetId,createdAt}` do adapter dựng, không giả định có ID log được Common trả. Caller mở transaction REQUIRED, adapter không REQUIRES_NEW, không async, không nuốt lỗi persistence.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java), SHA-256 `3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15`.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java), SHA-256 `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528`.


### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
