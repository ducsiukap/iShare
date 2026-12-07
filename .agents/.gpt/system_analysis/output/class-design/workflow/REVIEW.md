# Workflow — kết quả tự review kỹ thuật

[Vietnamese Doc] — 07/12/2026. Hoàn tất soạn 8 nhóm cho cả TV1 và TV2, chờ người dùng review. Chưa code, compile Spring, chạy SQL/transaction hoặc runtime tests.

## Bằng chứng đã kiểm

- [x] 15 class diagrams + 27 sequence diagrams render thành 42 SVG nền trắng, có Mermaid editable.
- [x] 27 sequence có autonumber và authored explanation khớp từng message.
- [x] Static method/argument-count check không còn lời gọi thiếu method hoặc lệch arity so với class tương ứng.
- [x] Local links/SHA nguồn trong cả 8 design không gãy/drift tại thời điểm kiểm.
- [x] Đã xem preview toàn bộ 8 nhóm trên nền tối, kiểm riêng các sơ đồ transaction và callback dài.
- [x] Manifest module TV1/TV2 giữ nguyên SHA; inventory primary journeys/SC/AUT không đổi.

Có 60 tiêu chí IMP trong các design và 12 ca nghiệm thu liên module trong HANDOFF. Chúng là kế hoạch kiểm cho lần implement; chưa có bằng chứng runtime pass.

## Các vấn đề đã sửa trong lượt tự review

Tách nhánh explicit ban khỏi CaseResolution.apply để không gọi hai đường ghi cùng biện pháp. Manual lift và scheduled expire có owner operations khác nhau, không gộp lịch sử LIFTED/EXPIRED. Chat pushMessage/popup và pushRead/pushRecalled được vẽ rõ sau proxy commit. Account close sessions và asset cleanup không phụ thuộc Notification refs có rỗng hay không. Reward Notification.prepareWeekly chỉ nhận actual new titles của LeaderboardService, không insert danh hiệu lần hai. Asset cleanup vẫn thuộc User, không bảng workflow hoặc outbox mới.

## Quyết định cần review

| ID | Tình trạng và ảnh hưởng |
|---|---|
| WF-01 | FR-M12 bookkeeping không chịu cờ khác ví dụ ARCH §8.3; thiết kế theo FR, cần đồng bộ ví dụ nguồn khi được sửa kiến trúc. |
| WF-02 | Schedule lifecycle/sanction trong bảng ARCH và canonical designs chưa thống nhất; deadline và candidate recheck phải đúng, lịch vận hành giữ proposal. |
| WF-03 | Receipt history và original-removal identity cần align Post/Statistics/Administration, tránh hai ledger hoặc hoàn current stars. |
| WF-04 | Workflow package chưa có; proposed facade/typed ports/handler ownership cần cả hai người nghiệm thu khi gen. |
| WF-05 | Fanout/merge/succession/award atomic nhưng có thể giữ lock lâu; chưa benchmark, batch query không phải batch commit. |
| WF-06 | Audit disposition theo từng command; không blanket transaction/ignore policy cho toàn hệ thống. |
| WF-07 | Source GAP chưa được đóng. Các lựa chọn lock, version, failure recovery không tự giải quyết quyết định nghiệp vụ còn thiếu. |

## Giới hạn kiểm chứng

Audit method/arity chỉ kiểm tài liệu, không chứng minh Java type compatibility hoặc việc các port đã tồn tại. Chính sách REQUIRED/proxy/isolation/locks cần kiểm trong code và PostgreSQL. WorkflowPreflight/UserAction/NotificationDeliveryAdapter và các facade union là proposed integration adapters; implement bằng owner interfaces, không foreign SQL. Public DTO phải giữ canonical owner schema, không serialize các model khái niệm của sơ đồ client như một API generic.

Các sequence minh họa điểm cắt điều phối; entity factory/repository/mutator chi tiết được giữ ở canonical design đã liên kết. Các thao tác auth/reset/Google, Group removal, comment scan/self-delete và read thuần dùng thiết kế owner tương ứng, không tạo lại hành trình hoặc transaction nối tiếp tất cả màn hình. Xem bảng command và HANDOFF trước khi gen để không bỏ các nhánh này.

Điểm cần ưu tiên khi review: publication/notification atomicity; committed409; Post vote/receipt canonical; private realtime sau revoke; guard Topic; Owner succession; period-close no-op/ties. Xem [CONTRACTS](CONTRACTS.md), [HANDOFF](HANDOFF.md) và [CHECKLIST](CHECKLIST.md).
