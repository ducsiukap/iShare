# TrendingRow

Một dòng Trending Chủ đề hoặc Trending Tag ở tab Thịnh hành: hạng, tên, điểm (FR-M14-02.06, .10; BR-M14-24, BR-M05-31).

**Dùng khi:** mục con Chủ đề và Tag của tab Thịnh hành (SCR-M14-01 `trending-topics`); thứ tự và điểm do M05 cung cấp.

**Không dùng khi:** bảng xếp hạng người dùng (dùng LeaderboardRow); danh sách Chủ đề để theo dõi (dùng ListItem).

## Biến thể và trạng thái

- Chỉ mục có điểm lớn hơn 0; 20 mục mỗi lần tải, cuộn tải thêm.

## Khả năng truy cập

- Danh sách có thứ tự `<ol>`; điểm có chữ "điểm".

## Class và token

ghép từ `is-list`, `is-li`, `is-li__lead`, `is-li__main`, `is-li__title`, `is-rank__n`, `is-rank__score` — không thêm class mới · token `ink`, `ink-muted`.
