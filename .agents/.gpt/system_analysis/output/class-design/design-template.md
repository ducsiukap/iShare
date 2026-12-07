# Tên luồng — thiết kế phục vụ triển khai

[Vietnamese Doc] — TEMPLATE, chưa là thiết kế hoàn tất. Dùng đúng một design.md trong folder luồng; không sao chép file này làm output có vẻ đã hoàn thành.

## 1. Phạm vi, nguồn và trạng thái

Actor/trigger; entry → outcome; module owner và workflow; in/out scope; version/status FR/US/SC/ARCH/CD/DB/UI; reuse; dependency TV2; GAP kế thừa. Nêu rõ proposed signature và state suy ra.

## 2. Suy dẫn phân tích

| SC bước/nhánh | Screen/boundary | Control | in/out/sub | Operation, input, result, owner và lý do |
|---|---|---|---|---|

## 3. Thiết kế tĩnh client

Screen ID/route/artboard/state. Hai bảng visible control/props và hidden state: type/owner/source/init/update/reset/consumer. Event → feature API → request/result/error. Nhúng Mermaid classDiagram + `diagrams/client-classes.svg` ngay dưới fence. Luồng nền ghi N/A và lý do, không dựng client giả.

## 4. Thiết kế tĩnh server

Package/module/layer; service interface/impl; typed parameters/return; controller DTO; repository owner query/lock; entity fields/invariant/cardinality từ CD/DB; cross-module service contract. Nhúng Mermaid classDiagram + `diagrams/server-classes.svg`.

## 5. Hợp đồng HTTP và dữ liệu

Method/path, auth/role/context/flags, request/response thực theo envelope hiện hành, trạng thái HTTP và lỗi có cấu trúc được chốt hoặc đề xuất. Không businessCode tự thêm/so message. Read-only/system/internal flow ghi transport thực, không tự tạo endpoint.

## 6. Thứ tự thực thi và persistence

| Bước/caller | Method và argument/nguồn | Đọc/gán field, mapper/constructor | Lock/transaction/write | Return/error và UI |
|---|---|---|---|---|

Đủ input → DB/result → màn hình; query projection/ORM implicit; no-write rejection so với committed non-2xx; sau commit; lost connection. Job: trigger/payload/version/claim/retry/restart/idempotency/state recheck.

## 7. Sequence client

Mermaid sequenceDiagram có autonumber, tới một participant Server. SVG `diagrams/client-sequence.svg`, ngay sau là block sequence-steps:authored:start/end với 1..N giải thích có ý nghĩa. Luồng nền N/A.

## 8. Sequence server

Mermaid sequenceDiagram có autonumber; controller/job → caller thực → entity operation/repository/flush → result. SVG `diagrams/server-sequence.svg` và authored walkthrough ngay dưới. Có nhánh lỗi chính; không dùng quy tắc report happy-path-only cho tài liệu triển khai này.

## 9. Kiểm chứng và phụ thuộc

| SC/event/E hoặc AUT/RULE | Input/điều kiện | HTTP/result | DB/side effect | UI/kết quả | Bằng chứng/đang mở |
|---|---|---|---|---|---|

Trace mọi E và hậu điều kiện; ghi IMP riêng với nguồn thiết kế. Coverage tài liệu không phải test runtime. Chưa đủ dependency thì ghi phần chưa kiểm chứng, không đánh Done.

## 10. QA tài liệu

Đối chiếu control → call → persistence → UI và response field → projection/entity. Kiểm call/signature/field/timing khớp class; render mới SVG nền trắng, check paths và preview dark; sync_sequence_steps --check --require-authored. Ghi lệnh/kết quả thật, chưa render thì không đánh rendered/verified. Không để hướng dẫn template hoặc placeholder trong bản cuối.
