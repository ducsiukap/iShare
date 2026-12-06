# Phân tích và thiết kế — Khám phá nội dung thịnh hành

[Vietnamese Doc] · Bản thử nghiệm · [Detail](detail.md) · [Report](report.md)

## Nguồn và phạm vi

[FR-M14](../../../../../../docs/specs/fr/FR-M14.md) mục 02, 03, 07 và [FR-M05](../../../../../../docs/specs/fr/FR-M05.md) mục 05 là nguồn yêu cầu. [US-M14](../../../../../../docs/specs/us/US-M14.md) chờ duyệt, [SC-M14](../../../../../../docs/specs/scenarios/M14/SC-M14.md) đang soạn, đối chiếu UC-M14-001/002, SC-M14-001/002 và AUT-M14-001. [CD-M14](../../data-model/cd/CD-M14.md), [DB-M14](../../data-model/db/DB-M14.md), [DB-M05](../../data-model/db/DB-M05.md), [ARCH-001](../../architecture/ARCH-001-kien-truc-va-skeleton.md) v0.4 chờ duyệt, [handoff](../../../../../../docs/specs/design/handoff/routes.md) SCR-M14-01. `HomeFeedPage` trong mã checkout là placeholder.

Guest và người đăng nhập mở Trending từ trang chủ, chọn Post/Topic/Tag rồi xem thêm trong cùng lượt. Post và taxonomy là nhánh projection của một lượt vì dùng chung quyền công khai, run và phân trang. Bài chỉ thuộc feed chung, Topic/Tag theo M05. Công việc tính lại nền cung cấp run cho cả ba nhánh.

## Phân tích lớp

| Bước | Biên và dữ liệu vào/ra | Hành động và owner |
|---|---|---|
| SC-001 M1–M2 | Trang chủ nhận tab, hiển thị ba mục con và thẻ bài | Mở lượt, giữ run tại lúc mở. Trả trang đầu từ tập có thứ tự của lần tính. |
| SC-001 M3–M6 | Feed nhận cursor, hiển thị danh sách nối tiếp | Duyệt ứng viên trong run, kiểm khả kiến hiện hành, dừng khi không còn ID ứng viên. |
| SC-002 M1–M4 | Tab Topic/Tag nhận loại danh mục, hiển thị tên và điểm | Đọc điểm đã tính theo M05. Topic bị xóa hoặc Tag tắt bị lọc lúc đọc. |
| AUT-M14-001 | Bộ lập lịch cung cấp mốc tính | Tạo điểm Post từ số tương tác còn hiệu lực, tính Topic/Tag trong cửa sổ 7 ngày và ghi một kỳ thống nhất. |

```mermaid
classDiagram
    class TrangTrending {
        inMucCon
        outDanhSach
        subTaiTiep()
    }
    class LuotXem {
        lanTinh
        trangTiepTheo()
    }
    class LanTinh {
        mocTinh
        tapBaiCoThuTu
        tapChuDeCoThuTu
        tapTagCoThuTu
    }
    class DiemBai
    class DiemChuDe
    class DiemTag
    TrangTrending --> LuotXem
    LuotXem "*" --> "1" LanTinh
    LanTinh o-- DiemBai
    LanTinh o-- DiemChuDe
    LanTinh o-- DiemTag
```

![Mô hình phân tích Trending](diagrams/analysis.svg)

## Ánh xạ thiết kế

`HomeFeedPage` giữ `visitId`, `section`, `view` và cache trang cho từng mục. Mục hiện hành được đọc từ route, `nextCursor` chỉ lấy từ server. Mở lại hoặc refresh tạo lượt mới, đổi mục trong cùng tab giữ view và gửi cursor rỗng hoặc dùng lại trang đã đọc. `TrendingList` nhận các projection và điều kiện tải tiếp.

`TrendingController` tạo request có kiểu từ route và query. `TrendingServiceImpl` duyệt run bất biến trong cache và gọi `RankingProjectionRepository` để lọc hiện trạng, `PostCardAssembler` để áp quy tắc ẩn danh. Job tính snapshot bằng bộ đọc tổng hợp và tạo `PostTrendingStat`, `TopicTrendingStat`, `TagTrendingStat`, dùng khóa của thực thể gốc. DB-M14 DD-M14-02 giữ bảng kỳ hiện hành và cache cho lượt đang mở. DB-M05 DD-M05-01 giữ score, newPostCount, computedAt; rank theo thứ tự trong run. Phép chiếu đọc dùng DTO và không sửa Entity. Chi tiết chữ ký, trường ghi, nhánh lỗi theo [detail](detail.md).
