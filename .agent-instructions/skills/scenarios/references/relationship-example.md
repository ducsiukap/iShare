# Ví dụ v1.5 — Đặt đơn qua hai phương thức

[Vietnamese Doc]

Dữ liệu FR/US dưới đây là giả lập, độc lập với sản phẩm iShare. Kịch bản
minh họa một mục tiêu đặt đơn, một include có nhánh từ chối, một extend
có đường nhập lại và một GAP chưa xác định được kết quả hiện tại.

## FR giả lập

| ID | Yêu cầu |
|---|---|
| FR-M91-01.01 | Người mua chọn giỏ hàng và phương thức nhận tại chi nhánh hoặc giao hàng. Hệ thống kiểm tồn, trả báo giá khi đủ tồn và từ chối khi thiếu tồn. Sau khi người mua xác nhận báo giá, hệ thống ghi nhận và trả thông tin đơn. |
| FR-M91-01.02 | Nhận tại chi nhánh cần chọn chi nhánh. Giao hàng cần địa chỉ. Đơn đã ghi nhận lưu phương thức và thông tin tương ứng. |
| FR-M91-01.03 | Sau khi có báo giá và trước khi xác nhận, người mua có thể nhập voucher. Mã hợp lệ cập nhật báo giá. Mã không hợp lệ được báo và người mua có thể bỏ mã để tiếp tục với giá cơ sở. |
| FR-M91-01.04 | Khi Guest yêu cầu đặt đơn, hệ thống yêu cầu đăng nhập trước khi tiếp tục đặt. |

## US giả lập

<!-- uc:actors -->
| id | name | kind |
|---|---|---|
| ACT-911 | Người mua đã đăng nhập | human |
| ACT-912 | Guest | human |

<!-- uc:catalog -->
| id | name | level |
|---|---|---|
| UC-M91-001 | Đặt đơn | Abstract |
| UC-M91-002 | Kiểm tồn | Subfunction |
| UC-M91-003 | Áp dụng voucher | Subfunction |
| UC-M91-004 | Đặt đơn nhận tại chi nhánh | User goal |
| UC-M91-005 | Đặt đơn giao hàng | User goal |

<!-- uc:decomposition -->
| core | sub |
|---|---|
| UC-M91-001 | UC-M91-002 |
| UC-M91-001 | UC-M91-003 |
| UC-M91-001 | UC-M91-004 |
| UC-M91-001 | UC-M91-005 |

| Quan hệ | Điểm gọi, điều kiện và đường trở về |
|---|---|
| UC-M91-001 include UC-M91-002 | Sau chọn phương thức và dữ liệu nhận. Đủ tồn thì trả báo giá, thiếu tồn thì từ chối. |
| UC-M91-003 extend UC-M91-001 | Tại điểm sau báo giá và trước xác nhận khi actor nhập mã. Sau khi áp dụng mã hợp lệ hoặc bỏ mã sai, trở về bước xác nhận. |
| UC-M91-004 và UC-M91-005 chuyên biệt hóa UC-M91-001 | Hai phương thức kế thừa mục tiêu đặt đơn và quy trình chung. Khác dữ liệu để nhận đơn. |

FR và US đã mô tả lời nhắc đăng nhập cho lần truy cập Guest. Đích sau đăng
nhập và kết quả khi thao tác ghi đơn không trả được phản hồi còn thiếu.

## Scenario từ FR và US

<!-- sc:document -->
| key | value |
|---|---|
| module | M91 |
| scope | ALL |
| skill_version | 1.5 |
| status | Đang soạn |
| output_dir | references |
| completed_steps | 1–4 |
| approval_evidence | - |

| Nguồn | Baseline |
|---|---|
| FR/US trong ví dụ này | Dữ liệu giả lập cùng snapshot trong tệp, không có bản nguồn độc lập |

<!-- sc:actors -->
| id | name | kind | source |
|---|---|---|---|
| ACT-911 | Người mua đã đăng nhập | human | FR-M91-01.01 |
| ACT-912 | Guest | human | FR-M91-01.04 |

<!-- sc:decomposition -->
| core | sub | source |
|---|---|---|
| UC-M91-001 | UC-M91-002 | FR-M91-01.01 |
| UC-M91-001 | UC-M91-003 | FR-M91-01.03 |
| UC-M91-001 | UC-M91-004 | FR-M91-01.02 |
| UC-M91-001 | UC-M91-005 | FR-M91-01.02 |

<!-- sc:ucs -->
| id | treatment | scenarios | coverage | rationale | sources |
|---|---|---|---|---|---|
| UC-M91-001 | abstract | SC-M91-001 | SC-M91-001 | Hợp đồng được thực hiện qua hai chuyên biệt | FR-M91-01.01 |
| UC-M91-002 | embedded | SC-M91-001 | SC-M91-001/M2, SC-M91-001/E2.1 | Kiểm tồn tại điểm include | FR-M91-01.01 |
| UC-M91-003 | embedded | SC-M91-001 | SC-M91-001/E3.1, SC-M91-001/E4.1 | Áp dụng mã tại điểm extend | FR-M91-01.03 |
| UC-M91-004 | scenario | SC-M91-001 | SC-M91-001/M1 | Chủ sở hữu BF theo phương thức chuẩn | FR-M91-01.02 |
| UC-M91-005 | specialization | SC-M91-001 | SC-M91-001/E1.1 | Phương thức giao trong cùng mục tiêu đặt đơn | FR-M91-01.02 |

<!-- sc:flows -->
| id | uc | primary | trigger | goal | completion | covered_ucs | rationale | scenario | sources |
|---|---|---|---|---|---|---|---|---|---|
| BF-M91-001 | UC-M91-004 | ACT-911 | Yêu cầu đặt đơn cho giỏ G1 | Đặt đơn theo phương thức đã chọn | Hệ thống ghi nhận và trả thông tin đơn | UC-M91-001, UC-M91-002, UC-M91-003, UC-M91-004, UC-M91-005 | Hai phương thức cùng mục tiêu đặt đơn | SC-M91-001 | FR-M91-01.01, FR-M91-01.02, FR-M91-01.03 |

Các giá trị G1, CN1, địa chỉ A1, mã V1 và báo giá 100.000 đồng hoặc
90.000 đồng là dữ liệu minh họa. Giá cuối là giá người mua xác nhận.

<!-- sc:scenario SC-M91-001 -->
### SC-M91-001

#### 1. Tên kịch bản chuẩn

Đặt đơn theo phương thức đã chọn — BF-M91-001, owner UC-M91-004.

#### 2. Actor thực hiện

ACT-911 khởi tạo đường chuẩn. ACT-912 khởi tạo E5.

#### 3. Tiền điều kiện

Có giỏ G1 để actor yêu cầu đặt đơn. Đường chuẩn dùng phiên người mua
và dữ liệu nhận tại CN1. Tồn kho được kiểm trong lượt đặt đơn.

#### 4. Hậu điều kiện

<!-- sc:post SC-M91-001 -->
| step | result | condition |
|---|---|---|
| M4 | SUCCESS | Đơn G1 được ghi nhận theo phương thức CN1 hoặc A1 và báo giá đã xác nhận. SYSTEM trả thông tin đơn. |
| E2.1 | REJECTED | Không có đơn mới cho lần đặt G1. Actor nhận phản hồi thiếu tồn. |
| E5.2 | REJECTED | Guest nhận yêu cầu đăng nhập, lần đặt hiện tại chưa tạo đơn. Phần sau đăng nhập được truy vết tại GAP-SC-M91-001. |

#### 5. Các sự kiện chính

<!-- sc:main SC-M91-001 -->
| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-911 | Yêu cầu đặt đơn và chọn nhận tại chi nhánh. | Giỏ G1, chi nhánh CN1 | M2 | FR-M91-01.01, FR-M91-01.02 |
| M2 | SYSTEM | Kiểm tồn theo UC-M91-002 và trả báo giá cho phương thức đã chọn khi đủ hàng. | G1 đủ tồn, báo giá cơ sở 100.000 đồng trong dữ liệu mẫu | M3 | FR-M91-01.01 |
| M3 | ACT-911 | Xác nhận đặt theo báo giá hiện hành. | G1, báo giá cuối và thông tin nhận đã chọn | M4 | FR-M91-01.01 |
| M4 | SYSTEM | Ghi nhận đơn và trả thông tin đơn đã đặt. | G1 có đơn mới theo CN1 hoặc A1, giá đã xác nhận | END:SUCCESS | FR-M91-01.01, FR-M91-01.02 |

#### 6. Các ngoại lệ

Khi gửi xác nhận mà kết quả ghi đơn chưa xác định, xem GAP-SC-M91-002
tại M4. Đường voucher nhập lại M3 với báo giá hiện hành và actor xác nhận
theo dữ liệu nhánh vừa xử lý.

<!-- sc:exceptions SC-M91-001 -->
| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | ACT-911 chọn giao hàng | E1.1 | FR-M91-01.02 |
| E2 | system | M2 | Yêu cầu từ M1 hoặc E1.1 không đủ tồn | E2.1 | FR-M91-01.01 |
| E3 | user-choice | M3 | Actor nhập voucher V1 hợp lệ thay vì xác nhận ngay | E3.1 | FR-M91-01.03 |
| E4 | user-choice | M3 | Actor nhập mã sai và chọn bỏ mã sau phản hồi | E4.1 | FR-M91-01.03 |
| E5 | system | M1 | ACT-912 chưa đăng nhập yêu cầu đặt đơn | E5.1 | FR-M91-01.04 |

<!-- sc:branch SC-M91-001 E1 -->
| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| E1.1 | ACT-911 | Yêu cầu đặt đơn và chọn giao hàng. | Giỏ G1, địa chỉ A1 | M2 | FR-M91-01.02 |

<!-- sc:branch SC-M91-001 E2 -->
| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| E2.1 | SYSTEM | Kiểm tồn và trả phản hồi thiếu hàng. | G1 thiếu tồn, chưa ghi nhận đơn | END:REJECTED | FR-M91-01.01 |

<!-- sc:branch SC-M91-001 E3 -->
| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| E3.1 | ACT-911 | Nhập mã voucher. | G1, mã hợp lệ V1 | E3.2 | FR-M91-01.03 |
| E3.2 | SYSTEM | Áp dụng mã và trả báo giá cập nhật. | Báo giá mẫu 90.000 đồng | M3 | FR-M91-01.03 |

<!-- sc:branch SC-M91-001 E4 -->
| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| E4.1 | ACT-911 | Nhập voucher. | G1, mã sai V0 | E4.2 | FR-M91-01.03 |
| E4.2 | SYSTEM | Báo mã sai và cho phép bỏ mã. | Giá cơ sở 100.000 đồng | E4.3 | FR-M91-01.03 |
| E4.3 | ACT-911 | Bỏ mã để tiếp tục. | G1 bỏ V0 | E4.4 | FR-M91-01.03 |
| E4.4 | SYSTEM | Trả báo giá cơ sở để xác nhận. | Báo giá 100.000 đồng | M3 | FR-M91-01.03 |

<!-- sc:branch SC-M91-001 E5 -->
| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| E5.1 | ACT-912 | Yêu cầu đặt đơn. | G1, chưa đăng nhập | E5.2 | FR-M91-01.04 |
| E5.2 | SYSTEM | Yêu cầu đăng nhập trước khi đặt. | Lần đặt hiện tại chưa tạo đơn | END:REJECTED | FR-M91-01.04 |

<!-- sc:end SC-M91-001 -->

## Đối soát bao phủ

| FR/BR và điểm US | Điều kiện/lựa chọn | SC/bước rẽ | Dữ liệu kích hoạt | Phản hồi và trạng thái cuối | Bằng chứng hoặc GAP |
|---|---|---|---|---|---|
| FR-M91-01.01, include UC-M91-002 | Đủ hoặc thiếu tồn | M2, E2 | G1 đủ hoặc thiếu | Báo giá rồi ghi nhận sau xác nhận, hoặc từ chối và chưa có đơn | M4, E2.1 |
| FR-M91-01.02, UC-M91-004/005 | Nhận tại chi nhánh hoặc giao | M1, E1 | CN1 hoặc A1 | Đơn ghi dữ liệu nhận tương ứng tại M4 | M4 |
| FR-M91-01.03, extend UC-M91-003 | Không nhập, mã hợp lệ, mã sai rồi bỏ | M3, E3, E4 | Giá cơ sở, V1, V0 | Tiếp tục xác nhận theo giá hiện hành và ghi nhận tại M4 | E3.2 → M3, E4.4 → M3 |
| FR-M91-01.04, UC-M91-001 | Guest | E5 | ACT-912 chưa có phiên | Yêu cầu đăng nhập, chưa có đơn | E5.2, GAP-SC-M91-001 |
| FR-M91-01.01, UC-M91-001 | Không rõ kết quả sau gửi xác nhận | M4 | G1 đã xác nhận, chưa rõ phản hồi ghi | Chưa xác định trạng thái đơn và bước đi tiếp | GAP-SC-M91-002 |

<!-- sc:gaps -->
| id | sources | unknown | location | blocking | status | decision |
|---|---|---|---|---|---|---|
| GAP-SC-M91-001 | FR-M91-01.04, UC-M91-001 | Guest đã được yêu cầu đăng nhập. Đích quay lại sau khi có phiên chưa xác định và thuộc phần tiếp nối ngoài lần đặt hiện tại. | SC-M91-001/E5.2 | no | open | - |
| GAP-SC-M91-002 | FR-M91-01.01, UC-M91-001 | Actor đã gửi xác nhận. Khi không có phản hồi ghi đơn, trạng thái đơn và bước tiếp theo chưa xác định. | SC-M91-001/M4 | yes | open | - |

Chạy lệnh kiểm ở [hướng dẫn validator](../tools/README.md) với chính tệp
này cho scenario, FR và US. Bản nháp qua kiểm cấu trúc. Thêm `--final`
cho kết quả bị chặn bởi GAP-SC-M91-002.
