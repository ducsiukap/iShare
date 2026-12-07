# Điều chỉnh AI tổng và từng phạm vi — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Admin config→effective AI gates, không viết lại provider adapter AI.

Boundary cụ thể: `AdminSettingsPage`; route và trạng thái theo handoff, kiểm quyền lại ở server.

FR giữ trạng thái đã chốt; US/SC giữ trạng thái chờ duyệt/đang soạn theo header nguồn bên dưới. ARCH v 0.11, ADR-001/003 và PLAN-002 quyết định ownership. Signatures/DTO/mutators/index bổ sung là thiết kế cần implement, không khẳng định entity skeleton đã có service.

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
| switches | in/out | AI_ENABLED, AI_SEARCH, AI_MODERATION, AI_TOPIC_SUGGESTION; controlledboolean, khôngtogglemù; current DTO từ server. |
| pending / error / result | out/sub | Mỗi switch pending riêng, disabled khi đang lưu; error rollback UI/refetch chứ không show commit giả. |

### SC-M10-008 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-007 | Bảo đặt Search AI từ Bật sang Tắt. | Tổng=true; Search=true; Moderation=true; Topic suggestion=true; value Search=false | M2 | FR-M10-09.01, FR-M10-09.02 |
| M2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. | Search: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} | END:SUCCESS | FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. Dữ liệu kết quả theo bước: Search: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} |
| E1.2 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. Dữ liệu kết quả theo bước: Search: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=False; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} |
| E2.2 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Bật và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. Dữ liệu kết quả theo bước: Search: Tắt→Bật; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': False, 'Moderation': True, 'Topic suggestion': True} |
| E3.2 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Moderation, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Moderation, đối tượng Moderation, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. Dữ liệu kết quả theo bước: Moderation: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=False; riêng={'Search': True, 'Moderation': False, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} |
| E4.2 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Moderation, lưu bền Bật và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Moderation, đối tượng Moderation, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. Dữ liệu kết quả theo bước: Moderation: Tắt→Bật; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': False, 'Topic suggestion': True} |
| E5.2 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Topic suggestion, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Topic suggestion, đối tượng Topic suggestion, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. Dữ liệu kết quả theo bước: Topic suggestion: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=False; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': False}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} |
| E6.2 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Topic suggestion, lưu bền Bật và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Topic suggestion, đối tượng Topic suggestion, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. Dữ liệu kết quả theo bước: Topic suggestion: Tắt→Bật; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': False} |
| E7.4 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Tổng, lưu bền Bật và áp cho mọi thao tác sau T2 (10/11 10:01+07), không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Tắt, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Tổng, đối tượng Tổng, lý do tùy chọn không nhập, thời điểm T2 (10/11 10:01+07); giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. Dữ liệu kết quả theo bước: Tổng: Tắt→Bật; thời điểm đổi T2 (10/11 10:01+07); các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': False, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': False, 'Topic suggestion': True} |
| E8.4 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Tổng, lưu bền Bật và áp cho mọi thao tác sau T2 (10/11 10:01+07), không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Tổng, đối tượng Tổng, lý do tùy chọn không nhập, thời điểm T2 (10/11 10:01+07); giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. Dữ liệu kết quả theo bước: Tổng: Tắt→Bật; thời điểm đổi T2 (10/11 10:01+07); các công tắc khác không tự reset; Tổng=True; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': False, 'Moderation': True, 'Topic suggestion': True} |
| E9.1 | SUCCESS | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. Lỗi tạm thời của một lời gọi khác do M13/module gọi xử lý, không tự đổi thêm công tắc hoặc thêm retry tầng M10. Dữ liệu kết quả theo bước: Search: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} |
| E10.2 | REJECTED | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. Dữ liệu kết quả theo bước: Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn |
| E11.2 | REJECTED | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. Dữ liệu kết quả theo bước: Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn |
| E12.2 | REJECTED | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. Dữ liệu kết quả theo bước: Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class AdminSettingsPage {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -fieldErrors Map~String_String~
        -view SwitchReceipt nullable
        +read(input) Promise~SystemSettingsView~
        +set(input) Promise~SwitchReceipt~
      }
    }
    namespace API {
      class AdministrationApi {
        +read(input) Promise~SystemSettingsView~
        +set(input) Promise~SwitchReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class SwitchReceipt {
        +name ConfigSwitchName
        +enabled boolean
        +changedAt Instant
      }
    }
    AdminSettingsPage --> AdministrationApi
    AdministrationApi --> SharedApi
    AdminSettingsPage --> SwitchReceipt
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M10-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-04--default--desktop--dark.dc.html): đã đọc control/label: “H”, “Cấu hình hệ thống”, “Công tắc AI”, “AI tổng Tắt thì mọi tính năng AI dừng; các module dùng cách dự phòng của mình.”, “Search Tìm theo ngữ nghĩa; tắt thì chỉ tìm theo từ khóa.”, “Moderation Quét bài trước khi đăng và quét luồng bình luận; tắt thì chỉ dựa vào báo cáo.”, “Topic suggestion Nút Gợi ý chủ đề trong trình soạn; tắt thì chọn Chủ đề thủ công.”, “Vận hành”, “Chế độ bảo trì Bật thì chỉ tài khoản ADMIN đăng nhập được.”, “Tạm dừng đăng ký Bật thì không tạo được tài khoản mới, kể cả qua Google.”, “Cờ tính năng”, “Nhóm (Group)”.
- [SCR-M10-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-04--default--desktop.dc.html): đã đọc control/label: “H”, “Cấu hình hệ thống”, “Công tắc AI”, “AI tổng Tắt thì mọi tính năng AI dừng; các module dùng cách dự phòng của mình.”, “Search Tìm theo ngữ nghĩa; tắt thì chỉ tìm theo từ khóa.”, “Moderation Quét bài trước khi đăng và quét luồng bình luận; tắt thì chỉ dựa vào báo cáo.”, “Topic suggestion Nút Gợi ý chủ đề trong trình soạn; tắt thì chọn Chủ đề thủ công.”, “Vận hành”, “Chế độ bảo trì Bật thì chỉ tài khoản ADMIN đăng nhập được.”, “Tạm dừng đăng ký Bật thì không tạo được tài khoản mới, kể cả qua Google.”, “Cờ tính năng”, “Nhóm (Group)”.
- [SCR-M10-04--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-04--error--desktop.dc.html): đã đọc control/label: “H”, “Cấu hình hệ thống”, “Công tắc AI”, “AI tổng Tắt thì mọi tính năng AI dừng; các module dùng cách dự phòng của mình.”, “Search Tìm theo ngữ nghĩa; tắt thì chỉ tìm theo từ khóa.”, “Moderation Quét bài trước khi đăng và quét luồng bình luận; tắt thì chỉ dựa vào báo cáo.”, “Topic suggestion Nút Gợi ý chủ đề trong trình soạn; tắt thì chọn Chủ đề thủ công.”, “Vận hành”, “Chế độ bảo trì Bật thì chỉ tài khoản ADMIN đăng nhập được.”, “Tạm dừng đăng ký Bật thì không tạo được tài khoản mới, kể cả qua Google.”, “Cờ tính năng”, “Nhóm (Group)”.

## 4. Server: declaring owner, implementation và entity

Boundary là `AdminSettingsController`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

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
        +configSwitch ConfigSwitch nullable
      }
    }
    namespace Entry {
      class AdminSettingsController {
        +execute(principal,input) SwitchReceipt
      }
    }
    namespace Service {
      class AdministrationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) SwitchReceipt
      }
      class SystemSettingsService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan

      }
      class AdministrationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) SwitchReceipt
      }
      class SystemSettingsServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan

      }
    }
    namespace Entities {
      class ConfigSwitch {
        -Long id
        -ConfigSwitchName name
        -SwitchStatus status
        +ConfigSwitch(ConfigSwitchName name, SwitchStatus status)
      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class AdministrationConfigAdapter {
        +readAll(actor ActorContext) SystemSettingsView
        +set(name ConfigSwitchName, enabled boolean) SwitchReceipt
      }
      class AdministrationAuditAdapter {
        +append(entry AuditEntry) AuditRef
      }
      class GateCacheService {
        +invalidateAfterCommit(name ConfigSwitchName) void
      }
    }
    AdministrationWorkflowServiceImpl ..|> AdministrationWorkflowService
    SystemSettingsServiceImpl ..|> SystemSettingsService
    AdministrationWorkflowService --> SystemSettingsService
    AdministrationWorkflowService --> UserAccessService
    AdministrationWorkflowService --> AdministrationConfigAdapter
    AdministrationWorkflowService --> AdministrationAuditAdapter
    AdministrationWorkflowService --> GateCacheService
    AdminSettingsController --> AdministrationWorkflowService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `read` — `GET /api/v1/admin/settings` | `empty` | `SystemSettingsView` | Tải cấu hình |
| `set` — `PUT /api/v1/admin/settings/{switchName}` | `{enabled:boolean, reason?:string}` | `SwitchReceipt` | Lưu giá trị rõ ràng |

Controller `AdminSettingsController`; GET/PUT200 `SwitchReceipt{name, enabled, changedAt}`, read view map name→boolean.400 unknown name/type,403 non Admin. Common ConfigSwitch(name, status)constructor chỉ bootstrap; up date không tạo row mới. AI effective=master AND scope; summary chỉ master. Riêng không reset khi đổi master; AI_OFF là chủ đích khác FAILED. Bật master/Search cho owner embedding backfill đọc nội dung hiện tại, không hứa đã backfill xong, không scan bù/tóm tắt bù. Không đưa AI threshold/probation/deadline 7 dt hành setting. AdminLog mỗi switch actor Admin reason optional; read không audit. In-flight command/cu t over chưa chốt tại GAP004, transaction/cache là proposal ADR không đóng nguồn.

## 6. Call order, transaction và failure

1. `AdministrationWorkflowService.execute(actor ActorContext, input FlowInput) → SwitchReceipt`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `SystemSettingsService.plan(actor ActorContext, input FlowInput) → SwitchReceipt`: Điểm vào System Settings Service nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `AdministrationConfigAdapter.readAll(actor ActorContext) → SystemSettingsView`: Common owner đọc ConfigSwitch; AdministrationkhônginjectCommonrepository, controller chỉ ADMIN.

5. `AdministrationConfigAdapter.set(name ConfigSwitchName, enabled boolean) → SwitchReceipt`: Common owner khóa switch, validate known name và bo ol, setspecifiedvaluekhôngtoggle; persist bền cùng required tx. Giá trị sẽ áp cho yêu cầu sau commit, không xóa dữliệu/chạy backfill đồng bộ.

6. `AdministrationAuditAdapter.append(entry AuditEntry) → AuditRef`: Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

7. `GateCacheService.invalidateAfterCommit(name ConfigSwitchName) → void`: Invalidate configuration/gate cache khi commit, không cửa sổstalechoactionmớinếucachelocalnhiềuprocess. ThiếucơchếdistributedcachephảiđốichiếuADRdeployment, không hứa đồng bộ tức thì chưa test.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as AdminSettingsPage
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Tải cấu hình
    U->>P: read(input)
    P->>A: read(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/admin/settings
    alt valid result
    S-->>H: SystemSettingsView
    H-->>A: typed data
    A-->>P: SystemSettingsView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Lưu giá trị rõ ràng
    U->>P: set(input)
    P->>A: set(input)
    A->>H: apiFetch(path,options)
    H->>S: PUT /api/v1/admin/settings/{switchName}
    alt valid result
    S-->>H: SwitchReceipt
    H-->>A: typed data
    A-->>P: SwitchReceipt
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Tải cấu hình; page lấy empty từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/admin/settings; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Lưu giá trị rõ ràng; page lấy {enabled:boolean, reason?:string} từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng PUT /api/v 1/admin/settings/{switch Name}; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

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
    participant E as AdminSettingsController
    participant C1 as AdministrationWorkflowService
    participant C2 as SystemSettingsService
    participant C3 as UserAccessService
    participant C4 as AdministrationConfigAdapter
    participant C5 as AdministrationAuditAdapter
    participant C6 as GateCacheService
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    opt query request only
    C1->>C4: readAll(actor ActorContext)
    C4-->>C1: SystemSettingsView
    end
    opt matching mutation request only, recheck current guards
    C1->>C4: set(name ConfigSwitchName, enabled boolean)
    C4-->>C1: SwitchReceipt
    end
    C1->>C5: append(entry AuditEntry)
    C5-->>C1: AuditRef
    C1->>C6: invalidateAfterCommit(name ConfigSwitchName)
    C1-->>E: SwitchReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu SystemSettingsService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. SystemSettingsService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Common owner đọc ConfigSwitch; AdministrationkhônginjectCommonrepository, controller chỉ ADMIN.

7. `AdministrationConfigAdapter` trả System Settings View cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Common owner khóa switch, validate known name và bo ol, setspecifiedvaluekhôngtoggle; persist bền cùng required tx. Giá trị sẽ áp cho yêu cầu sau commit, không xóa dữliệu/chạy backfill đồng bộ.

9. `AdministrationConfigAdapter` trả Switch Receipt cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

10. Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

11. `AdministrationAuditAdapter` trả Audit Ref cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

12. Invalidate configuration/gate cache khi commit, không cửa sổstalechoactionmớinếucachelocalnhiềuprocess. ThiếucơchếdistributedcachephảiđốichiếuADRdeployment, không hứa đồng bộ tức thì chưa test.

13. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M10-008

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Đổi riêng Search Bật→Tắt trong khi Tổng đang Tắt | E1.1 | FR-M10-09.06, FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E2 | user-choice | M1 | Bật riêng Search khi Tổng Bật | E2.1 | FR-M10-09.02, FR-M10-09.01, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E3 | user-choice | M1 | Đổi riêng Moderation Bật→Tắt trong khi Tổng đang Tắt | E3.1 | FR-M10-09.06, FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E4 | user-choice | M1 | Bật riêng Moderation khi Tổng Bật | E4.1 | FR-M10-09.02, FR-M10-09.01, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E5 | user-choice | M1 | Đổi riêng Topic suggestion Bật→Tắt trong khi Tổng đang Tắt | E5.1 | FR-M10-09.06, FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E6 | user-choice | M1 | Bật riêng Topic suggestion khi Tổng Bật | E6.1 | FR-M10-09.02, FR-M10-09.01, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E7 | user-choice | M1 | Bảo tắt Tổng rồi bật Tổng lại, giữ từng công tắc riêng | E7.1 | FR-M10-09.03, FR-M10-09.01, FR-M10-09.02, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E8 | user-choice | M1 | Đổi riêng khi Tổng Tắt rồi bật Tổng để dùng giá trị riêng đã lưu | E8.1 | FR-M10-09.06, FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E9 | system | M2 | Một lời gọi AI lỗi tạm thời ở module nhận, không phải cấu hình Tắt | E9.1 | FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24, BR-M13-07 |
| E10 | system | M1 | ACT-001 — Guest chưa có phiên. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M10-09.08, BR-M10-02 |
| E11 | system | M1 | ACT-002 — User thường. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M10-09.08, BR-M10-02 |
| E12 | system | M1 | ACT-008 — Mod hệ thống (kể cả Owner/Group Mod/Admin nhóm chat nhưng không ADMIN hệ thống). Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M10-09.08, BR-M10-02 |

#### SC-M10-008/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | ACT-007 | Bảo tắt công tắc riêng Search khi Tổng đã Tắt. — Trước: Tổng=false; ba riêng=true; yêu cầu riêng=false — E1.2 — FR-M10-09.06 |
| E1.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. — Search: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=False; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | ACT-007 | Bảo bật riêng Search. — Tổng=true; riêng Search=false→true; riêng khác=true — E2.2 — FR-M10-09.02 |
| E2.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Bật và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. — Search: Tắt→Bật; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': False, 'Moderation': True, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-007 | Bảo tắt công tắc riêng Moderation khi Tổng đã Tắt. — Trước: Tổng=false; ba riêng=true; yêu cầu riêng=false — E3.2 — FR-M10-09.06 |
| E3.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Moderation, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Moderation, đối tượng Moderation, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. — Moderation: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=False; riêng={'Search': True, 'Moderation': False, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-007 | Bảo bật riêng Moderation. — Tổng=true; riêng Moderation=false→true; riêng khác=true — E4.2 — FR-M10-09.02 |
| E4.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Moderation, lưu bền Bật và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Moderation, đối tượng Moderation, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. — Moderation: Tắt→Bật; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': False, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-007 | Bảo tắt công tắc riêng Topic suggestion khi Tổng đã Tắt. — Trước: Tổng=false; ba riêng=true; yêu cầu riêng=false — E5.2 — FR-M10-09.06 |
| E5.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Topic suggestion, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Topic suggestion, đối tượng Topic suggestion, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. — Topic suggestion: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=False; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': False}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-007 | Bảo bật riêng Topic suggestion. — Tổng=true; riêng Topic suggestion=false→true; riêng khác=true — E6.2 — FR-M10-09.02 |
| E6.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Topic suggestion, lưu bền Bật và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Topic suggestion, đối tượng Topic suggestion, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. — Topic suggestion: Tắt→Bật; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': False} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | ACT-007 | Bảo tắt AI Tổng. — Tổng=true; Search=true; Moderation=false; Topic suggestion=true — E7.2 — FR-M10-09.03 |
| E7.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Tổng, lưu bền Tắt và áp cho mọi thao tác sau T1 (10/11 10:00+07), không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Tổng, đối tượng Tổng, lý do tùy chọn không nhập, thời điểm T1 (10/11 10:00+07); giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. — Tổng: Bật→Tắt; thời điểm đổi T1 (10/11 10:00+07); các công tắc khác không tự reset; Tổng=False; riêng={'Search': True, 'Moderation': False, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': False, 'Topic suggestion': True} — E7.3 — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E7.3 | ACT-007 | Bảo bật lại AI Tổng ở lần thay đổi tiếp theo. — Tổng=false→true; riêng lưu Search=true, Moderation=false, Topic suggestion=true; lần đổi thứ hai lúc 10:01, sau lần đổi thứ nhất 10:00 — E7.4 — FR-M10-09.02, FR-M10-09.04 |
| E7.4 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Tổng, lưu bền Bật và áp cho mọi thao tác sau T2 (10/11 10:01+07), không cần triển khai lại. AI hiệu lực: Search=Bật, Moderation=Tắt, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Tổng, đối tượng Tổng, lý do tùy chọn không nhập, thời điểm T2 (10/11 10:01+07); giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. — Tổng: Tắt→Bật; thời điểm đổi T2 (10/11 10:01+07); các công tắc khác không tự reset; Tổng=True; riêng={'Search': True, 'Moderation': False, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': False, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | ACT-007 | Bảo tắt Search riêng khi Tổng Tắt. — Tổng=false; Search=true; Moderation/Topic suggestion=true — E8.2 — FR-M10-09.06 |
| E8.2 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Tắt và áp cho mọi thao tác sau T1 (10/11 10:00+07), không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Tắt, Topic suggestion=Tắt; tóm tắt chỉ theo Tổng=Tắt. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T1 (10/11 10:00+07); giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. — Search: Bật→Tắt; thời điểm đổi T1 (10/11 10:00+07); các công tắc khác không tự reset; Tổng=False; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} — E8.3 — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |
| E8.3 | ACT-007 | Bảo bật Tổng ở lần đổi tiếp. — Tổng=false→true; riêng Search đã lưu false, hai riêng khác true; lần đổi thứ hai lúc 10:01, sau lần đổi thứ nhất 10:00 — E8.4 — FR-M10-09.02, FR-M10-09.04, FR-M10-09.06 |
| E8.4 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Tổng, lưu bền Bật và áp cho mọi thao tác sau T2 (10/11 10:01+07), không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Tổng, đối tượng Tổng, lý do tùy chọn không nhập, thời điểm T2 (10/11 10:01+07); giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Bật. — Tổng: Tắt→Bật; thời điểm đổi T2 (10/11 10:01+07); các công tắc khác không tự reset; Tổng=True; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': False, 'Moderation': True, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24 |

#### SC-M10-008/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống kiểm quyền ADMIN hiện tại và đúng công tắc AI/Search, lưu bền Tắt và áp cho mọi thao tác sau T, không cần triển khai lại. AI hiệu lực: Search=Tắt, Moderation=Bật, Topic suggestion=Bật; tóm tắt chỉ theo Tổng=Bật. Giữ các riêng độc lập, không reset khi đổi tổng; tắt chủ đích dùng dự phòng của owner, khác lỗi AI. Khi Tổng và Search cùng bật, M13 xử lý hàng tạo bù theo nội dung hiện tại khi AI trả lời được, không hứa đã tạo bù xong hoặc tạo bù tóm tắt. Ghi thêm nhật ký Admin: người làm Bảo, thao tác đổi AI/Search, đối tượng Search, lý do tùy chọn không nhập, thời điểm T; giữ vĩnh viễn, không sửa/xóa. Trả trạng thái đã lưu Tắt. Lỗi tạm thời của một lời gọi khác do M13/module gọi xử lý, không tự đổi thêm công tắc hoặc thêm retry tầng M10. — Search: Bật→Tắt; thời điểm đổi T; các công tắc khác không tự reset; Tổng=True; riêng={'Search': False, 'Moderation': True, 'Topic suggestion': True}; riêng trước={'Search': True, 'Moderation': True, 'Topic suggestion': True} — END:SUCCESS — FR-M10-09.01, FR-M10-09.02, FR-M10-09.03, FR-M10-09.04, FR-M10-09.05, FR-M10-09.06, FR-M10-09.07, FR-M10-09.08, FR-M10-09.09, BR-M10-04, BR-M10-12, BR-M10-13, BR-M10-14, BR-M10-15, BR-M10-16, FR-M13-03.08, FR-M13-03.10, FR-M13-06.11, FR-M10-10.01, FR-M10-10.03, FR-M10-11.01, FR-M10-11.03, FR-M10-12.01, FR-M10-12.02, BR-M10-02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.04, FR-M10-14.08, FR-M10-14.09, BR-M10-21, BR-M10-22, BR-M10-23, BR-M10-24, BR-M13-07 |

#### SC-M10-008/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | ACT-001 | Người yêu cầu chọn điều chỉnh ai tổng hoặc một phạm vi ai riêng. — Không có quyền ADMIN hiện hành; biết ID/link không cấp quyền — E10.2 — FR-M10-09.08, BR-M10-02 |
| E10.2 | SYSTEM | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. — Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn — END:REJECTED — FR-M10-09.08, BR-M10-02 |

#### SC-M10-008/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | ACT-002 | Người yêu cầu chọn điều chỉnh ai tổng hoặc một phạm vi ai riêng. — Không có quyền ADMIN hiện hành; biết ID/link không cấp quyền — E11.2 — FR-M10-09.08, BR-M10-02 |
| E11.2 | SYSTEM | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. — Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn — END:REJECTED — FR-M10-09.08, BR-M10-02 |

#### SC-M10-008/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | ACT-008 | Người yêu cầu chọn điều chỉnh ai tổng hoặc một phạm vi ai riêng. — Không có quyền ADMIN hiện hành; biết ID/link không cấp quyền — E12.2 — FR-M10-09.08, BR-M10-02 |
| E12.2 | SYSTEM | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. — Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn — END:REJECTED — FR-M10-09.08, BR-M10-02 |

## 10. AUT và rule đầu vào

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
| FR-M10-09.01 | Hệ thống phải có công tắc AI tổng và ba công tắc AI riêng Search, Moderation, Topic suggestion, mỗi công tắc ở trạng thái Bật hoặc Tắt (BR-M10-12, BR-M10-15). |
| FR-M10-09.02 | Khi Admin đổi một công tắc AI, hệ thống phải lưu trạng thái mới và áp dụng cho mọi thao tác sau thời điểm đổi mà không cần triển khai lại (BR-M10-13). |
| FR-M10-09.03 | Trong khi công tắc AI tổng tắt, hệ thống phải coi mọi tính năng AI là tắt, bất kể trạng thái của công tắc riêng (BR-M10-14). |
| FR-M10-09.04 | Trong khi công tắc AI tổng bật, hệ thống phải coi một tính năng AI có công tắc riêng là bật khi và chỉ khi công tắc riêng của nó bật (BR-M10-14, BR-M10-15). |
| FR-M10-09.05 | Hệ thống phải không có công tắc riêng cho tóm tắt AI; tóm tắt chỉ theo công tắc AI tổng (BR-M10-15). |
| FR-M10-09.06 | Khi Admin đổi công tắc AI riêng trong lúc công tắc AI tổng tắt, hệ thống phải lưu trạng thái công tắc riêng và áp dụng nó khi công tắc tổng được bật lại. |
| FR-M10-09.07 | Trong khi một công tắc AI tắt, hệ thống phải để các module dùng cách dự phòng của mình như một trạng thái có chủ đích, không coi là AI lỗi (BR-M10-16). |
| FR-M10-09.08 | Nếu người thao tác không có vai trò ADMIN, hệ thống phải từ chối đổi công tắc AI (BR-M10-02). |
| FR-M10-09.09 | Hệ thống phải không có mục nào trong Admin Panel để đổi hằng số chính sách: thời hạn cảnh cáo, ban, ngưỡng AI, trọng số mức nghiêm trọng, thời gian chờ của AI, hạn của đề xuất, nội dung và phiên bản trang chính sách (BR-M10-04). |
| FR-M10-10.01 | Khi Admin bật hoặc tắt chế độ bảo trì, hệ thống phải lưu trạng thái mới và áp dụng cho mọi thao tác sau thời điểm đổi (BR-M10-13). |
| FR-M10-10.03 | Nếu người thao tác không có vai trò ADMIN, hệ thống phải từ chối đổi chế độ bảo trì (BR-M10-02). |
| FR-M10-11.01 | Khi Admin bật hoặc tắt tạm dừng đăng ký, hệ thống phải lưu trạng thái mới và áp dụng cho mọi thao tác sau thời điểm đổi (BR-M10-13). |
| FR-M10-11.03 | Nếu người thao tác không có vai trò ADMIN, hệ thống phải từ chối đổi tạm dừng đăng ký (BR-M10-02). |
| FR-M10-12.01 | Khi Admin bật hoặc tắt cờ tính năng của Group, Chat hoặc Gamification, hệ thống phải lưu trạng thái mới và áp dụng cho mọi thao tác sau thời điểm đổi (BR-M10-13, BR-M10-19). |
| FR-M10-12.02 | Nếu người thao tác không có vai trò ADMIN, hệ thống phải từ chối đổi cờ tính năng (BR-M10-02). |
| FR-M10-14.01 | Khi Admin hoàn tất một thao tác làm đổi dữ liệu với vai trò Admin, hệ thống phải ghi một mục vào nhật ký thao tác Admin gồm người làm, thao tác, đối tượng, lý do và thời điểm (BR-M10-21, BR-M10-23). |
| FR-M10-14.02 | Hệ thống phải ghi vào nhật ký thao tác Admin: gửi đề xuất làm Mod, làm Admin; giáng cấp Mod; thu hồi vai trò Admin; đổi mỗi công tắc cấu hình; đặt, sửa, gỡ banner; cảnh cáo, bỏ cảnh cáo AI, ban, gỡ ban, ẩn nội dung, ẩn, khóa, mở khóa nhóm, kết luận vụ báo cáo, kết luận khiếu nại; thêm, gộp, xóa Topic; vô hiệu hóa, kích hoạt lại Tag; đổi Topic, Tag trên bài người khác (BR-M10-21). |
| FR-M10-14.04 | Hệ thống phải không cho sửa hoặc xóa một mục nhật ký thao tác Admin đã ghi, và giữ các mục vĩnh viễn (BR-M10-22). |
| FR-M10-14.08 | Hệ thống phải không ghi vào nhật ký thao tác Admin: việc xem trang; việc nhận, nhả vụ báo cáo hay khiếu nại; thao tác Admin làm như người dùng thường (đăng bài, bình luận, Star) (BR-M10-21). |
| FR-M10-14.09 | Hệ thống phải để lý do của mục nhật ký là tùy chọn; với thao tác mà module gốc bắt buộc lý do, mục nhật ký lấy đúng lý do đó (BR-M10-23). |
| BR-M10-02 | Ràng buộc |
| BR-M10-04 | Ràng buộc |
| BR-M10-12 | Sự kiện |
| BR-M10-13 | Ràng buộc |
| BR-M10-14 | Suy diễn |
| BR-M10-15 | Sự kiện |
| BR-M10-16 | Suy diễn |
| BR-M10-21 | Sự kiện |
| BR-M10-22 | Ràng buộc |
| BR-M10-23 | Sự kiện |
| BR-M10-24 | Sự kiện |
| FR-M13-03.08 | Nếu công tắc AI tổng hoặc công tắc Search đang tắt khi một bài cần tạo embedding, hệ thống phải không gọi AI và đưa bài vào hàng chờ tạo bù embedding (BR-M13-26). |
| FR-M13-03.10 | Ở nơi công tắc AI tổng và công tắc Search đều bật, hệ thống phải tạo embedding theo nội dung hiện tại cho các bài trong hàng chờ tạo bù khi AI trả lời được, rồi đưa bài ra khỏi hàng chờ (BR-M13-26). |
| FR-M13-06.11 | Hệ thống phải không đưa bài vào hàng chờ tạo bù cho tóm tắt (BR-M13-26). |
| BR-M13-07 | Sự kiện |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Tắt riêng Search không ảnh hưởng Moderation/Topic; master OFF không reset riêng.
- IMP-02: Admin set const an t 200, required AdminLog; không outboundAI call trong transaction đổi setting.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-04--default--desktop--dark.dc.html) | `5667d01232d6d94f256ae8fa3cc5763837c20faa03539d4a3516278eea16c65e` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-04--default--desktop.dc.html) | `bd2fb714cd6bbb401033b6002ee9f247af0a4d80b64e8ef9aa4e3c9307111eb3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-04--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-04--error--desktop.dc.html) | `60fc04e7512ff4a9f866dd04fd7fcd08ce5a0c6e2175eb3ee60e7009df04dd4f` |

### Adapter audit và source Common thực

`AdministrationAuditAdapter.append(AuditEntry)` là adapter đề xuất của workflow, không tạo Common AuditService trùng. Adapter gọi `AuditCommandService.moderation(ModerationEntry)` và/hoặc `admin(AdminEntry)` theo đúng danh sách/actor nguồn. Hai method Common thực trả void; `AuditRef` chỉ là descriptor `{kind,targetId,createdAt}` do adapter dựng, không giả định có ID log được Common trả. Caller mở transaction REQUIRED, adapter không REQUIRES_NEW, không async, không nuốt lỗi persistence.

### Adapter cấu hình và source Common thực

`AdministrationConfigAdapter` là adapter đề xuất của Administration/workflow. `readAll` dùng `FeatureSwitchService.snapshot()` rồi map `SystemSettingsView`; `set(name,enabled)` đổi boolean sang `SwitchStatus.ON/OFF`, gọi `FeatureSwitchService.set(name,status)` trả void và dựng receipt từ snapshot đã lưu; không thêm method Common set trả receipt. `isAiOn(AiFeature)` ánh xạ sang `ConfigSwitchName.AI_MODERATION/AI_SEARCH/AI_TOPIC_SUGGESTION` rồi gọi Common `isAiOn(ConfigSwitchName)`. `ensureDefaults` dùng `initializeDefaults()` chỉ insert missing, không ghi đè cờ Admin. Bootstrap marker/root/config transaction thuộc workflow; adapter không thay semantics đã khởi tạo.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java), SHA-256 `3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15`.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java), SHA-256 `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528`.


### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
