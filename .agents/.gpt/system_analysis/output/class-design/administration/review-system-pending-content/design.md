# Duyệt nội dung trong hàng chờ hệ thống sau AI — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Queue→read current context→claim→quyết định→thi hành qua Post/Group. Dùng lại policy/report shared nhưng giữ đường vào AI pending khác report thường.

Boundary cụ thể: `ModReviewQueuePage`; route và trạng thái theo handoff, kiểm quyền lại ở server.

FR giữ trạng thái đã chốt; US/SC giữ trạng thái chờ duyệt/đang soạn theo header nguồn bên dưới. ARCH v 0.11, ADR-001/003 và PLAN-002 quyết định ownership. Signatures/DTO/mutators/index bổ sung là thiết kế cần implement, không khẳng định entity skeleton đã có service.

### Metadata M03

```text
---
module: M03
ten_module: Post & Content
ma_tai_lieu: FR-M03
phien_ban: 1.10
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M03 Post & Content

| Mã tài liệu | FR-M03 |
|---|---|
| Dự án | iShare |
| Module | M03 — Post & Content |
| Trạng thái | Đã chốt |
| Phiên bản | 1.10 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bướ
# Phân tích use case — M03 Post & Content (US-M03)

[Vietnamese Doc]

Phân tích toàn bộ FR-M03 1.10 theo skill use-case-analysis 2.3. Đầu ra: **4 UC chính, 17 UC con**, đặc tả, phân rã, quan hệ và truy vết; **5 sơ đồ, mỗi sơ đồ một SVG**. Trạng thái kết quả: **Chờ duyệt**.

**Giới hạn revision 2.3:** đã review phần độc lập; bước 7 chưa hoàn tất do 
# Kịch bản nghiệp vụ — M03 Post & Content

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

Mục đích: triển khai chức năng actor thực hiện hoàn chỉnh từ FR + US. Boundary là toàn iShare; M01–M15 là các thành phần SYSTEM, ACT-006 là nhà cung cấp AI ngoài boundary. Không có actor Scheduler/DAO/controller.

**Phạm vi:** 4 nhóm UC chín
```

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
| rows / content / AI evidence | out | Review Page/Review View: postId, status, holder, lastHolderActionAt, score/category, revision, allowed Actions; không bài đang quét/hàng nhóm. |
| decision / reason / warn Author | in | APPROVE|REJECT, string, boolean; reason bắt buộc reject; cảnh cáo tùy chọn khi 0.5≤score<0.9, không mặc định bật. |
| claim / approve / reject | sub | claim explicit, chỉ holder còn hiệu lực quyết định, loading/held/released/concluded states theo source; quyết định bài gắn cờ dùng case context không giả thành pending system. |

### SC-M03-006 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-003 | Mod Minh yêu cầu hàng chờ duyệt hệ thống. | P301 ngoài nhóm; Chờ duyệt do score=0.6 hoặc lỗi quét; P302 đang quét chưa ở hàng | M2 | FR-M03-06.01 |
| M2 | SYSTEM | Hệ thống kiểm quyền, trả các bài Chờ duyệt đang nằm trong hàng hệ thống cùng dữ liệu cần duyệt. | Danh sách có P301, không có P302 đang quét hoặc bài đang ở hàng nhóm | M3 | FR-M03-06.01, FR-M03-06.06, BR-M03-25 |
| M3 | ACT-003 | Mod chọn chấp nhận P301. | P301; quyết định chấp nhận | M4 | FR-M03-06.02 |
| M4 | SYSTEM | Hệ thống kiểm lại quyền/trạng thái Chờ duyệt, chuyển P301 Đã đăng, trả kết quả duyệt và cung cấp kết quả cho tác giả/sự kiện công bố. | P301 Đã đăng/Bình thường; thời điểm đăng 08/11 10:05 | END:SUCCESS | FR-M03-06.02, FR-M03-06.06, FR-M03-06.07, BR-M03-23 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm lại quyền/trạng thái Chờ duyệt, chuyển P301 Đã đăng, trả kết quả duyệt và cung cấp kết quả cho tác giả/sự kiện công bố. Dữ liệu kết quả theo bước: P301 Đã đăng/Bình thường; thời điểm đăng 08/11 10:05 |
| E1.2 | SUCCESS | Hệ thống kiểm quyền và bài còn Chờ duyệt, lưu lý do, chuyển Bị từ chối; hiển thị lý do cho tác giả và trả kết quả quyết định. Dữ liệu kết quả theo bước: P301 Bị từ chối; lý do đã được lưu |
| E2.4 | SUCCESS | Hệ thống kiểm lại quyền và Chờ duyệt, lưu lý do, chuyển Bị từ chối và trả kết quả cho Mod/tác giả. Dữ liệu kết quả theo bước: P301 Bị từ chối |
| E3.1 | REJECTED | Hệ thống từ chối hành vi duyệt. Dữ liệu kết quả theo bước: Không có vai trò duyệt hợp lệ |
| E4.1 | REJECTED | Hệ thống từ chối hành vi duyệt. Dữ liệu kết quả theo bước: Không có vai trò duyệt hợp lệ |
| E5.1 | REJECTED | Hệ thống từ chối quyết định, không ghi đè trạng thái mới. Dữ liệu kết quả theo bước: P301 đã được người khác duyệt hoặc tác giả xóa |
| E6.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |
| E7.2 | REJECTED | Hệ thống từ chối quyết định do không có quyền, không công bố bài. Dữ liệu kết quả theo bước: P301 vẫn Chờ duyệt |

### SC-M08-006 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai mở nội dung đang chờ xét của K81. | P81 Bị gắn cờ; holder Mai | M2 | FR-M08-07.06 |
| M2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ, vụ và nội dung còn chờ xét; trả nội dung, loại/điểm AI và các quyết định tương ứng, không tự tăng cảnh cáo. | P81 Bị gắn cờ; nhóm Quấy rối, điểm minh họa 0.7 | M3 | FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| M3 | ACT-008 | Mai quyết định giữ bài vì không vi phạm. | P81; giữ bài, không cảnh cáo | M4 | FR-M08-07.01 |
| M4 | SYSTEM | Hệ thống kiểm lại guard, chuyển P81 về Bình thường và trả kết quả đã xét. Không tự kết luận vụ hoặc đồng nhất quyết định nội dung với chế tài tác giả. | P81 Bị gắn cờ→Bình thường; K81 vẫn Mở, holder Mai; số cảnh cáo không tăng | END:SUCCESS | FR-M08-07.01, FR-M08-07.05, FR-M08-07.07, BR-M08-23, BR-M08-48 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm lại guard, chuyển P81 về Bình thường và trả kết quả đã xét. Không tự kết luận vụ hoặc đồng nhất quyết định nội dung với chế tài tác giả. Dữ liệu kết quả theo bước: P81 Bị gắn cờ→Bình thường; K81 vẫn Mở, holder Mai; số cảnh cáo không tăng |
| E1.2 | SUCCESS | Hệ thống kiểm lại quyền giữ/phạm vi và nội dung còn chờ xét, áp quyết định Ẩn bài và trả kết quả. Ẩn bài, ghi log và trừ ngay phần điểm upvote hiệu lực theo M12, ghi số điểm đã trừ. Không tăng cảnh cáo từ lựa chọn không cảnh cáo. K81 vẫn Mở chờ kết luận vụ. Dữ liệu kết quả theo bước: P81→Bị ẩn; không tự Ban/cảnh cáo; trạng thái vụ không đổi; điểm Bình 100→90, ghi khoản đã trừ 10 điểm (5 Post Star × 2) cho P81 |
| E2.4 | SUCCESS | Hệ thống kiểm lại quyền giữ/phạm vi và nội dung còn chờ xét, áp quyết định Không vi phạm và trả kết quả. Không trừ điểm khi comment được xác định không vi phạm. Không tăng cảnh cáo từ lựa chọn không cảnh cáo. K81 vẫn Mở chờ kết luận vụ. Dữ liệu kết quả theo bước: C81→Bình thường; không tự Ban/cảnh cáo; trạng thái vụ không đổi |
| E3.4 | SUCCESS | Hệ thống kiểm lại quyền giữ/phạm vi và nội dung còn chờ xét, áp quyết định Vi phạm, không cảnh cáo và trả kết quả. Trừ phần điểm upvote hiệu lực tại lúc xác định vi phạm theo M12; giữ comment ẩn không phải ẩn lặp. Không tăng cảnh cáo từ lựa chọn không cảnh cáo. K81 vẫn Mở chờ kết luận vụ. Dữ liệu kết quả theo bước: C81→Bị ẩn; không tự Ban/cảnh cáo; trạng thái vụ không đổi |
| E4.6 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E5.4 | SUCCESS | Hệ thống kiểm quyền giữ/phạm vi và nội dung đang chờ, giữ C81 Bị ẩn vì vi phạm, áp điểm theo M12; không tăng cảnh cáo. Đánh dấu yêu cầu ban trên vụ hiện có, trả quyết định xét cho Mai để con người cân nhắc Ban riêng. Không tự ban, tạo mục AI mới từ quyết định thủ công hoặc tự đóng vụ. Dữ liệu kết quả theo bước: Snapshot: C81 trung bình 0.7, Bình 5/HEAVY; Mai đã chọn Vi phạm thay giữ bài; K81 Mở có dấu yêu cầu ban; Bình vẫn 5 |
| E6.1 | REJECTED | Hệ thống từ chối quyết định xét không còn hợp lệ; không phục hồi comment ẩn điểm cao hoặc staff ẩn chỉ vì bỏ/lật chế tài. Dữ liệu kết quả theo bước: P81 đã Bình thường; hoặc C81 bị AI ẩn ≥0.9/staff ẩn, không phải mục trung bình chờ xét |
| E7.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-MAI |
| E8.1 | REJECTED | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. Dữ liệu kết quả theo bước: target type=post/comment/account, owner=MOD-HOA |
| E9.1 | REJECTED | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. Dữ liệu kết quả theo bước: K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên |
| E11.4 | SUCCESS | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. Dữ liệu kết quả theo bước: Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email |
| E12.4 | SUCCESS | Hệ thống kiểm lại guard, chuyển P81 về Bình thường và trả kết quả đã xét. Không tự kết luận vụ hoặc đồng nhất quyết định nội dung với chế tài tác giả. Dữ liệu kết quả theo bước: P81 Bị gắn cờ→Bình thường; K81 vẫn Mở, holder An; số cảnh cáo không tăng |
| E13.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E14.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E15.4 | SUCCESS | Hệ thống kiểm lại guard, chuyển P81 về Hoa thường và trả kết quả đã xét. Không tự kết luận vụ hoặc đồng nhất quyết định nội dung với chế tài tác giả. Dữ liệu kết quả theo bước: P81 Bị gắn cờ→Hoa thường; K81 vẫn Mở, holder An; số cảnh cáo không tăng |
| E16.2 | REJECTED | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. Dữ liệu kết quả theo bước: Không trả dữ liệu tố cáo/không áp biện pháp |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ModReviewQueuePage {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -reason String
        -evidences List~File~
        -selectedDecision String nullable
        -fieldErrors Map~String_String~
        -view ReviewDecisionReceipt nullable
        +queue(input) Promise~ReviewPage~
        +detail(input) Promise~ReviewView~
        +claim(input) Promise~ReviewView~
        +decide(input) Promise~ReviewDecisionReceipt~
      }
    }
    namespace API {
      class AdministrationApi {
        +queue(input) Promise~ReviewPage~
        +detail(input) Promise~ReviewView~
        +claim(input) Promise~ReviewView~
        +decide(input) Promise~ReviewDecisionReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class ReviewDecisionReceipt {
        +postId Long
        +status PostStatus
        +moderationStatus ModerationStatus
        +warningId Long nullable
        +banRequested boolean
      }
    }
    ModReviewQueuePage --> AdministrationApi
    AdministrationApi --> SharedApi
    ModReviewQueuePage --> ReviewDecisionReceipt
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M03-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop--dark.dc.html): đã đọc control/label: “M”, “Hàng chờ duyệt bài”, “Giải phương trình bậc hai”, “Lý do từ chối”, “Chấp nhận”, “Từ chối”, “Phân tích nhân vật Mị: mở bài gián tiếp thế này đã ổn chưa?”, “Mẹo nhớ nhanh tính chất các nhóm A trong bảng tuần hoàn”.
- [SCR-M03-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ duyệt bài”, “Giải phương trình bậc hai”, “Lý do từ chối”, “Chấp nhận”, “Từ chối”, “Phân tích nhân vật Mị: mở bài gián tiếp thế này đã ổn chưa?”, “Mẹo nhớ nhanh tính chất các nhóm A trong bảng tuần hoàn”.
- [SCR-M03-05--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--empty--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ duyệt bài”, “Không có bài nào chờ duyệt”.
- [SCR-M03-05--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--error--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ duyệt bài”, “Tải lại hàng chờ”, “Giải phương trình bậc hai”, “Lý do từ chối”, “Chấp nhận”, “Từ chối”, “Phân tích nhân vật Mị: mở bài gián tiếp thế này đã ổn chưa?”, “Mẹo nhớ nhanh tính chất các nhóm A trong bảng tuần hoàn”.
- [SCR-M03-05--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--loading--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ duyệt bài”.
- [SCR-M03-05--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--validation--desktop.dc.html): đã đọc control/label: “M”, “Hàng chờ duyệt bài”, “Giải phương trình bậc hai”, “Lý do từ chối”, “Chấp nhận”, “Từ chối”, “Phân tích nhân vật Mị: mở bài gián tiếp thế này đã ổn chưa?”, “Mẹo nhớ nhanh tính chất các nhóm A trong bảng tuần hoàn”.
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
        +reportCase ReportCase nullable
        +warning Warning nullable
      }
    }
    namespace Entry {
      class AdministrationController {
        +execute(principal,input) ReviewDecisionReceipt
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) ReviewDecisionReceipt
      }
      class SystemReviewService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan

      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) ReviewDecisionReceipt
      }
      class SystemReviewServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan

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
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class UserAccountService {
        +lockUsersOrdered(ids List~Long~) LockedUsers
      }
      class PostModerationService {
        +systemQueue(actor ActorContext, page PageInput) ReviewPage
        +claimSystemReview(actor ActorContext, postId Long, now Instant) ReviewView
        +concludeSystemReview(actor ActorContext, input SystemReviewDecision) PostDecisionOutcome
      }
      class SanctionService {
        +warnIfSelected(context SanctionContext) SanctionOutcome
      }
      class AdministrationAuditAdapter {
        +append(entry AuditEntry) AuditRef
      }
      class NotificationService {
        +prepare(event NotificationInput) DeliveryPlan
      }
      class AdministrationDelivery {
        +afterCommit(plan DeliveryPlan) void
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    SystemReviewServiceImpl ..|> SystemReviewService
    ModerationWorkflowService --> SystemReviewService
    ModerationWorkflowService --> UserAccessService
    ModerationWorkflowService --> UserAccountService
    ModerationWorkflowService --> PostModerationService
    ModerationWorkflowService --> SanctionService
    ModerationWorkflowService --> AdministrationAuditAdapter
    ModerationWorkflowService --> NotificationService
    ModerationWorkflowService --> AdministrationDelivery
    AdministrationController --> ModerationWorkflowService

    ReportCase "0..1" <-- "0..*" Warning
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `queue` — `GET /api/v1/mod/review` | `PageInput` | `ReviewPage` | Tải hàng chờ hệ thống |
| `detail` — `GET /api/v1/mod/review/{postId}` | `postId Long` | `ReviewView` | Xem nội dung và căn cứ |
| `claim` — `POST /api/v1/mod/review/{postId}/claim` | `empty` | `ReviewView` | Nhận xử lý |
| `decide` — `POST /api/v1/mod/review/{postId}/approve or /reject` | `{reason?, warnAuthor?:boolean}` | `ReviewDecisionReceipt` | Chấp nhận hoặc từ chối bài |

Controller `ModReviewController`; query 200; claim 200; decision 200 sau commit. Review DTO giữ nội dung/ảnh/poll/AI raw trong scope; publicmapper không dùng staff DTO. Approved post phát mốc public at io n cho workflow Notification/embedding, không gọi scan lần nữa. Flag review `POST /mod/reports/{caseId}/flag-review{contentId, decision, warnAuthor, reason?}` vẫn recheck caseholder và target; post giữ→NORMAL, ẩn→HIDDEN; comment medium không vi phạm→NORMAL, vi phạm giữ HIDDEN. Case detail thiếu holder 409, trạng thái đã xét 409. Hai entry không được viết cùng mapping trùng, source SC006 nằm cả design này và 4 legacy align me n t để giữtrọncasejourney.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → ReviewDecisionReceipt`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `SystemReviewService.plan(actor ActorContext, input FlowInput) → ReviewDecisionReceipt`: Điểm vào System Review Service nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `UserAccountService.lockUsersOrdered(ids List~Long~) → LockedUsers`: Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

5. `PostModerationService.systemQueue(actor ActorContext, page PageInput) → ReviewPage`: Post owner query PENDING tại system queue, loại đang scan và hàng nhóm. Trang đọc không claim.

6. `PostModerationService.claimSystemReview(actor ActorContext, postId Long, now Instant) → ReviewView`: Owner khóa Post, tính claim 30 phút lazy, scope và currentstate; nhận nguyên tử hoặc 409, không log claim.

7. `PostModerationService.concludeSystemReview(actor ActorContext, input SystemReviewDecision) → PostDecisionOutcome`: Trong transaction command quyết định lại status/holder/revision; approve→publish qua owner, reject→REJECTED có reason, clear claim. Giữ bài FLAGGED và comment trung bình ở flow case: resolve Flagged case OPEN không tự conclude.

8. `SanctionService.warnIfSelected(context SanctionContext) → SanctionOutcome`: Chỉ khi staff chủ động chọn và cóvi phạm đủ guard; no implicit AI warning cho score trung bình; HEAVY commit ban Requested 409 theo common, không trả success giả.

9. `AdministrationAuditAdapter.append(entry AuditEntry) → AuditRef`: Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

10. `NotificationService.prepare(event NotificationInput) → DeliveryPlan`: Workflow gọi owner Notification để tạo dữ liệu thông báo/email thuộc danh sách nguồn trong transaction; payload riêng theo recipient, không lộ reporter/evidence. Không chứng minh đã giao tới thiết bị.

11. `AdministrationDelivery.afterCommit(plan DeliveryPlan) → void`: Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as ModReviewQueuePage
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Tải hàng chờ hệ thống
    U->>P: queue(input)
    P->>A: queue(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/mod/review
    alt valid result
    S-->>H: ReviewPage
    H-->>A: typed data
    A-->>P: ReviewPage
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Xem nội dung và căn cứ
    U->>P: detail(input)
    P->>A: detail(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/mod/review/{postId}
    alt valid result
    S-->>H: ReviewView
    H-->>A: typed data
    A-->>P: ReviewView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Nhận xử lý
    U->>P: claim(input)
    P->>A: claim(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/review/{postId}/claim
    alt valid result
    S-->>H: ReviewView
    H-->>A: typed data
    A-->>P: ReviewView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Chấp nhận hoặc từ chối bài
    U->>P: decide(input)
    P->>A: decide(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/review/{postId}/approve or /reject
    alt valid result
    S-->>H: ReviewDecisionReceipt
    H-->>A: typed data
    A-->>P: ReviewDecisionReceipt
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Tải hàng chờ hệ thống; page lấy Page Input từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/mod/review; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Xem nội dung và căn cứ; page lấy postId Long từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng GET /api/v 1/mod/review/{postId}; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

14. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

15. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

16. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

17. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

18. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

19. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

20. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

21. Người thực hiện chọn control Nhận xử lý; page lấy empty từ state trong mục 2, không lấy actor/role từ input.

22. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

23. Feature API dùng POST /api/v 1/mod/review/{postId}/claim; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

24. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

25. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

26. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

27. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

28. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

29. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

30. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

31. Người thực hiện chọn control Chấp nhận hoặc từ chối bài; page lấy {reason?, warn Author?:boolean} từ state trong mục 2, không lấy actor/role từ input.

32. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

33. Feature API dùng POST /api/v 1/mod/review/{postId}/approve or /reject; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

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
    participant C2 as SystemReviewService
    participant C3 as UserAccessService
    participant C4 as UserAccountService
    participant C5 as PostModerationService
    participant C6 as SanctionService
    participant C7 as AdministrationAuditAdapter
    participant C8 as NotificationService
    participant C9 as AdministrationDelivery
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    opt matching mutation request only, recheck current guards
    C1->>C4: lockUsersOrdered(ids List~Long~)
    C4-->>C1: LockedUsers
    end
    opt query request only
    C1->>C5: systemQueue(actor ActorContext, page PageInput)
    C5-->>C1: ReviewPage
    end
    opt explicit claim or valid holder detail refresh
    C1->>C5: claimSystemReview(actor ActorContext, postId Long, now Instant)
    C5-->>C1: ReviewView
    end
    C1->>C5: concludeSystemReview(actor ActorContext, input SystemReviewDecision)
    C5-->>C1: PostDecisionOutcome
    C1->>C6: warnIfSelected(context SanctionContext)
    C6-->>C1: SanctionOutcome
    C1->>C7: append(entry AuditEntry)
    C7-->>C1: AuditRef
    opt matching committed mutation outcome only
    C1->>C8: prepare(event NotificationInput)
    C8-->>C1: DeliveryPlan
    end
    opt matching committed mutation outcome only
    C1->>C9: afterCommit(plan DeliveryPlan)
    end
    C1-->>E: ReviewDecisionReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu SystemReviewService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. SystemReviewService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

7. `UserAccountService` trả Locked Users cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Post owner query PENDING tại system queue, loại đang scan và hàng nhóm. Trang đọc không claim.

9. `PostModerationService` trả Review Page cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

10. Owner khóa Post, tính claim 30 phút lazy, scope và currentstate; nhận nguyên tử hoặc 409, không log claim.

11. `PostModerationService` trả Review View cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

12. Trong transaction command quyết định lại status/holder/revision; approve→publish qua owner, reject→REJECTED có reason, clear claim. Giữ bài FLAGGED và comment trung bình ở flow case: resolve Flagged case OPEN không tự conclude.

13. `PostModerationService` trả Post Decision Outcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

14. Chỉ khi staff chủ động chọn và cóvi phạm đủ guard; no implicit AI warning cho score trung bình; HEAVY commit ban Requested 409 theo common, không trả success giả.

15. `SanctionService` trả SanctionOutcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

16. Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

17. `AdministrationAuditAdapter` trả Audit Ref cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

18. Workflow gọi owner Notification để tạo dữ liệu thông báo/email thuộc danh sách nguồn trong transaction; payload riêng theo recipient, không lộ reporter/evidence. Không chứng minh đã giao tới thiết bị.

19. `NotificationService` trả Delivery Plan cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

20. Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

21. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M03-006

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Người duyệt chọn từ chối và nhập lý do | E1.1 | FR-M03-06.03, FR-M03-06.05, FR-M03-06.06, FR-M03-06.07, BR-M03-23 |
| E2 | user-choice | M3 | Người duyệt chọn từ chối nhưng bỏ trống lý do | E2.1 | FR-M03-06.04, FR-M03-06.03, FR-M03-06.05, FR-M03-06.06, FR-M03-06.07, BR-M03-23 |
| E3 | system | M2 | Vai trò Mod/Admin không còn hợp lệ lúc kiểm tra | E3.1 | FR-M03-06.06 |
| E4 | system | M4 | Vai trò Mod/Admin không còn hợp lệ lúc kiểm tra | E4.1 | FR-M03-06.06 |
| E5 | system | M4 | P301 không còn Chờ duyệt khi quyết định được gửi | E5.1 | FR-M03-06.07 |
| E6 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E6.1 | FR-M03-07.06 |
| E7 | system | M1 | ACT-002 — User không có vai trò Mod/Admin thử duyệt. Actor khởi tạo ACT-002; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E7.1 | FR-M03-06.06 |

#### SC-M03-006/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | ACT-003 | Mod chọn từ chối P301 với lý do. — Lý do minh họa: Nội dung cần bổ sung căn cứ — E1.2 — FR-M03-06.03 |
| E1.2 | SYSTEM | Hệ thống kiểm quyền và bài còn Chờ duyệt, lưu lý do, chuyển Bị từ chối; hiển thị lý do cho tác giả và trả kết quả quyết định. — P301 Bị từ chối; lý do đã được lưu — END:SUCCESS — FR-M03-06.03, FR-M03-06.05, FR-M03-06.06, FR-M03-06.07, BR-M03-23 |

#### SC-M03-006/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | ACT-003 | Mod gửi quyết định từ chối chưa có lý do. — reason="" — E2.2 — FR-M03-06.04 |
| E2.2 | SYSTEM | Hệ thống từ chối quyết định, yêu cầu nhập lý do; bài chưa chuyển Bị từ chối. — P301 vẫn Chờ duyệt — E2.3 — FR-M03-06.04 |
| E2.3 | ACT-003 | Mod bổ sung lý do rồi gửi lại quyết định từ chối. — reason=Nội dung cần bổ sung căn cứ — E2.4 — FR-M03-06.03 |
| E2.4 | SYSTEM | Hệ thống kiểm lại quyền và Chờ duyệt, lưu lý do, chuyển Bị từ chối và trả kết quả cho Mod/tác giả. — P301 Bị từ chối — END:SUCCESS — FR-M03-06.03, FR-M03-06.05, FR-M03-06.06, FR-M03-06.07, BR-M03-23 |

#### SC-M03-006/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống từ chối hành vi duyệt. — Không có vai trò duyệt hợp lệ — END:REJECTED — FR-M03-06.06 |

#### SC-M03-006/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống từ chối hành vi duyệt. — Không có vai trò duyệt hợp lệ — END:REJECTED — FR-M03-06.06 |

#### SC-M03-006/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống từ chối quyết định, không ghi đè trạng thái mới. — P301 đã được người khác duyệt hoặc tác giả xóa — END:REJECTED — FR-M03-06.07 |

#### SC-M03-006/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-001 | Guest yêu cầu duyệt bài đang nằm trong hàng chờ mod hệ thống. — Không có phiên đăng nhập — E6.2 — FR-M03-07.06 |
| E6.2 | SYSTEM | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. — Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng — END:REJECTED — FR-M03-07.06 |

#### SC-M03-006/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | ACT-002 | User yêu cầu chấp nhận P301 trong hàng duyệt. — actor=U-LAN, role=USER — E7.2 — FR-M03-06.06 |
| E7.2 | SYSTEM | Hệ thống từ chối quyết định do không có quyền, không công bố bài. — P301 vẫn Chờ duyệt — END:REJECTED — FR-M03-06.06 |

### SC-M08-006

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Chọn Ẩn bài đối với P81 | E1.1 | FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, FR-M12-02.10, FR-M12-02.11 |
| E2 | user-choice | M1 | Ngay từ đầu chọn xét C81 AI trung bình trong vụ C81, không phải P81; Chọn Không vi phạm đối với C81 | E2.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E3 | user-choice | M1 | Ngay từ đầu chọn xét C81 AI trung bình trong vụ C81, không phải P81; Chọn Vi phạm, không cảnh cáo đối với C81 | E3.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E4 | user-choice | M1 | Ngay từ đầu chọn xét C81 AI trung bình trong vụ C81, không phải P81; Comment điểm trung bình được xác định vi phạm và Mai chọn cảnh cáo tác giả | E4.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-43, BR-M08-53 |
| E5 | system | M1 | Ngay từ đầu chọn xét C81 AI trung bình trong vụ C81, không phải P81; Target đã HEAVY và staff xác định vi phạm nội dung trung bình | E5.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, FR-M08-09.11, FR-M08-14.11 |
| E6 | system | M4 | Nội dung không còn chờ xét hoặc không thuộc loại được xét lại | E6.1 | FR-M08-07.07, BR-M08-22, BR-M08-54 |
| E7 | system | M2 | Mai yêu cầu xem/nhận/xử lý vụ nhắm bài, bình luận hoặc tài khoản của chính Mai | E7.1 | FR-M08-02.06, FR-M08-03.07, BR-M08-46 |
| E8 | system | M2 | Mod yêu cầu vụ nhắm bài, bình luận hoặc tài khoản của Mod khác | E8.1 | FR-M08-02.09, FR-M08-03.09, BR-M08-46 |
| E9 | system | M4 | Vụ không do actor giữ tại lúc tác động (do người khác đang giữ hoặc không có vụ liên quan) | E9.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E10 | user-choice | M4 | Vụ tự nhả 30 phút, còn Mở/chưa ai giữ và Mai chọn nhận lại trước tiếp tục | E10.1 | FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48, FR-M08-03.01, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07 |
| E11 | user-choice | M3 | P81 đang gắn cờ, điểm trung bình, Mai chọn Ẩn bài rồi cảnh cáo tác giả đủ điều kiện | E11.1 | FR-M08-07.02, FR-M08-07.05, BR-M08-23, FR-M08-07.01, FR-M08-07.03, FR-M08-07.04, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, FR-M12-02.10, FR-M12-02.11, FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-43, BR-M08-53 |
| E12 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E13 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E14 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E15 | system | M1 | ACT-007 — An Admin xử lý vụ về Hoa Mod khác mình; chỉ An thấy/nhận/áp chế tài khi đủ quyền giữ, không target Admin; thay actor, target và người giữ nhất quán. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E15.1 | FR-M08-07.06, FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E16 | system | M1 | ACT-007 — An Admin yêu cầu vụ nhắm post/comment/account của chính An; lệnh cấm tự xử lý vẫn áp, không mở rộng sang nhóm chưa chốt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E16.1 | FR-M08-07.06, FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

#### SC-M08-006/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | ACT-008 | Mai chọn Ẩn bài cho nội dung đang xét. — P81: Bị gắn cờ; K81 Mở do Mai giữ; Bình USER chưa HEAVY — E1.2 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21 |
| E1.2 | SYSTEM | Hệ thống kiểm lại quyền giữ/phạm vi và nội dung còn chờ xét, áp quyết định Ẩn bài và trả kết quả. Ẩn bài, ghi log và trừ ngay phần điểm upvote hiệu lực theo M12, ghi số điểm đã trừ. Không tăng cảnh cáo từ lựa chọn không cảnh cáo. K81 vẫn Mở chờ kết luận vụ. — P81→Bị ẩn; không tự Ban/cảnh cáo; trạng thái vụ không đổi; điểm Bình 100→90, ghi khoản đã trừ 10 điểm (5 Post Star × 2) cho P81 — END:SUCCESS — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, FR-M12-02.10, FR-M12-02.11, FR-M12-02.01, BR-M12-05 |

#### SC-M08-006/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | ACT-008 | Mai mở C81 đang chờ xét trong vụ của chính C81. — C81 Bị ẩn do AI 0.7, chưa có quyết định staff; K81 Mở do Mai giữ — E2.2 — FR-M08-07.06 |
| E2.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ và nội dung còn chờ; trả C81 Bị ẩn do AI trung bình cùng điểm/nhóm và lựa chọn Không vi phạm/Vi phạm, cảnh cáo tách riêng. — C81 đúng vụ K81; tác giả Bình USER; nếu guard HEAVY thì Bình 5/HEAVY, còn lại chưa HEAVY — E2.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E2.3 | ACT-008 | Mai chọn Không vi phạm cho nội dung đang xét. — C81: Bị ẩn do AI, 0.7, đang chờ xét; K81 Mở do Mai giữ; Bình USER chưa HEAVY — E2.4 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21 |
| E2.4 | SYSTEM | Hệ thống kiểm lại quyền giữ/phạm vi và nội dung còn chờ xét, áp quyết định Không vi phạm và trả kết quả. Không trừ điểm khi comment được xác định không vi phạm. Không tăng cảnh cáo từ lựa chọn không cảnh cáo. K81 vẫn Mở chờ kết luận vụ. — C81→Bình thường; không tự Ban/cảnh cáo; trạng thái vụ không đổi — END:SUCCESS — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21 |

#### SC-M08-006/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-008 | Mai mở C81 đang chờ xét trong vụ của chính C81. — C81 Bị ẩn do AI 0.7, chưa có quyết định staff; K81 Mở do Mai giữ — E3.2 — FR-M08-07.06 |
| E3.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ và nội dung còn chờ; trả C81 Bị ẩn do AI trung bình cùng điểm/nhóm và lựa chọn Không vi phạm/Vi phạm, cảnh cáo tách riêng. — C81 đúng vụ K81; tác giả Bình USER; nếu guard HEAVY thì Bình 5/HEAVY, còn lại chưa HEAVY — E3.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E3.3 | ACT-008 | Mai chọn Vi phạm, không cảnh cáo cho nội dung đang xét. — C81: Bị ẩn do AI, 0.7, đang chờ xét; K81 Mở do Mai giữ; Bình USER chưa HEAVY — E3.4 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21 |
| E3.4 | SYSTEM | Hệ thống kiểm lại quyền giữ/phạm vi và nội dung còn chờ xét, áp quyết định Vi phạm, không cảnh cáo và trả kết quả. Trừ phần điểm upvote hiệu lực tại lúc xác định vi phạm theo M12; giữ comment ẩn không phải ẩn lặp. Không tăng cảnh cáo từ lựa chọn không cảnh cáo. K81 vẫn Mở chờ kết luận vụ. — C81→Bị ẩn; không tự Ban/cảnh cáo; trạng thái vụ không đổi — END:SUCCESS — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21 |

#### SC-M08-006/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-008 | Mai mở C81 đang chờ xét trong vụ của chính C81. — C81 Bị ẩn do AI 0.7, chưa có quyết định staff; K81 Mở do Mai giữ — E4.2 — FR-M08-07.06 |
| E4.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ và nội dung còn chờ; trả C81 Bị ẩn do AI trung bình cùng điểm/nhóm và lựa chọn Không vi phạm/Vi phạm, cảnh cáo tách riêng. — C81 đúng vụ K81; tác giả Bình USER; nếu guard HEAVY thì Bình 5/HEAVY, còn lại chưa HEAVY — E4.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E4.3 | ACT-008 | Mai kết luận C81 vi phạm và chọn có cảnh cáo tác giả. — C81 Bị ẩn do AI 0.7, đang chờ; Bình USER 2/LIGHT; K81 Mai giữ — E4.4 — FR-M08-07.04, FR-M08-07.05, BR-M08-23 |
| E4.4 | SYSTEM | Hệ thống kiểm lại quyền/trạng thái chờ, giữ C81 Bị ẩn, áp trừ điểm upvote hiệu lực tại lúc xác định vi phạm và trả quyết định nội dung; cung cấp lựa chọn cảnh cáo tách riêng, không tự tăng số lần. — C81 Bị ẩn; 3 điểm upvote hiệu lực→trừ 3; Bình vẫn 2/LIGHT trước chọn cảnh cáo — E4.5 — FR-M08-07.04, FR-M08-07.05, FR-M12-02.21 |
| E4.5 | ACT-008 | Mai chọn Cảnh cáo Bình, nhập lý do vi phạm của C81. — K81 vẫn do Mai giữ; lý do Quấy rối; Bình chưa HEAVY — E4.6 — FR-M08-10.01 |
| E4.6 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-006/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-008 | Mai mở C81 đang chờ xét trong vụ của chính C81. — C81 Bị ẩn do AI 0.7, chưa có quyết định staff; K81 Mở do Mai giữ — E5.2 — FR-M08-07.06 |
| E5.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ và nội dung còn chờ; trả C81 Bị ẩn do AI trung bình cùng điểm/nhóm và lựa chọn Không vi phạm/Vi phạm, cảnh cáo tách riêng. — C81 đúng vụ K81; tác giả Bình USER; nếu guard HEAVY thì Bình 5/HEAVY, còn lại chưa HEAVY — E5.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E5.3 | ACT-008 | Mai xác định C81 điểm trung bình vi phạm, tác giả đã HEAVY. — C81 AI 0.7 đang chờ xét; Bình 5/HEAVY; K81 Mai giữ — E5.4 — FR-M08-07.04, BR-M08-36 |
| E5.4 | SYSTEM | Hệ thống kiểm quyền giữ/phạm vi và nội dung đang chờ, giữ C81 Bị ẩn vì vi phạm, áp điểm theo M12; không tăng cảnh cáo. Đánh dấu yêu cầu ban trên vụ hiện có, trả quyết định xét cho Mai để con người cân nhắc Ban riêng. Không tự ban, tạo mục AI mới từ quyết định thủ công hoặc tự đóng vụ. — Snapshot: C81 trung bình 0.7, Bình 5/HEAVY; Mai đã chọn Vi phạm thay giữ bài; K81 Mở có dấu yêu cầu ban; Bình vẫn 5 — END:SUCCESS — FR-M08-07.04, FR-M08-07.05, FR-M08-09.11, FR-M08-14.11, BR-M08-36, BR-M08-49, FR-M12-02.21 |

#### SC-M08-006/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống từ chối quyết định xét không còn hợp lệ; không phục hồi comment ẩn điểm cao hoặc staff ẩn chỉ vì bỏ/lật chế tài. — P81 đã Bình thường; hoặc C81 bị AI ẩn ≥0.9/staff ẩn, không phải mục trung bình chờ xét — END:REJECTED — FR-M08-07.07, BR-M08-22, BR-M08-54 |

#### SC-M08-006/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-MAI — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46 |

#### SC-M08-006/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống loại vụ khỏi tập được nhìn thấy/nhận và từ chối yêu cầu trực tiếp; không trả dữ liệu tố cáo hoặc cấp quyền xử lý. — target type=post/comment/account, owner=MOD-HOA — END:REJECTED — FR-M08-02.09, FR-M08-03.09, BR-M08-46 |

#### SC-M08-006/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống kiểm hiện tại và từ chối tác động ngoài vụ đang giữ; không áp biện pháp/kết luận thành công. — K81 holder Hoa hoặc target không thuộc vụ Mai giữ; dữ liệu đã áp trước đó giữ nguyên — END:REJECTED — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |

#### SC-M08-006/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống từ chối quyền cũ, giữ biện pháp đã có, cho biết vụ Mở chưa ai giữ; không tự đóng vụ. — holder=trống sau 30 phút không hoạt động hợp lệ — E10.2 — FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09, BR-M08-48 |
| E10.2 | ACT-008 | Mai chọn Nhận xử lý lại K81. — Mai vẫn đủ quyền/phạm vi, vụ chưa bị người khác nhận — E10.3 — FR-M08-03.01 |
| E10.3 | SYSTEM | Hệ thống kiểm lại điều kiện nhận và gắn duy nhất Mai làm người giữ, trả quyền hiện tại; không log nhận. — holder Mai; activity=T; biện pháp đã có không bị rollback — M3 — FR-M08-03.01, FR-M08-03.02, FR-M08-03.05, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-16.07, BR-M08-08 |

#### SC-M08-006/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | ACT-008 | Mai xác định P81 điểm 0.7 vi phạm, chọn Ẩn bài và có cảnh cáo tác giả. — P81 Bị gắn cờ, đúng K81 do Mai giữ; Bình USER 2/LIGHT, chưa HEAVY — E11.2 — FR-M08-07.02, FR-M08-07.05, BR-M08-23 |
| E11.2 | SYSTEM | Hệ thống kiểm lại quyền giữ/phạm vi/trạng thái chờ, chuyển P81 Bị ẩn, ghi log ẩn và trừ ngay 10 điểm từ 5 Post Star × 2 điểm/Star, ghi số điểm đã trừ; trả quyết định nội dung và lựa chọn cảnh cáo riêng. Chưa tự tăng cảnh cáo. — P81 Bị gắn cờ→Bị ẩn; điểm Bình 100→90, khoản trừ P81=10 điểm (5 Post Star × 2); số lần vẫn 2/LIGHT trước chọn cảnh cáo — E11.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, FR-M08-06.01, FR-M08-06.02, FR-M08-06.03, FR-M08-06.04, FR-M08-06.05, FR-M08-06.06, BR-M08-16, FR-M12-02.10, FR-M12-02.11, FR-M12-02.01, BR-M12-05 |
| E11.3 | ACT-008 | Mai chọn Cảnh cáo Bình và ghi lý do vi phạm đã xác định. — K81 vẫn Mở do Mai giữ; Bình USER, chưa HEAVY; lý do=Quấy rối — E11.4 — FR-M08-10.01 |
| E11.4 | SYSTEM | Hệ thống kiểm lại staff/phạm vi/giữ vụ, target không Mod/Admin đối với Mod và chưa HEAVY; ghi cảnh cáo do Mai ra với lý do/vụ, tăng số lần và tính mức. Reset thử thách đúng mức từ T, áp hạn chế riêng tư; ghi log và sự kiện app kèm khiếu nại, trả đã cảnh cáo. Không tự ẩn nội dung/ban hoặc đóng vụ. — Bình: số lần 2→3, mức mới MEDIUM, hạn=T+10×24 h; record issuer=Mai; K81 Mở; cảnh cáo chỉ app, không email — END:SUCCESS — FR-M08-10.01, FR-M08-10.02, FR-M08-10.03, FR-M08-10.04, FR-M08-10.05, FR-M08-10.06, FR-M08-10.07, FR-M08-10.08, FR-M08-10.09, FR-M08-10.10, FR-M08-10.11, FR-M08-09.11, FR-M08-14.11, BR-M08-17, BR-M08-18, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-36, BR-M08-43, BR-M08-46, BR-M08-48, BR-M08-53 |

#### SC-M08-006/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | ACT-007 | An mở nội dung đang chờ xét của K81. — P81 Bị gắn cờ; holder An — E12.2 — FR-M08-07.06 |
| E12.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ, vụ và nội dung còn chờ xét; trả nội dung, loại/điểm AI và các quyết định tương ứng, không tự tăng cảnh cáo. — P81 Bị gắn cờ; nhóm Quấy rối, điểm minh họa 0.7 — E12.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E12.3 | ACT-007 | An quyết định giữ bài vì không vi phạm. — P81; giữ bài, không cảnh cáo — E12.4 — FR-M08-07.01 |
| E12.4 | SYSTEM | Hệ thống kiểm lại guard, chuyển P81 về Bình thường và trả kết quả đã xét. Không tự kết luận vụ hoặc đồng nhất quyết định nội dung với chế tài tác giả. — P81 Bị gắn cờ→Bình thường; K81 vẫn Mở, holder An; số cảnh cáo không tăng — END:SUCCESS — FR-M08-07.01, FR-M08-07.05, FR-M08-07.07, BR-M08-23, BR-M08-48 |

#### SC-M08-006/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | ACT-002 | Người yêu cầu chọn xét và quyết định nội dung đang chờ sau ai. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E13.2 — FR-M08-07.06 |
| E13.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |

#### SC-M08-006/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | ACT-001 | Người yêu cầu chọn xét và quyết định nội dung đang chờ sau ai. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E14.2 — FR-M08-07.06 |
| E14.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |

#### SC-M08-006/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | ACT-007 | An mở nội dung đang chờ xét của K81. — P81 Bị gắn cờ; holder An — E15.2 — FR-M08-07.06 |
| E15.2 | SYSTEM | Hệ thống kiểm staff/phạm vi/quyền giữ, vụ và nội dung còn chờ xét; trả nội dung, loại/điểm AI và các quyết định tương ứng, không tự tăng cảnh cáo. — P81 Bị gắn cờ; nhóm Quấy rối, điểm minh họa 0.7 — E15.3 — FR-M08-07.01, FR-M08-07.02, FR-M08-07.03, FR-M08-07.04, FR-M08-07.05, FR-M08-07.06, FR-M08-07.07, FR-M08-07.08, FR-M08-07.09, FR-M08-07.10, BR-M08-23, BR-M08-36, BR-M08-46, BR-M08-48, BR-M08-49, FR-M12-02.21, BR-M08-44, FR-M08-02.04, FR-M08-02.06, FR-M08-02.09, FR-M08-03.06, FR-M08-03.07, FR-M08-03.09, FR-M08-03.02, FR-M08-03.03, FR-M08-03.04, FR-M08-03.08, BR-M08-08, BR-M08-09 |
| E15.3 | ACT-007 | An quyết định giữ bài vì không vi phạm. — P81; giữ bài, không cảnh cáo — E15.4 — FR-M08-07.01 |
| E15.4 | SYSTEM | Hệ thống kiểm lại guard, chuyển P81 về Hoa thường và trả kết quả đã xét. Không tự kết luận vụ hoặc đồng nhất quyết định nội dung với chế tài tác giả. — P81 Bị gắn cờ→Hoa thường; K81 vẫn Mở, holder An; số cảnh cáo không tăng — END:SUCCESS — FR-M08-07.01, FR-M08-07.05, FR-M08-07.07, BR-M08-23, BR-M08-48 |

#### SC-M08-006/E16 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E16.1 | ACT-007 | An yêu cầu xét và quyết định nội dung đang chờ sau ai đối với vụ của chính mình. — target type=post/comment/account; owner=ADM-AN; không phải nhóm — E16.2 — FR-M08-07.06 |
| E16.2 | SYSTEM | Hệ thống loại vụ khỏi phạm vi nhìn thấy/nhận và từ chối truy cập/xử lý đối tượng của chính An theo nguồn, không cấp quyền nhờ role Admin. — Không trả dữ liệu tố cáo/không áp biện pháp — END:REJECTED — FR-M08-02.06, FR-M08-03.07, BR-M08-46, BR-M08-55 |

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
| FR-M03-06.01 | Hệ thống phải hiển thị cho Mod và Admin các bài Chờ duyệt đang nằm trong hàng chờ duyệt. |
| FR-M03-06.02 | Khi Mod hoặc Admin chấp nhận một bài Chờ duyệt, hệ thống phải chuyển bài sang Đã đăng. |
| FR-M03-06.03 | Khi Mod hoặc Admin từ chối một bài Chờ duyệt, hệ thống phải chuyển bài sang Bị từ chối và lưu lý do từ chối. |
| FR-M03-06.04 | Nếu Mod hoặc Admin từ chối bài mà không nhập lý do, hệ thống phải từ chối thao tác. |
| FR-M03-06.05 | Hệ thống phải hiển thị lý do từ chối cho tác giả của bài Bị từ chối. |
| FR-M03-06.06 | Nếu người duyệt khác Mod và Admin, hệ thống phải từ chối. |
| FR-M03-06.07 | Nếu bài không còn ở trạng thái Chờ duyệt khi Mod hoặc Admin duyệt, hệ thống phải từ chối thao tác duyệt. |
| FR-M03-07.06 | Nếu người chưa đăng nhập thực hiện thao tác khác ngoài xem bài viết và xem lịch sử sửa, hệ thống phải từ chối. |
| BR-M03-23 | Kích hoạt |
| BR-M03-25 | Ràng buộc |
| FR-M08-02.04 | Nếu người mở hàng chờ không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-02.06 | Hệ thống phải không hiển thị cho một Mod hoặc Admin các vụ nhắm vào bài viết, bình luận hoặc tài khoản của chính người đó (BR-M08-46). |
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
| FR-M08-14.11 | Khi người đang ở mức HEAVY bị xác định vi phạm tiếp (AI cho điểm từ 0,9 trở lên, hoặc Mod kết luận vi phạm trong vụ), hệ thống phải đánh dấu vụ của nội dung đó là yêu cầu ban, mở vụ nếu nội dung chưa có vụ Mở (BR-M08-36). |
| FR-M08-16.07 | Hệ thống phải không ghi nhật ký việc nhận và tự nhả vụ (BR-M08-39). |
| BR-M08-08 | Ràng buộc |
| BR-M08-09 | Kích hoạt |
| BR-M08-16 | Ràng buộc |
| BR-M08-17 | Ràng buộc |
| BR-M08-18 | Sự kiện |
| BR-M08-22 | Suy diễn |
| BR-M08-23 | Suy diễn |
| BR-M08-28 | Tính toán |
| BR-M08-29 | Ràng buộc |
| BR-M08-31 | Ràng buộc |
| BR-M08-32 | Ràng buộc |
| BR-M08-36 | Kích hoạt |
| BR-M08-43 | Ràng buộc |
| BR-M08-44 | Sự kiện |
| BR-M08-46 | Ràng buộc |
| BR-M08-48 | Sự kiện |
| BR-M08-49 | Kích hoạt |
| BR-M08-53 | Sự kiện |
| BR-M08-54 | Sự kiện |
| BR-M08-55 | Ràng buộc |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Queue loại bài đang scan/hàng nhóm; claim race mộtwinner; hết 30 phút phải nhận lại.
- IMP-02: APPROVE và REJECT là hai request, không chạy cả hai; reject trống 400 không state change.
- IMP-03: Giữ FLAGGED→NORMAL nhưng case OPEN; medium comment keep hidden khi vi phạm; optional warning guard HEAVY.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M08-003 | NOTE-M08-03; FR-M08-09.11/12; BR-M08-28/36; AUT003/004 | Nhiều nội dung cùng tác giả trong một lô quét qua biên HEAVY chưa chốt thứ tự đồng thời. Giữ mỗi nội dung một cảnh cáo khi đủ điều kiện và guard đã HEAVY không tăng; không tự định serialization, cảnh cáo thứ 7 hoặc AI ban. | UC-M08-014, AUT003/004 / lô quét qua HEAVY | yes | open | - |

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop--dark.dc.html) | `fae6b7b2bc75c7448ec7331e62cb3794f0b32627df06759ed53d7063e5df310d` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop.dc.html) | `ccd17b2cad0b73f3ef42cfe79c835565ba8c964a2f9c412244925681926facd8` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M03-05--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--empty--desktop.dc.html) | `4e240d6fe58aa967711ae1f6268b120c6e9730cd443fab3fdcee01a011108a6c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M03-05--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--error--desktop.dc.html) | `945717790b5887ed796420dc34545b7e4f97810c28a9049ec02c8ad5a2839765` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M03-05--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--loading--desktop.dc.html) | `861d41eb511909bb5aaf0c9037caefd7452d902bec965599a2fde5e4063226f7` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M03-05--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--validation--desktop.dc.html) | `ac4a2f0b545b563858997e8da04c48bbccfbf458cddb139f6f7e32620c95d553` |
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

### Adapter audit và source Common thực

`AdministrationAuditAdapter.append(AuditEntry)` là adapter đề xuất của workflow, không tạo Common AuditService trùng. Adapter gọi `AuditCommandService.moderation(ModerationEntry)` và/hoặc `admin(AdminEntry)` theo đúng danh sách/actor nguồn. Hai method Common thực trả void; `AuditRef` chỉ là descriptor `{kind,targetId,createdAt}` do adapter dựng, không giả định có ID log được Common trả. Caller mở transaction REQUIRED, adapter không REQUIRES_NEW, không async, không nuốt lỗi persistence.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java), SHA-256 `3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15`.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java), SHA-256 `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528`.


### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
