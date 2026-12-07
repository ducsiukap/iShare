# Thiết kế lớp module Notification

[Vietnamese Doc] — 07/12/2026. [Review toàn module và các quyết định](REVIEW.md) · [Checklist TV1](../CHECKLIST.md).

7/7luồng đã có design.md phục vụ code,13class+19sequence/32SVG. Chưa gen code/runtime, chờ user review.

| Tài liệu | Class / sequence / SVG | E / terminal | IMP dự kiến | Điểm mở |
|---|---|---|---|---|
| [Popup và số cuộc trò chuyện chưa đọc](chat-popup-and-badge/design.md) | 2 / 3 / 5 | 7 / 8 | 10 | Không điểm mở riêng |
| [Xếp hàng, gửi và retry email](email-queue-job/design.md) | 1 / 2 / 3 | 0 / 0 | 14 | DR-NOTIFICATION-EMAIL-ATTEMPTS, DR-NOTIFICATION-EMAIL-LIFECYCLE |
| [Bật và tắt popup toàn bộ Chat](mute-all-chat/design.md) | 2 / 2 / 4 | 3 / 4 | 9 | Không điểm mở riêng |
| [Bật và tắt popup từng cuộc trò chuyện](mute-conversation/design.md) | 2 / 3 / 5 | 6 / 7 | 10 | Không điểm mở riêng |
| [Bật và tắt thông báo của bài](mute-post/design.md) | 2 / 2 / 4 | 3 / 4 | 10 | Không điểm mở riêng |
| [Tạo, gộp và đẩy thông báo theo kết quả nghiệp vụ](produce-dispatch-notifications/design.md) | 2 / 4 / 6 | 0 / 0 | 17 | GAP-SC-M07-001 |
| [Xem, đọc, mở đích và đánh dấu thông báo](read-notifications/design.md) | 2 / 3 / 5 | 39 / 43 | 12 | GAP-SC-M07-003, DR-NOTIFICATION-PAGINATION |
