# ConversationItem

Một cuộc trò chuyện trong Hộp thư Chat: tên (người hoặc nhóm chat), tin gần nhất, thời điểm, dấu chưa đọc.

**Dùng khi:** Hộp thư Chat (SCR-M16-01), mới nhất ở trên.

**Không dùng khi:** thông báo (dùng NotificationItem).

## Biến thể và trạng thái

- Có tin chưa đọc: tin gần nhất đậm + dấu chấm; đang mở: nền `primary-soft`; đã tắt thông báo cuộc này: icon chuông gạch.
- Trò chuyện 1-1 chưa có tin nào không có dòng trong hộp thư (FR-M16-03.07). Tin gần nhất đã thu hồi hiện "Tin nhắn đã bị thu hồi".
- Tên và tin gần nhất mỗi thứ một dòng, dài thì cắt bằng dấu "…", không chạy vào cột thời điểm và dấu chưa đọc (QA-F-03).

## Cần cung cấp

- Tên, avatar (nhóm chat: chữ cái đầu tên nhóm), tin gần nhất ("Bạn: …" nếu của mình), thời điểm, có tin chưa đọc không.

## Khả năng truy cập

- Mỗi dòng là liên kết; dấu chưa đọc có `role="img"` và nhãn "Có tin chưa đọc".

## Class và token

`is-convo`, `is-convo--unread`, `is-convo__main`, `is-convo__name`, `is-convo__last`, `is-convo__end`, `is-dot` · token `primary-soft`, `primary`, `ink-muted`.
