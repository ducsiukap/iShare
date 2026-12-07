# Statistics — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module code statistics thuộc Thành viên 2 theo PLAN-002. Đã viết 10/10 luồng trong checklist, mỗi luồng một design.md và Mermaid/SVG. Đây là tài liệu thiết kế; chưa triển khai application hoặc chạy runtime tests.

Đọc [hợp đồng chung](CONTRACTS.md), [kết quả tự review và quyết định còn mở](REVIEW.md), sau đó mở từng luồng. Có 16 class diagrams, 21 sequence diagrams và 37 SVG nền trắng. Sáu luồng tương tác có client/server; bốn luồng nội bộ hoặc job ghi client N/A. Profile giữ UI do User sở hữu; chất lượng Topic nằm trong trang thống kê nội dung.

| Luồng | Đầu ra | Trace nguồn |
|---|---|---|
| Xem bảng xếp hạng theo chu kỳ và Lớp/Khối | [design.md](view-leaderboards/design.md) | SC-M12-002 |
| Xem điểm và thành tích trên hồ sơ | [design.md](view-profile-achievements/design.md) | SC-M12-003, AUT-M02-002 |
| Xem tỷ lệ Topic gợi ý được giữ lại | [design.md](view-topic-suggestion-quality/design.md) | SC-M13-008 |
| Xem thống kê người dùng | [design.md](user-statistics/design.md) | SC-M15-001 |
| Xem thống kê nội dung | [design.md](content-statistics/design.md) | SC-M15-002 |
| Xem thống kê kiểm duyệt | [design.md](moderation-statistics/design.md) | SC-M15-003 |
| Cộng, trừ và hoàn điểm đóng góp đúng lần | [design.md](apply-reverse-reward-points/design.md) | SC-M12-001, AUT-M12-001, AUT-M12-002, AUT-M12-006 |
| Trao huy hiệu theo mốc tổng điểm | [design.md](award-threshold-badges/design.md) | AUT-M12-003 |
| Tính bảng xếp hạng toàn thời gian định kỳ | [design.md](refresh-all-time-ranking/design.md) | AUT-M12-004 |
| Chốt tuần, tháng và trao Ngôi sao tuần | [design.md](close-period-award-weekly-star/design.md) | AUT-M12-005 |

## Quy tắc khi gen

1. Hợp nhất các method cùng tên service/interface qua các folder; không sinh mười bản DashboardService/LeaderboardService độc lập. Owner query port implement tại User, Post, Topic, Administration hoặc Common; Statistics không inject foreign repository hoặc join SQL sang bảng của owner khác.
2. User giữ tổng điểm, Post giữ vote/accounting state, Statistics giữ receipt và reward entities. Receipt history, snapshotVersion, sortUsernameSnapshot và các unique constraints được đánh dấu là bổ sung cần implement, không phải schema đã có.
3. Điểm, huy hiệu, danh hiệu và Notification persistence bắt buộc nằm trong transaction caller tương ứng; SSE sau commit. ClosePeriodTransaction chạy qua proxy, workflow điều phối Notification; domain LeaderboardService không import Notification.
4. Dashboard dùng cùng asOf và read snapshot qua owner ports. Cohort createdAt, publishedAt, recordedAt và lịch sử sanction không thể thay bằng một bộ lọc thời gian chung. Không áp public-feed visibility cho thống kê quản trị.
5. Bảng tuần/tháng là kỳ đã chốt; RANK giữ đồng hạng, giải tuần dùng global rank. Grade filtering, live hiding và cursor version là ba bước khác nhau. Scan theo batch đến hết, không giới hạn Top20/100 hoặc một trang award.

## Trạng thái

Đã tự kiểm render, authored walkthrough, method/arity, source SHA và links; xem REVIEW để biết giới hạn kiểm chứng. Cả 10 luồng còn quyết định nguồn hoặc tích hợp nên checkbox nghiệm thu giữ [ ]. Đã hoàn tất soạn tài liệu và tự review kỹ thuật, đang chờ người dùng review; runtime false.
