<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_post-trending-job — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. M14 — Tác vụ nền tính điểm Bài viết thịnh hành (`M14_post-trending-job`)

- **Tác nhân và kích hoạt:** Bộ lập lịch máy chủ Spring `@Scheduled(fixedDelayString = "${ishare.trending.post-delay-ms:900000}")` (mặc định 15 phút tính sau khi lượt trước kết thúc, chạy đơn instance theo `DEC-135`; **không có phía Client, không có giao diện và không có HTTP endpoint**).
- **Phạm vi và quy tắc nghiệp vụ:** Định kỳ tính lại điểm suy giảm hàm mũ bán rã 7 ngày `S = 0.5^(t/7) × (1 + 2U + C + B)` cho toàn bộ bài viết hợp lệ trên feed chính (`VisiblePostSql`) có tuổi thực `t ≤ 28.0` ngày (`AUT-M14-001`, `RULE-M14-003`, `FR-M14-03`, `DEC-259`), giữ nguyên phần lẻ tuổi thực, không áp ngưỡng tương tác tối thiểu (`BR-M14-12`), không phạt tác giả `BANNED`/`HEAVY` (`BR-M14-15`) và không phụ thuộc cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED` (`BR-M14-22`).
- **Kết quả nghiệp vụ:** Thay thế nguyên tử toàn bộ bảng `post_trending_stats` (không lưu cột `age` theo `DB-M14 DD-M14-01`) trong một giao dịch `@Transactional`, sau khi commit mới nạp `PostTrendingSnapshot` bất biến (`K1`) vào `TrendingSnapshotCache` (giữ tối đa 3 lượt gần nhất) để các lượt xem đang mở (`K0`) không bị nhảy thứ tự (`BR-M14-19`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M14 v1.1](../../../../../../../docs/specs/fr/FR-M14.md), đặc tả use case [US-M14 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M14.md), kịch bản [SC-M14 v1.5 (Đang soạn)](../../../../../../../docs/specs/scenarios/M14/SC-M14.md), [Thiết kế chung M14-00](../M14_common/detail.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết thực thi (`detail.md`)](detail.md).

### 5.14.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các cấu trúc phụ trợ (`VisiblePostSql`, `PostActivityRow`, `PostTrendingSnapshot`, `PostRankEntry`, `Clock` và enum) cùng truy vấn SQL vật lý được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md) và [`detail.md`](detail.md).

#### Phía client

Biến thể **không có phía Client** (không màn hình UI, không API client và không endpoint HTTP); điểm kích hoạt duy nhất là bộ lập lịch Spring `@Scheduled(fixedDelay = 900_000L)` ở tầng máy chủ (không dùng `@Async` hay Spring events theo `ARCH-001` §5.20).

#### Phía server

Phía Server (Spring Boot + `JdbcClient` + JPA theo `ARCH-001` v0.5, toàn bộ nằm trong module `vn.ishare.discovery` tầng 7) được tổ chức thành **4 tầng**:

- **Tầng tác vụ nền (`Job`):**
  - `TrendingJob`: chịu trách nhiệm nhận nhịp `@Scheduled(fixedDelay = 900_000L)` (`refreshPostTrending()`), gọi bean dịch vụ có giao dịch `TrendingService.recomputePostTrending()` và chỉ cập nhật `TrendingSnapshotCache` **sau khi giao dịch DB đã commit**.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `TrendingService` / `TrendingServiceImpl`: mở giao dịch `@Transactional` (`READ COMMITTED`), chốt mốc `computedAt` và `cutoff28d = computedAt - 28 days`, điều phối đọc hoạt động bài viết, tính điểm, sắp xếp `(score DESC, publishedAt DESC, postId DESC)` và thay thế nguyên tử bảng `post_trending_stats`.
  - `TrendingCalculator`: đóng gói công thức suy giảm bán rã 7 ngày `postScore(publishedAt, computedAt, upvotes, comments, bookmarks)` trên tuổi thực liên tục và bộ so sánh xếp hạng xác định.
  - `TrendingSnapshotCache` *(đề xuất thiết kế cho `DB-M14 DD-M14-02`)*: lưu tối đa 3 bản chụp xếp hạng gần nhất trong bộ nhớ sau commit (`putPostSnapshot`).
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `TrendingReadRepository` (`JdbcClient`, SQL đọc xuyên module đã duyệt tại `ARCH-001` §5.6): tải lô hoạt động bài viết hợp lệ trong 28 ngày (`loadPostActivities(cutoff28d)`).
  - `PostTrendingStatRepository` (`JpaRepository`): xóa lô cũ (`deleteAllInBatch`), `flush()` và ghi lô kết quả mới (`saveAll`) vào `post_trending_stats`.
- **Tầng thực thể (`Entities`):**
  - `PostTrendingStat` (thực thể sở hữu bởi `discovery`, chỉ gồm `postId`, `score`, `computedAt`), cùng các thực thể tham chiếu chỉ đọc `Post`, `Upvote`, `Comment` và `Bookmark`.

```mermaid
classDiagram
    direction TB

    namespace Job {
        class TrendingJob {
            -trendingService: TrendingService
            -snapshotCache: TrendingSnapshotCache
            +refreshPostTrending() void
        }
    }

    namespace Service {
        class TrendingService {
            <<interface>>
            +recomputePostTrending() PostTrendingSnapshot
        }

        class TrendingServiceImpl {
            -readRepository: TrendingReadRepository
            -postTrendingStatRepository: PostTrendingStatRepository
            -calculator: TrendingCalculator
            +recomputePostTrending() PostTrendingSnapshot
        }

        class TrendingCalculator {
            +MAX_AGE_DAYS: double
            +HALF_LIFE_DAYS: double
            +postScore(publishedAt: Instant, computedAt: Instant, upvotes: int, comments: int, bookmarks: int) double
        }

        class TrendingSnapshotCache {
            +MAX_RETAINED_RUNS: int
            +putPostSnapshot(snapshot: PostTrendingSnapshot) void
        }
    }

    namespace Repository {
        class TrendingReadRepository {
            +loadPostActivities(cutoff28d: Instant) List~PostActivityRow~
        }

        class PostTrendingStatRepository {
            <<interface>>
            +deleteAllInBatch() void
            +flush() void
            +saveAll(entities: Iterable~PostTrendingStat~) List~PostTrendingStat~
        }
    }

    namespace Entities {
        class PostTrendingStat {
            -postId: Long
            -score: double
            -computedAt: Instant
            +of(postId: long, score: double, computedAt: Instant)$ PostTrendingStat
        }

        class Post {
            -id: Long
            -publishedAt: Instant
            -publishState: PublishState
            -modState: ModState
            -removedFromGroup: boolean
        }

        class Upvote {
            -id: Long
            -postId: Long
        }

        class Comment {
            -id: Long
            -postId: Long
            -modState: ModState
            -deletedAt: Instant
            -removedFromGroup: boolean
        }

        class Bookmark {
            -id: Long
            -postId: Long
        }
    }

    TrendingJob --> TrendingService : chạy tính lại trong giao dịch
    TrendingJob --> TrendingSnapshotCache : nạp snapshot sau commit
    TrendingService <|.. TrendingServiceImpl
    TrendingServiceImpl --> TrendingReadRepository : đọc hoạt động bài 28 ngày
    TrendingServiceImpl --> TrendingCalculator : tính điểm suy giảm và xếp hạng
    TrendingServiceImpl --> PostTrendingStatRepository : thay thế bảng thống kê
    TrendingServiceImpl ..> PostTrendingStat : khởi tạo entity lưu trữ
    TrendingReadRepository ..> Post : lọc VisiblePostSql và 28 ngày
    TrendingReadRepository ..> Upvote : đếm upvote bài viết
    TrendingReadRepository ..> Comment : đếm bình luận và reply hợp lệ
    TrendingReadRepository ..> Bookmark : đếm bookmark còn tồn tại
    PostTrendingStatRepository ..> PostTrendingStat : lưu trữ
    Post "1" -- "0..1" PostTrendingStat : R-M14-01
    Post "1" -- "0..*" Upvote : R-M04-01
    Post "1" -- "0..*" Comment : R-M04-02
    Post "1" -- "0..*" Bookmark : R-M12-01
```

[![Biểu đồ lớp phía server — M14 Tác vụ nền tính điểm Bài viết thịnh hành](diagrams/M14-post-trending-job-report-server-classes.svg)](diagrams/M14-post-trending-job-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Chỉ tính các bài feed chính tuổi thực `≤ 28.0` ngày (giữ phần lẻ, không làm tròn ngày); trọng số cố định `U = 2`, `C = 1`, `B = 1` (`DEC-259`), bỏ qua lượt xem và upvote bình luận, giữ upvote của tài khoản `DELETED`; mọi bài hợp lệ kể cả `U = C = B = 0` đều nhận điểm dương `0.5^(t/7)` (`BR-M14-12`).
- **Đề xuất thiết kế đã ghi nhận:** Tách `@Transactional` trên `TrendingServiceImpl.recomputePostTrending()` và chỉ cập nhật `TrendingSnapshotCache` sau khi giao dịch DB commit trong `TrendingJob`; giữ tối đa 3 lượt tính gần nhất cho đơn instance MS1 (`DEC-135`).
- **Phụ thuộc triển khai:** Flyway migration cần bổ sung các chỉ mục vật lý trên `posts`, `upvotes`, `comments`, `bookmarks` theo `ARCH-001` §5.21 (`IMP-M14-PJ-01`); nếu mở rộng đa instance sau MS1 cần bổ sung khóa phân tán và bộ nhớ đệm dùng chung (`IMP-M14-PJ-03`).

### 5.14.3. Biểu đồ tuần tự

Biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.14.2` (không vẽ nhánh lỗi CSDL hay rollback). Kịch bản lỗi `DataAccessException`, cơ chế rollback giữ nguyên dữ liệu `K0` trong DB và không làm bẩn cache cùng bảng đối soát số liệu (`S0`, `S7`, `S14`, `S28`, `SF`, `TIE-A/B`, `D-CURRENT`, `D-AGE`) được đặc tả chi tiết trong [`detail.md`](detail.md#3-sơ-đồ-tuần-tự-chi-tiết).

#### Phía client

Không có phía Client. Tác vụ được bộ lập lịch máy chủ Spring kích hoạt tự động mỗi 15 phút (`@Scheduled(fixedDelay = 900_000L)`), đáp ứng chu kỳ 15–30 phút (`BR-M14-14`) và độ trễ phản ánh tương tác mới chậm nhất 30 phút (`FR-M14-03.15`).

#### Phía server

Trình bày luồng chuẩn một chu kỳ tính điểm bài viết thịnh hành: `Spring Scheduler` kích hoạt `TrendingJob.refreshPostTrending()`, `TrendingServiceImpl` mở giao dịch `@Transactional`, đọc lô hoạt động 28 ngày qua `TrendingReadRepository`, tính điểm suy giảm qua `TrendingCalculator`, thay thế nguyên tử `post_trending_stats` qua `PostTrendingStatRepository`, commit giao dịch rồi cập nhật `TrendingSnapshotCache` sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant Sch as Spring Scheduler
    participant J as TrendingJob
    participant S as TrendingServiceImpl
    participant RR as TrendingReadRepository
    participant Calc as TrendingCalculator
    participant SR as PostTrendingStatRepository
    participant SC as TrendingSnapshotCache

    Sch->>J: refreshPostTrending() (@Scheduled fixedDelay=15m)
    J->>S: recomputePostTrending()
    Note over S: Mở @Transactional (READ COMMITTED), chốt computedAt và cutoff28d = computedAt - 28 days
    S->>RR: loadPostActivities(cutoff28d)
    Note over RR: SQL JdbcClient áp VisiblePostSql + published_at >= cutoff28d, đếm live U, C, B
    RR-->>S: List(PostActivityRow)
    loop Với từng PostActivityRow
        S->>Calc: postScore(publishedAt, computedAt, u, c, b)
        Note over Calc: ageDays giữ phần lẻ, score = 0.5^(ageDays/7) * (1 + 2U + C + B)
        Calc-->>S: score (double)
    end
    S->>S: Sắp xếp theo (score DESC, publishedAt DESC, postId DESC) và dựng List(PostTrendingStat)
    S->>SR: deleteAllInBatch() và flush()
    S->>SR: saveAll(List(PostTrendingStat))
    Note over SR: Chèn lô post_trending_stats(post_id, score, computed_at) và commit nguyên tử (MVCC)
    SR-->>S: List(PostTrendingStat)
    S-->>J: PostTrendingSnapshot(K1, entries)
    Note over J,SC: Cập nhật bộ nhớ đệm SAU KHI giao dịch DB đã commit
    J->>SC: putPostSnapshot(snapshot)
    SC-->>J: void (lưu K1 và giữ tối đa 3 lượt gần nhất)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — M14 Tác vụ nền tính điểm Bài viết thịnh hành](diagrams/M14-post-trending-job-report-server-sequence.svg)](diagrams/M14-post-trending-job-report-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt chu kỳ tính điểm bài viết:** `Spring Scheduler` gọi `TrendingJob.refreshPostTrending()` theo lịch `@Scheduled(fixedDelay = 15m)` sau khi lượt chạy trước đã hoàn tất, tránh chồng lấp trên đơn instance.
2. **Bắt đầu luồng tính lại có giao dịch:** `TrendingJob` gọi sang bean tách biệt `TrendingServiceImpl.recomputePostTrending()`, mở giao dịch PostgreSQL `@Transactional(READ COMMITTED)` và khóa thống nhất mốc `computedAt` cùng `cutoff28d = computedAt - 28 days` cho cả lô.
3. **Đọc lô dữ liệu hoạt động bài viết trong 28 ngày:** `TrendingServiceImpl` gọi `TrendingReadRepository.loadPostActivities(cutoff28d)` thực thi truy vấn `JdbcClient` áp `VisiblePostSql` và `published_at >= cutoff28d`, tổng hợp đồng thời `U` (upvote bài, giữ user `DELETED`), `C` (bình luận và reply `NORMAL` chưa xóa/gỡ) và `B` (bookmark hiện có).
4. **Nhận danh sách dữ liệu hoạt động bài viết:** `TrendingReadRepository` trả `List<PostActivityRow>` gồm mọi bài feed chính có tuổi thực không vượt quá 28 ngày (kể cả bài chưa có tương tác nào).
5. **Tính điểm suy giảm cho từng bài viết (`Vòng lặp với từng PostActivityRow`):** `TrendingServiceImpl` gọi `TrendingCalculator.postScore(publishedAt, computedAt, u, c, b)` để tính tuổi thực `ageDays` giữ nguyên phần lẻ và điểm bán rã 7 ngày `0.5^(ageDays/7) × (1 + 2U + C + B)` không áp ngưỡng tối thiểu (`BR-M14-12`).
6. **Nhận điểm thực `double` đã tính:** `TrendingCalculator` trả giá trị `score` cho `TrendingServiceImpl` để tạo `PostRankEntry(postId, score, publishedAt)`.
7. **Sắp xếp bảng xếp hạng và khởi tạo tập entity lưu trữ:** `TrendingServiceImpl` sắp xếp toàn bộ `PostRankEntry` theo bộ khóa xác định `(score DESC, publishedAt DESC, postId DESC)` và tạo `List<PostTrendingStat>` (không lưu cột `age` theo `DB-M14 DD-M14-01`).
8. **Xóa dữ liệu kỳ cũ trong giao dịch:** `TrendingServiceImpl` gọi `PostTrendingStatRepository.deleteAllInBatch()` và `flush()` để dọn sạch các bản ghi kỳ `K0` (gồm cả bài đã vượt 28 ngày) trước khi nạp lô mới mà không ảnh hưởng người đọc nhờ MVCC.
9. **Ghi lô toàn bộ kết quả kỳ mới:** `TrendingServiceImpl` gọi `PostTrendingStatRepository.saveAll(List<PostTrendingStat>)` để chèn toàn bộ `post_trending_stats(post_id, score, computed_at)` của kỳ `K1`.
10. **Commit giao dịch nguyên tử và nhận kết quả lưu:** `PostTrendingStatRepository` hoàn tất chèn lô và trả `List<PostTrendingStat>` về cho `TrendingServiceImpl`; khi thoát phương thức `@Transactional`, PostgreSQL commit nguyên tử chuyển toàn bảng từ `K0` sang `K1`.
11. **Trả bản chụp bất biến về tác vụ nền sau commit:** `TrendingServiceImpl` trả `PostTrendingSnapshot(K1, entries)` về cho `TrendingJob` sau khi giao dịch DB đã hoàn tất bền vững.
12. **Nạp bản chụp mới vào bộ nhớ đệm 3 kỳ:** `TrendingJob` gọi `TrendingSnapshotCache.putPostSnapshot(snapshot)` để đưa `K1` lên đầu danh sách bản chụp hiện hành, đồng thời giữ lại tối đa 3 lượt gần nhất để lượt xem đang mở (`K0`) tiếp tục cuộn ổn định (`BR-M14-19`).
13. **Hoàn tất lượt chạy định kỳ:** `TrendingSnapshotCache` xác nhận lưu thành công (`void`) và kết thúc chu kỳ chạy của `TrendingJob`.

<!-- sequence-steps:authored:end -->
