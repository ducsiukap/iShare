# Thiết kế tĩnh: giao diện và biểu đồ lớp cho từng chức năng

Trích nội dung và hình từ bản HTML đã xuất của bài hướng dẫn. [Software: Art of Design and Programming](https://softwaredesign.home.blog/tutorials/he-thong-quan-li-dang-ki-tin-chi-va-diem-sinh-vien/thiet-ke-tinh-giao-dien-va-bieu-do-lop-cho-tung-chuc-nang/)

## Các bước thực hiện

Đầu vào là biểu đồ lớp pha phân tích, tiến hành các bước như sau:

- Bước 1: Thiết kế giao diện cho các giao diện xuất hiện trong biểu đồ.
- Bước 2: Đề xuất các lớp giao diện tương ứng với ngôn ngữ lập trình và nền tảng hệ thống. Ví dụ hệ thống chạy trên ứng dụng máy bàn, hệ thống chạy trên nền web, hệ thống chạy trên nền tảng thiết bị di động.
  - Đề xuất tên lớp tương ứng. Có thể tách, gộp các lớp giao diện so với pha phân tích
  - Thiết kế các thuộc tính đã liệt kê trong pha phân tích.
  - Bổ sung các thuộc tính ẩn để chứa thông tin cần thiết để xử lí và trao đổi qua lại giữa các lớp giao diện.
- Bước 3: Đề xuất các lớp truy xuất dữ liệu (DAO), nếu có.
  - Nên thiết kế dạng Interface hoặc kế thừa từ lớp trừu tượng để có thể dùng chung kết nối vào CSDL cho toàn hệ thống để tiết kiệm tài nguyên.
  - Thường, nếu lớp thực thể trong pha phân tích cần phương thức, hành động nào thì nên đề xuất lớp DAO cho lớp thực thể tương ứng, và gán phương thức đang xem xét cho lớp vùa đề xuất.
  - Với mỗi phương thức của lớp DAO, cần lưu ý thiết kế tên gợi nhớ, các tham số đầu vào, các tham số đầu ra.
- Bước 4: Bổ sung các lướp thực thể liên quan đến modul. Giữ nguyên quan hệ giữa các thực thể như các quan hệ giữa chúng trong biểu đồ lớp thực thể.

## a. Thiết kế tĩnh modul đăng kí học

- Tầng giao diện có các trang jsp: gdChinhSV, gdChonnganh, gdDangki, gdChonMH, gdChonLHP, và doLuuDK.
- Tầng thao tác với dữ liệu có các lớp DAO, KihocDAO, SinhvienKhoaDAO, MonhocKihocDAO, LophocphanDAO, DangkihocDAO.
- Tầng thực thể gồm tất cả các thực thể liên quan. Hình 4.3: Thiết kế giao diện cho modul đăng kí học

![a. Thiết kế tĩnh modul đăng kí học (image-8)](figures/image-8.png)

![a. Thiết kế tĩnh modul đăng kí học (image-9)](figures/image-9.png)

## b. Thiết kế tĩnh modul nhập điểm

- Các lớp giao diện là các trang jsp: gdChinhGV, gdMonhoc, gdLophocphan, gdDiem, doLuudiem.
- Các lớp tầng truy cập dữ liệu DAO: DAO, KihocDAO, MonhocKihocDAO, LophocphanDAO, DangkihocDAO.
- Các lớp thực thể liên quan

![b. Thiết kế tĩnh modul nhập điểm (image-10)](figures/image-10.png)

![b. Thiết kế tĩnh modul nhập điểm (image-11)](figures/image-11.png)

## c. Thiết kế tĩnh modul xem thống kê loại học lực

- Tầng giao diện gồm các trang jsp: gdChinhQL, gdChonTK, gdTKHocluc, gdTKHLSinhvien, gdTKDiemSV, gdDiemMHSV.
- Tầng xử lí truy cập dữ liệu: DAO, KihocDAO, TKHoclucDAO, TKSinhvienDAO, DangkihocDAO.
- Các lớp thực thể liên quan.

![c. Thiết kế tĩnh modul xem thống kê loại học lực (image-12)](figures/image-12.png)

![c. Thiết kế tĩnh modul xem thống kê loại học lực (image-13)](figures/image-13.png)
