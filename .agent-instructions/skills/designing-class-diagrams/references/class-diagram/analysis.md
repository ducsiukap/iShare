# Biểu đồ lớp modul (phân tích)

Trích nội dung và hình từ bản HTML đã xuất của bài hướng dẫn. [Software: Art of Design and Programming](https://softwaredesign.home.blog/tutorials/he-thong-quan-li-dang-ki-tin-chi-va-diem-sinh-vien/bieu-do-lop-modul-phan-tich/)

## Các bước thực hiện

Tóm tắt các bước thực hiện để vẽ biểu đồ lớp pha phân tích:

- Bước 1: Mỗi giao diện xuất hiện có thể đề xuất thành một lớp biên.
- Bước 2: Với mỗi giao diện, xem xét cần các thành phần nào để nhận dữ liệu vào, hiện dữ liệu lên, hay submit dữ liệu vào hệ thống. Mỗi thành phần như vậy đề xuất thành một thuộc tính của giao diện, đặt tên với các tiền tố tương ứng:
  - in: tiền tố của tên thuộc tính nhận dữ liệu vào (ô text, ô chọn….)
  - out: tiền tố của tên thuộc tính hiện dữ liệu lên (bảng biểu, thông báo…)
  - sub: tiền tố của tên thuộc tính để submit dữ liệu (nút nhấn, liên kết…)
- Bước 3: Với mỗi chức năng phải thực hiện tầng dưới tầng giao diện, thực hiện đề xuất phương thức:
  - Đề xuất tên phương thức (có thể đặt tên gợi nhớ, và tuân thủ code convention)
  - Xác định tham số đầu vào là gì, tham số đầu ra là gì.
  - Đề xuất gán hành động tương ứng với chức năng này cho lớp thực thể nào. Theo nguyên tắc:
    - Nếu tham số đầu ra liên quan lớp thực thể nào thì gán phương thức này cho lớp đó
    - Nếu không, xét tham số đầu vào. Nếu tham số đầu vào chỉ liên quan đến 1 thực thể thì gán phương thức này cho thực thể đó. Nếu tham số vào liên quan đến hai hay nhiều thực thể, thì tìm thực thể nào nhỏ nhất mà chứa được càng nhiều càng tốt các tham số đầu vào, gán phương thức này cho lớp thực thể đó.
- Vẽ biểu đồ lớp pha phân tích cho từng modul.

Lưu ý khi vẽ biểu đồ lớp pha phân tích:

- Tên lớp, tên thuộc tính có thể dùng ngôn ngữ tự nhiên vẫn được, tuy nhiên, nên đặt tên theo chuẩn code convention để vào pha thiết kế đỡ phải thay đổi.
- Thuộc tính chưa cần kiểu dữ liệu
- Quan hệ giữa các lớp thực thể phải thống nhất, đồng bộ với quan hệ giữa chúng trong biểu đồ lớp thực thể đã vẽ ở bước trước.

## a. Phân tích tĩnh modul đăng kí học

- Ban đầu, giao diện chính của sinh viên -> đề xuất lớp GDChinhSV, cần các thành phần:
  - chọn đăng kí học: kiểu submit
- Bước 2, giao diện chọn kì học, ngành học -> đề xuất lớp GDChonnganh, cần có các thành phần:
  - Chọn ngành học để đăng kí: vừa input, vừa output
  - Chọn kì học: vừa input, vừa output
  - Nút chọn tiếp tục: kiểu submit
- Để có danh sách ngành học để chọn ở bước 2, cần xử lí dưới hệ thống:
  - Tìm các ngành học của sinh viên
  - input: sinh viên
  - output: danh sách Khoa
  - đề xuất phương thức getKhoacuaSV(), gán cho lớp Khoa.
- Để có danh sách kì học đnag mở đăng kí, cần xử lí bên dưới hệ thống:
  - Tìm các kì học đang mở đăng kí
  - input: không có
  - output: danh sách Kihoc
  - đề xuất phương thức getKihocDangki(), gán vào lớp Kihoc
- Bước 4, giao diện đăng kí -> đề xuất lớp GDDangki, cần có các thành phần:
  - Bảng danh sách các môn học: vừa output, vừa submit
  - Nút tiếp tục, nút lưu: kiểu submit
- Để có danh sách các đăng kí đã có, cần xử lí bên dưới hệ thống:
  - Tìm các môn học/lớp học phần đã đăng của sinh viên ở kì học đã chọn
  - input: học kì, sinh viên
  - output: danh sách Dangkihoc
  - đề xuất phương thức getDangkicuaSV(), gán vào lớp Dangkihoc

- Bước 6, giao diện chọn môn học -> đề xuất lớp GDMonhoc, cần các thành phần:
  - bảng danh sách các môn học có thể đăng kí: vừa output, vừa submit
- Để hiển thị được danh sách các môn học, cần xử lí trước dưới hệ thống:
  - Tìm các môn học có thể dăng kí của sinh viên
  - input: sinh viên, kì học
  - output: danh sách Monhoc
  - đề xuất phướng thức getMonhoccuaSV(), gán cho lớp Monhoc.
- Bước 8, giao diện lớp học phần -> đề xuất lớp GDLophocphan, cần có:
  - bảng danh sách lớp học phần: vừa output, vừa submit
- Để hiển thị danh sách lớp học phần, cần xử lí trước từ dưới hệ thống:
  - Tìm các lớp học phần của môn học
  - input: monhoc, kì học
  - output: danh sách Lophocphan
  - đề xuất phương thức getLHPcuaMH(), gán cho lớp Lophocphan.

Kết quả thu được biểu đồ lớp cho modul đăng kí học như trong hình sau

![a. Phân tích tĩnh modul đăng kí học (image-5)](figures/image-5.png)

## b. Phân tích tĩnh cho modul nhập điểm

- Ban đầu, giao diện chính của giảng viên -> đề xuất lớp GDChinhGV, cần có:
  - chọn nhập/sửa điểm: kiểu submit
- Bước 2, giao diện chọn kì học -> đề xuất GDKihoc, cần có:
  - danh sách kì học: vừa input, vừa output
  - nút tiếp tục: kiểu submit
- Để có danh sách kì học đang học, cần xử lí dưới hệ thống:
  - Tìm các kì học đnag học
  - input: không có
  - output: danh sách các Kihoc
  - đề xuất phương thức getKihocDanghoc(), gán cho lớp Kihoc.
- Bước 4, giao diện chọn môn học -> đề xuất GDMonhoc, cần có:
  - danh sách các môn học: vừa output, vừa submit
- Sau khi chọn kì học, cần xử lí dưới hệ thống để lấy danh sách môn học:
  - Tìm các môn học của giảng viên đang dạy
  - input: giảng viên, kì học
  - output: danh sách các MonhocDaudiem
  - đề xuất phương thức getMHcuaGV(), gán cho lớp Monhoc.
- Bước 6, giao diện chọn lớp học phần -> đề xuất lớp GDLophocphan, cần có:
  - bảng danh sách lớp học phần: vừa output, vừa submit
- Để có danh sách lớp học phần, cần xử lí trước từ dưới hệ thống:
  - Lấy danh sách các lớp học phần của môn học do giảng viên dạy
  - input: môn học, giảng viên
  - output: danh sách Lophocphan
  - đề xuất phương thức getLHPcuaGV(), gán cho lớp Lophocphan
- Bước 8, giao diện nhập điểm -> đề xuất lớp GDNhapdiem, cần có:
  - Danh sách sinh viên + các đầu điểm: vừa output, vừa input
  - Nút lưu, nút reset: kiểu submit
- Để có danh sách sinh viên, cần xử lí trước từ dưới hệ thống:
  - lấy danh sách sinh viên + các đầu điểm đã có lên
  - input: lớp học phần
  - output: thông tin sinh viên + các đầu điểm thành phần của môn học (Dangkihoc)
  - đề xuất phương thức getDiemSVtheoLHP(), gán cho lớp Dangkihoc.
- Sau khi click lưu điểm, cần xử lí dưới hệ thống:
  - lưu danh sách sinh viên + các đầu điểm vào
  - input: thông tin sinh viên + các đầu điểm thành phần của môn học (Dangkihoc)
  - output: thành công hay không
  - đề xuất phương thức luuDiemSVtheoLHP(), gán cho lớp Dangkihoc.

Kết quả thu được biểu đồ lớp phân tích modul nhập điểm như trong hình sau

![b. Phân tích tĩnh cho modul nhập điểm (image-6)](figures/image-6.png)

## c. Phân tích tĩnh cho modul xem thống kê loại học lực

- Ban đầu, giao diện chính của quản lí -> đề xuất lớp GDChinhQL, cần có
  - chọn xem thống kê: kiểu submit
- Bước 2, giao diện chọn loại thống kê và kì học -> đề xuất lớp GDChonTK, cần có:
  - danh sách loại thống kê: vừa input, vừa output
  - danh sách kì học đã kết thúc: vừa input, vừa output
  - nút xem: kiểu submit
- Đề có danh sách kì học đã kết thúc, cần xử lí trước từ dưới hệ thống:
  - lấy danh sách kì học đã kết thúc
  - input: không có
  - output: tất cả kì học đã kết thúc
  - đề xuất phương thức getKihocDaxong(), gán cho lớp Kihoc
- Bước 4+6, giao diện thống kê loại học lực -> đề xuất lớp GDTKLoaihocluc, cần có:
  - danh sách thống kê loại học lực: output, submit
- Để có dữ liệu thống kê, cần xử lí từ dưới hệ thống:
  - lấy dữ liệu thống kê loại học lực của học kì đã chọn
  - input: học kì
  - output: danh sách TKLoaihocluc
  - đề xuất phương thức getTKHocluc(), gán cho lớp TKLoaihocluc
- Bước 8, giao diện các sinh viên của loại học lực -> GDSVLoaihocluc, cần có:
  - Danh sách các sinh viên + điểm: kiểu output, submit
- Để có danh sách các sinh viên và điểm tổng kết, cần xử lí:
  - lấy danh sách sinh viên + kết quả theo học kì
  - input: loại học lực, học kì
  - output: danh sách TKSinhvien
  - đề xuất phương thức getTKSinhvien(), gán cho lớp TKSinhvien.
- Bước 10, giao diện danh sách điểm các môn học của sinh viên -> lớp GDDiemSV, cần:
  - danh sách điểm các môn học của sinh viên: output, submit
- Để có danh sách điểm các môn học của sinh viên, cần xử lí:
  - lấy danh sách điểm các môn học của sinh viên
  - input: sinh viên, học kì
  - output: danh sách các điểm sinh viên (Dangkihoc)
  - đề xuất phương thức getDSDiemSV(), gán cho lớp Dangkihoc
- Bước 12, giao diện điểm chi tiết môn học -> lớp GDDiemMHcuaSV, cần có:
  - thông tin môn học: output
  - danh sách các đầu điểm và điểm: output
- Để có thoongt in điểm chi tiết, cần xử lí:
  - lấy điểm chi tiết môn học của sinh viên
  - input: môn học, sinh viên
  - output: điểm chi tiết của môn học (Dangkihoc)
  - đề xuất phương thức getDiemMHcuaSV(), gán cho lớp Dangkihoc.

Kết quả thu được biểu đồ lớp phân tích modul xem thống kê loại học lực như trong sau.

![c. Phân tích tĩnh cho modul xem thống kê loại học lực (image-7)](figures/image-7.png)
