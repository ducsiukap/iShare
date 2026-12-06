<!-- [Vietnamese Doc] Chi tiết thực thi cho biến thể M14_post-trending-job — Tác vụ nền tính điểm Bài viết thịnh hành. -->

# M14 — Tác vụ nền tính điểm Bài viết thịnh hành (`M14_post-trending-job`): chi tiết thực thi

- **Biến thể đã chốt:** `M14_post-trending-job` (`AUT-M14-001`, `RULE-M14-003`).
- **Tác nhân / Kích hoạt:** Bộ lập lịch Spring `@Scheduled(fixedDelayString = "${ishare.trending.post-delay-ms:900000}")` (mặc định 15 phút tính sau khi lượt trước kết thúc; **không có client, không có UI, không có HTTP endpoint**).
- **Tiền điều kiện:** Ứng dụng Spring Boot đang chạy (đơn instance theo `DEC-135`), PostgreSQL sẵn sàng kết nối. Không phụ thuộc `MAINTENANCE_MODE`, `GROUP_ENABLED` hay `GAMIFICATION_ENABLED` (`BR-M14-22`).
- **Kết quả nghiệp vụ:** Mọi bài feed chính có tuổi thực `≤ 28.0` ngày được tính điểm suy giảm `S = 0.5^(t/7) × (1 + 2U + C + B)` tại mốc `computedAt`, thay thế nguyên tử toàn bộ bảng `post_trending_stats` trong một giao dịch và cập nhật bản chụp mới (`K1`) vào `TrendingSnapshotCache` (giữ tối đa 3 lượt gần nhất) sau khi DB commit, không làm gián đoạn lượt xem `K0` đang mở.
- **Liên kết:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

## 1. Yêu cầu và hợp đồng thiết kế

### 1.1 Truy vết quy tắc nền và bộ dữ liệu đối soát (`SC-M14`)

| Bộ dữ liệu / quy tắc `SC-M14` | Yêu cầu nguồn | Thao tác & công thức đảm bảo |
|---|---|---|
| `S0` (`t=0, U=0, C=0, B=0 → S=1.0`) | `FR-M14-03.07`, `BR-M14-12` | Không áp ngưỡng tương tác tối thiểu; `0.5^(0/7) × (1 + 0) = 1.0`. |
| `S7` (`t=7, U=3, C=2, B=0 → S=4.5`), `S14` (`t=14, U=10, C=4, B=2 → S=6.75`), `S28` (`t=28, U=20, C=0, B=0 → S=2.5625`) | `FR-M14-03.01/.02/.05`, `BR-M14-11`, `DEC-259` | Bán rã 7 ngày (`0.5`, `0.25`, `0.0625`), trọng số `U=2, C=1, B=1`, ranh giới `t <= 28.0` vẫn hợp lệ. |
| `SF` (`t=3.5, U=2, C=1, B=3 → S≈6.363961`) | `FR-M14-03.01`, `BR-M14-11` | Tính tuổi liên tục `Duration.between(publishedAt, computedAt).toMillis() / 86_400_000.0` (không làm tròn ngày). |
| `TIE-A` (`t=7, U=1 → S=1.5`) trước `TIE-B` (`t=14, U=2, C=1 → S=1.5`) | `FR-M14-03.02`, `BR-M14-13`, `GAP-SC-M14-002` | `POST_RANK_COMPARATOR` xếp `(score DESC, publishedAt DESC, postId DESC)` → `TIE-A` đăng mới hơn đứng trước `TIE-B`. |
| `D-CURRENT` (`t=1, U=3` hiệu lực / 2 đã rút, `C=4` gồm 2 reply thường / loại nút xóa và ẩn, `B=2` hiện có / 1 đã bỏ, 1.000 lượt xem → `S ≈ 11.774408`) | `FR-M14-03.02/.07/.10/.12/.13`, `BR-M14-10`, `BR-M04-18` | `TrendingReadRepository.loadPostActivities` chỉ đếm upvote bài đang tồn tại (`post_id IS NOT NULL`), bình luận/reply `deleted_at IS NULL AND mod_state = 'NORMAL' AND is_removed_from_group = FALSE`, bookmark đang tồn tại; bỏ qua lượt xem và upvote bình luận. |
| `D-AGE` (tại 10:00 `t=28` vào danh sách; tại 10:20 `t>28` bị loại) | `FR-M14-03.01/.05`, `BR-M14-11` | Điều kiện `p.published_at >= :cutoff28d` loại bài có tuổi `> 28.0` ngay tại bước đọc lô; bảng `post_trending_stats` được thay mới hoàn toàn nên bài quá hạn biến mất ở `K1`. |
| `D-BATCH` (`K0=10:00`, `P21` tăng `U` lúc 10:15 → `K1=10:20`, chậm nhất 30 phút) | `FR-M14-03.03/.04/.15`, `BR-M14-14/19` | Chu kỳ `fixedDelay = 15 phút` bảo đảm thời gian phản ánh `≤ 30 phút`; `TrendingSnapshotCache` giữ lại `K0` (tối đa 3 lượt) để lượt xem mở lúc 10:10 không bị nhảy thứ tự. |
| `D-SCORE-STATUS`, `D-FLAGS` (tác giả `BANNED`/`HEAVY`; cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED` Tắt) | `FR-M14-03.08/.11`, `BR-M14-15/22` | `VisiblePostSql` chỉ loại `DEACTIVATED`/`DELETED`, không phạt `BANNED`/`HEAVY`; job không kiểm cờ tính năng. |

### 1.2 Sơ đồ lớp thiết kế

> **Không có Client:** Biến thể chỉ chạy ở tầng máy chủ (`vn.ishare.discovery`), được kích hoạt bởi Spring Scheduler (`@Scheduled`).

#### Backend hợp nhất (`M14_post-trending-job`)

```mermaid
classDiagram
    class TrendingJob {
        <<discovery.service @Scheduled>>
        -trendingService: TrendingService
        -snapshotCache: TrendingSnapshotCache
        +refreshPostTrending() void
    }
    class TrendingService {
        <<interface discovery.service>>
        +recomputePostTrending() PostTrendingSnapshot
    }
    class TrendingServiceImpl {
        <<discovery.service.impl>>
        -readRepository: TrendingReadRepository
        -postTrendingStatRepository: PostTrendingStatRepository
        -calculator: TrendingCalculator
        -clock: Clock
        +recomputePostTrending() PostTrendingSnapshot
    }
    class TrendingCalculator {
        <<discovery.service>>
        +MAX_AGE_DAYS: double
        +HALF_LIFE_DAYS: double
        +POST_RANK_COMPARATOR: Comparator~PostRankEntry~
        +postScore(publishedAt: Instant, computedAt: Instant, upvotes: int, comments: int, bookmarks: int) double
    }
    class TrendingReadRepository {
        <<discovery.repository JdbcClient>>
        -jdbc: JdbcClient
        +loadPostActivities(cutoff28d: Instant) List~PostActivityRow~
    }
    class VisiblePostSql {
        <<discovery.repository>>
        +MAIN_FEED_PREDICATE: String
    }
    class PostActivityRow {
        <<record>>
        +postId: long
        +publishedAt: Instant
        +upvoteCount: int
        +commentCount: int
        +bookmarkCount: int
    }
    class PostTrendingStatRepository {
        <<interface discovery.repository JpaRepository>>
        +deleteAllInBatch() void
        +flush() void
        +saveAll(entities: Iterable~PostTrendingStat~) List~PostTrendingStat~
    }
    class PostTrendingStat {
        <<discovery.entity>>
        +postId: Long
        +score: double
        +computedAt: Instant
        +of(postId: long, score: double, computedAt: Instant)$ PostTrendingStat
    }
    class TrendingSnapshotCache {
        <<discovery.service proposed>>
        -postRuns: ConcurrentHashMap~Instant, PostTrendingSnapshot~
        -postRunOrder: Deque~Instant~
        +MAX_RETAINED_RUNS: int
        +putPostSnapshot(snapshot: PostTrendingSnapshot) void
    }
    class PostTrendingSnapshot {
        <<record>>
        +computedAt: Instant
        +entries: List~PostRankEntry~
    }
    class PostRankEntry {
        <<record>>
        +postId: long
        +score: double
        +publishedAt: Instant
    }
    class Post {
        <<post.entity read-only>>
        +id: Long
        +publishedAt: Instant
        +publishState: PublishState
        +modState: ModState
        +removedFromGroup: boolean
    }
    class Upvote {
        <<gamification.entity read-only>>
        +id: Long
        +postId: Long
    }
    class Comment {
        <<comment.entity read-only>>
        +id: Long
        +postId: Long
        +modState: ModState
        +deletedAt: Instant
        +removedFromGroup: boolean
    }
    class Bookmark {
        <<bookmark.entity read-only>>
        +id: Long
        +postId: Long
    }

    TrendingJob --> TrendingService : runs transactional recompute
    TrendingJob --> TrendingSnapshotCache : updates cache after commit
    TrendingService <|.. TrendingServiceImpl : implements
    TrendingServiceImpl --> TrendingReadRepository : loads visible post activities
    TrendingServiceImpl --> TrendingCalculator : computes decay score and sorts
    TrendingServiceImpl --> PostTrendingStatRepository : replaces post_trending_stats
    TrendingServiceImpl ..> PostTrendingStat : constructs entities
    TrendingServiceImpl ..> PostTrendingSnapshot : returns snapshot
    TrendingReadRepository ..> VisiblePostSql : applies main feed filter
    TrendingReadRepository ..> PostActivityRow : projects rows
    TrendingReadRepository ..> Post : reads table
    TrendingReadRepository ..> Upvote : counts post upvotes
    TrendingReadRepository ..> Comment : counts normal comments
    TrendingReadRepository ..> Bookmark : counts active bookmarks
    PostTrendingStatRepository ..> PostTrendingStat : persists
    TrendingSnapshotCache "1" o-- "0..3" PostTrendingSnapshot : retains last 3 runs
    PostTrendingSnapshot "1" *-- "0..*" PostRankEntry : ordered entries
```

![Biểu đồ lớp thiết kế Backend hợp nhất — M14 Tác vụ nền tính điểm Bài viết thịnh hành](diagrams/server-classes.svg)

### 1.3 Hợp đồng SQL đọc lô và lưu trữ vật lý

**Truy vấn `TrendingReadRepository.loadPostActivities(cutoff28d)` (đọc xuyên module qua `JdbcClient` theo `ARCH-001` §5.6):**

```sql
SELECT p.id AS post_id,
       p.published_at,
       COALESCE(u_cnt.cnt, 0) AS upvote_count,
       COALESCE(c_cnt.cnt, 0) AS comment_count,
       COALESCE(b_cnt.cnt, 0) AS bookmark_count
FROM posts p
JOIN users u ON u.id = p.author_id
LEFT JOIN groups g ON g.id = p.group_id
LEFT JOIN (
    SELECT post_id, COUNT(*) AS cnt
    FROM upvotes
    WHERE post_id IS NOT NULL
    GROUP BY post_id
) u_cnt ON u_cnt.post_id = p.id
LEFT JOIN (
    SELECT post_id, COUNT(*) AS cnt
    FROM comments
    WHERE deleted_at IS NULL
      AND mod_state = 'NORMAL'
      AND is_removed_from_group = FALSE
    GROUP BY post_id
) c_cnt ON c_cnt.post_id = p.id
LEFT JOIN (
    SELECT post_id, COUNT(*) AS cnt
    FROM bookmarks
    GROUP BY post_id
) b_cnt ON b_cnt.post_id = p.id
WHERE p.published_at >= :cutoff28d
  AND /* VisiblePostSql.MAIN_FEED_PREDICATE */
      p.publish_state = 'PUBLISHED'
  AND p.mod_state = 'NORMAL'
  AND p.is_removed_from_group = FALSE
  AND u.status NOT IN ('DEACTIVATED', 'DELETED')
  AND (p.group_id IS NULL OR (g.privacy = 'PUBLIC' AND g.is_deleted = FALSE AND g.mod_state <> 'HIDDEN'));
```

- **Lược đồ ghi (`DB-M14` §5.1):** `post_trending_stats(post_id BIGINT PRIMARY KEY REFERENCES posts(id), score DOUBLE PRECISION NOT NULL, computed_at TIMESTAMPTZ NOT NULL)`.

## 2. Thực thi theo thứ tự lời gọi

Phạm vi giao dịch `@Transactional` nằm trên `TrendingServiceImpl.recomputePostTrending()` (gọi từ bean bên ngoài `TrendingJob`, tránh tự gọi nội bộ làm mất proxy Spring). `TrendingSnapshotCache.putPostSnapshot(snapshot)` chạy **ngoài và sau khi giao dịch commit**, đảm bảo nếu ghi DB thất bại (bước 9), PostgreSQL rollback giữ nguyên bảng cũ và cache không bị ghi nhầm snapshot lỗi.

| Thứ tự & chủ thể | Lời gọi, tham số và dữ liệu đọc/ghi | Điều kiện, gán trường & phạm vi giao dịch | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 · Spring Scheduler | Kích hoạt `TrendingJob.refreshPostTrending()` theo `@Scheduled(fixedDelay = 900_000L)`. | Chạy đơn luồng trên scheduler pool; không mở giao dịch tại `TrendingJob`. | Gọi `trendingService.recomputePostTrending()` trong khối `try / catch`. |
| 2 · `TrendingServiceImpl` | Bắt đầu `@Transactional` (mức cô lập `READ COMMITTED`). Lấy `computedAt = Instant.now(clock)` và `cutoff28d = computedAt.minus(28, ChronoUnit.DAYS)`. | Một mốc `computedAt` dùng chung cho mọi bài trong lô (ví dụ `K1 = 2026-11-11T03:20:00Z`). | Khóa thời điểm tính `T` của toàn lô. |
| 3 · `TrendingReadRepository` | `loadPostActivities(cutoff28d)` qua `JdbcClient`. | Áp `VisiblePostSql.MAIN_FEED_PREDICATE` + `p.published_at >= :cutoff28d`; đếm `U` (`upvotes.post_id IS NOT NULL`, giữ upvote của tài khoản `DELETED`), `C` (cả reply `NORMAL`, chưa xóa, chưa gỡ khỏi nhóm), `B` (`bookmarks` hiện có). Không kiểm cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED`. | Trả `List<PostActivityRow>` (ví dụ `D-CURRENT`: `U=3, C=4, B=2`; `S0`: `U=0, C=0, B=0`; loại bài `t > 28` ngày của `D-AGE`). |
| 4 · `TrendingCalculator` | Với mỗi `row`: tính `score = postScore(row.publishedAt(), computedAt, row.upvoteCount(), row.commentCount(), row.bookmarkCount())`. | `ageDays = max(0.0, Duration.between(publishedAt, computedAt).toMillis() / 86_400_000.0)`; nếu `ageDays > 28.0` bỏ qua (chặn lệch đồng hồ biên). `score = Math.pow(0.5d, ageDays / 7.0d) * (1.0d + 2.0d * u + c + b)` (`S0=1.0`, `S7=4.5`, `S14=6.75`, `S28=2.5625`, `SF≈6.363961`). | Tạo `List<PostRankEntry(postId, score, publishedAt)>`. |
| 5 · `TrendingServiceImpl` | Sắp xếp `entries` bằng `TrendingCalculator.POST_RANK_COMPARATOR`. | So sánh `Double.compare(b.score, a.score)` → `b.publishedAt.compareTo(a.publishedAt)` → `Long.compare(b.postId, a.postId)` (`TIE-A` trước `TIE-B`; khóa hòa cuối `postId DESC`). | Danh sách `entries` đã xếp hạng xác định tuyệt đối. |
| 6 · `TrendingServiceImpl` | Dựng `List<PostTrendingStat>` bằng `PostTrendingStat.of(entry.postId(), entry.score(), computedAt)`. | Gán `postId`, `score`, `computedAt` cho mọi bài hợp lệ (kể cả bài có `U=C=B=0`). | Tập entity sẵn sàng lưu xuống PostgreSQL. |
| 7 · `PostTrendingStatRepository` | Gọi `deleteAllInBatch()` → `flush()` → `saveAll(entities)` trong cùng giao dịch `@Transactional`. | Nhờ MVCC của PostgreSQL, mọi yêu cầu HTTP đang đọc `post_trending_stats` song song vẫn thấy bản `K0` cũ nguyên vẹn cho tới thời điểm commit (`GAP-SC-M14-005`). Dùng `jdbc.batch_size` để chèn theo lô. | Bảng `post_trending_stats` chứa đúng toàn bộ dòng của `K1` và commit giao dịch. |
| 8 · `TrendingJob` & `TrendingSnapshotCache` | Sau khi `recomputePostTrending()` trả về `PostTrendingSnapshot(K1, List.copyOf(entries))` (giao dịch DB đã commit thành công), gọi `snapshotCache.putPostSnapshot(snapshot)`. | Đưa `K1` lên đầu hàng đợi `postRunOrder`, giữ nguyên `K0` và đẩy bản cũ nhất ra nếu kích thước vượt `MAX_RETAINED_RUNS = 3`. Ghi log thông số lô (`computedAt`, `count`, `durationMs`). | Hoàn tất lượt tính; lượt mở mới dùng `K1`, lượt đang cuộn vẫn đọc được `K0`. |
| 9 · **Ca lỗi cụ thể (lỗi DB / khóa kết nối khi ghi bước 7)** | `saveAll(entities)` gặp `DataAccessException` (ví dụ mất kết nối hoặc vi phạm FK do bài vừa bị xóa cứng đồng thời). | Spring tự **rollback toàn bộ giao dịch** `@Transactional` (câu lệnh `deleteAllInBatch()` cũng được hoàn tác, toàn bộ bản ghi `K0` trong `post_trending_stats` vẫn còn nguyên vẹn). Ngoại lệ thoát ra `TrendingJob`, bước 8 **không** chạy (`TrendingSnapshotCache` giữ nguyên tối đa 3 snapshot cũ). `TrendingJob` ghi log `ERROR` và kết thúc lượt chạy mà không làm chết tiến trình scheduler. | Không mất dữ liệu thịnh hành; job tự chạy lại ở chu kỳ `fixedDelay` tiếp theo (15 phút sau). |

## 3. Sơ đồ tuần tự chi tiết

> **Không có sơ đồ tuần tự Client:** Biến thể là tác vụ nền `@Scheduled(fixedDelay = 900_000L)`.

### 3.1 Phía Server (`TrendingJob` → `TrendingServiceImpl` → `TrendingReadRepository` → `PostTrendingStatRepository` → `TrendingSnapshotCache`)

```mermaid
sequenceDiagram
    autonumber
    participant Scheduler as Spring Scheduler (@Scheduled fixedDelay=15m)
    participant Job as TrendingJob
    participant Svc as TrendingServiceImpl
    participant ReadRepo as TrendingReadRepository
    participant Calc as TrendingCalculator
    participant StatRepo as PostTrendingStatRepository
    participant DB as PostgreSQL
    participant Cache as TrendingSnapshotCache

    Scheduler->>Job: refreshPostTrending()
    Job->>Svc: recomputePostTrending()
    Note over Svc: Mở giao dịch @Transactional (READ COMMITTED),<br/>lấy computedAt = Instant.now(clock) và cutoff28d = computedAt - 28 days

    Svc->>ReadRepo: loadPostActivities(cutoff28d)
    ReadRepo->>DB: SELECT posts JOIN users LEFT JOIN groups + COUNT(upvotes, comments, bookmarks) WHERE VisiblePostSql AND published_at >= cutoff28d
    DB-->>ReadRepo: ResultSet bài feed chính tuổi <= 28 ngày kèm (U, C, B)
    ReadRepo-->>Svc: List<PostActivityRow>

    loop Với từng PostActivityRow
        Svc->>Calc: postScore(publishedAt, computedAt, u, c, b)
        Note over Calc: ageDays = (computedAt - publishedAt) / 24h (giữ phần lẻ),<br/>score = 0.5^(ageDays/7) * (1 + 2U + C + B), không ngưỡng tối thiểu
        Calc-->>Svc: score (double)
    end

    Svc->>Svc: Sắp xếp PostRankEntry theo (score DESC, publishedAt DESC, postId DESC) và dựng List<PostTrendingStat>
    Svc->>StatRepo: deleteAllInBatch()
    StatRepo->>DB: DELETE FROM post_trending_stats
    Svc->>StatRepo: flush()
    Svc->>StatRepo: saveAll(List<PostTrendingStat>)

    alt Ghi DB thành công và commit giao dịch
        StatRepo->>DB: INSERT batch post_trending_stats(post_id, score, computed_at) và COMMIT
        DB-->>StatRepo: Đã commit nguyên tử (MVCC)
        StatRepo-->>Svc: List<PostTrendingStat>
        Svc-->>Job: PostTrendingSnapshot(computedAt, immutableEntries)
        Note over Job,Cache: Chỉ cập nhật bộ nhớ đệm SAU KHI giao dịch DB đã commit
        Job->>Cache: putPostSnapshot(snapshot)
        Note over Cache: Lưu snapshot mới (K1), giữ lại tối đa 3 lượt gần nhất (K0 vẫn còn cho lượt đang cuộn)
        Cache-->>Job: void
    else Lỗi CSDL (DataAccessException)
        StatRepo--xDB: ROLLBACK toàn bộ giao dịch (khôi phục nguyên vẹn dữ liệu K0 trong bảng)
        Svc--xJob: DataAccessException
        Note over Job: Không gọi snapshotCache.putPostSnapshot(),<br/>ghi log ERROR và chờ chu kỳ fixedDelay 15 phút kế tiếp
    end
```

![Sơ đồ tuần tự chi tiết phía Server — M14 Tác vụ nền tính điểm Bài viết thịnh hành](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt tác vụ nền theo chu kỳ cố định:** `Spring Scheduler` (`@Scheduled(fixedDelay = 15m)`) gọi `TrendingJob.refreshPostTrending()` sau khi lượt trước kết thúc 15 phút (bảo đảm độ trễ phản ánh tương tác mới `≤ 30` phút theo `FR-M14-03.15` mà không chồng lấp tiến trình trên đơn instance).
2. **Mở luồng tính toán có giao dịch ở tầng service:** `TrendingJob` gọi sang bean tách biệt `TrendingServiceImpl.recomputePostTrending()` (để proxy `@Transactional` hoạt động đúng). Giao dịch PostgreSQL mức `READ COMMITTED` được mở, đồng thời khóa một mốc thời gian duy nhất `computedAt = Instant.now(clock)` và mốc cắt `cutoff28d = computedAt - 28 days` cho toàn lô.
3. **Yêu cầu đọc lô dữ liệu hoạt động bài viết:** `TrendingServiceImpl` gọi `TrendingReadRepository.loadPostActivities(cutoff28d)` nhằm lấy tất cả bài đủ điều kiện trên feed chính có tuổi thực không quá 28 ngày cùng bộ đếm tương tác hiện hành.
4. **Thực thi truy vấn SQL đọc xuyên module qua `JdbcClient`:** `TrendingReadRepository` gửi câu lệnh `SELECT` ghép `posts`, `users`, `groups` kèm tổng hợp `upvotes` (`post_id IS NOT NULL`), `comments` (`NORMAL`, chưa xóa mềm, chưa gỡ khỏi nhóm) và `bookmarks` hiện có xuống `PostgreSQL`, áp dụng `VisiblePostSql.MAIN_FEED_PREDICATE` và `p.published_at >= :cutoff28d` (không kiểm cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED`).
5. **Nhận tập bản ghi tổng hợp từ CSDL:** `PostgreSQL` trả `ResultSet` gồm `post_id`, `published_at` và các số đếm `(U, C, B)` của mọi bài feed chính tuổi `≤ 28` ngày (bao gồm bài của tác giả `BANNED`/`HEAVY` và bài chưa có tương tác nào).
6. **Ánh xạ sang danh sách bản ghi đọc:** `TrendingReadRepository` đóng gói kết quả SQL thành `List<PostActivityRow>` và trả về cho `TrendingServiceImpl`.
7. **Tính điểm suy giảm cho từng bài (`Vòng lặp với từng PostActivityRow`):** `TrendingServiceImpl` gọi `TrendingCalculator.postScore(publishedAt, computedAt, u, c, b)` để tính điểm theo công thức bán rã 7 ngày `0.5^(ageDays/7) × (1 + 2U + C + B)` trên tuổi thực liên tục `ageDays` (giữ nguyên phần lẻ, không áp ngưỡng tương tác tối thiểu theo `BR-M14-12`).
8. **Nhận điểm thực `double` của bài viết:** `TrendingCalculator` trả giá trị `score` về cho `TrendingServiceImpl` để gom thành `PostRankEntry(postId, score, publishedAt)`.
9. **Sắp xếp bảng xếp hạng và dựng tập entity lưu trữ:** `TrendingServiceImpl` sắp xếp toàn bộ `PostRankEntry` theo bộ khóa xác định `(score DESC, publishedAt DESC, postId DESC)` (`POST_RANK_COMPARATOR`) rồi tạo `List<PostTrendingStat>` (chỉ lưu `postId`, `score`, `computedAt`; không lưu cột `age` theo `DB-M14 DD-M14-01`).
10. **Xóa toàn bộ dữ liệu kỳ trước trong bảng thống kê:** `TrendingServiceImpl` gọi `PostTrendingStatRepository.deleteAllInBatch()` trong cùng giao dịch để loại bỏ cả các bài đã vượt 28 ngày hoặc không còn đủ điều kiện hiển thị.
11. **Phát lệnh xóa xuống CSDL:** `PostTrendingStatRepository` thực thi `DELETE FROM post_trending_stats` trên `PostgreSQL` (nhờ MVCC, các truy vấn HTTP đọc song song vẫn thấy dữ liệu kỳ `K0` cũ nguyên vẹn cho tới khi commit).
12. **Đẩy lệnh xóa ra cơ sở dữ liệu trước khi chèn lô mới:** `TrendingServiceImpl` gọi `PostTrendingStatRepository.flush()` nhằm bảo đảm `DELETE` hoàn tất trên kết nối giao dịch trước khi chèn các bản ghi trùng khóa chính `post_id`.
13. **Lưu lô toàn bộ kết quả mới:** `TrendingServiceImpl` gọi `PostTrendingStatRepository.saveAll(List<PostTrendingStat>)` để nạp toàn bộ điểm mới của kỳ `K1` xuống bảng thống kê.
14. **Chèn theo lô và commit nguyên tử (`Nhánh Ghi DB thành công`):** `PostTrendingStatRepository` gửi lệnh `INSERT` theo lô `post_trending_stats(post_id, score, computed_at)` tới `PostgreSQL` và thực hiện `COMMIT` toàn bộ giao dịch.
15. **Xác nhận hoàn tất commit từ CSDL:** `PostgreSQL` hoàn tất chuyển trạng thái MVCC nguyên tử từ `K0` sang `K1` và xác nhận về cho `PostTrendingStatRepository`.
16. **Trả tập entity đã lưu về service:** `PostTrendingStatRepository` trả `List<PostTrendingStat>` đã lưu về cho `TrendingServiceImpl`.
17. **Trả bản chụp bất biến sau commit về tác vụ nền:** Giao dịch `@Transactional` kết thúc thành công; `TrendingServiceImpl` trả `PostTrendingSnapshot(computedAt, immutableEntries)` về cho `TrendingJob`.
18. **Cập nhật bộ nhớ đệm 3 lượt tính sau khi DB đã commit:** `TrendingJob` gọi `TrendingSnapshotCache.putPostSnapshot(snapshot)` để lưu bản chụp `K1` mới nhất lên đầu hàng đợi (chỉ thực hiện **sau commit** để cache không bao giờ lệch hoặc chứa dữ liệu chưa lưu DB).
19. **Xác nhận lưu snapshot thành công:** `TrendingSnapshotCache` giữ lại tối đa 3 lượt tính gần nhất (bảo toàn `K0` cho các lượt đang cuộn theo `BR-M14-19`) và trả `void` về cho `TrendingJob`, kết thúc lượt chạy.
20. **Hoàn tác toàn bộ giao dịch khi gặp lỗi CSDL (`Nhánh Lỗi CSDL DataAccessException`):** Nếu bước `deleteAllInBatch` hoặc `saveAll` phát sinh lỗi kết nối hay vi phạm khóa ngoại, giao dịch PostgreSQL tự động `ROLLBACK` hoàn toàn, khôi phục nguyên vẹn toàn bộ bảng `post_trending_stats` của kỳ `K0` cũ.
21. **Thoát ngoại lệ về `TrendingJob` để ghi nhật ký và chờ chu kỳ sau:** `TrendingServiceImpl` ném `DataAccessException` ra `TrendingJob`; `TrendingJob` bắt ngoại lệ, **không** gọi `TrendingSnapshotCache.putPostSnapshot`, ghi log mức `ERROR` để vận hành theo dõi và giữ tiến trình scheduler sống cho chu kỳ `fixedDelay` 15 phút kế tiếp.

<!-- sequence-steps:authored:end -->

## 4. Kiểm chứng thiết kế theo kịch bản và yêu cầu

### 4.1 Ma trận kiểm chứng `AUT-M14-001` & `FR-M14-03`

| Đối tượng kiểm chứng | Kết quả mong đợi theo FR/SC | Lớp & bước đảm bảo | Đánh giá |
|---|---|---|---|
| `S0`, `S7`, `S14`, `S28`, `SF` | `S0=1.0`, `S7=4.5`, `S14=6.75`, `S28=2.5625`, `SF≈6.363961` (tuổi thực giữ phần lẻ, bán rã 7 ngày, `B` trọng số `1` theo `DEC-259`). | `TrendingCalculator.postScore`. | Đạt |
| `TIE-A` vs `TIE-B` & `GAP-SC-M14-002` | Hòa `score = 1.5` → bài đăng mới hơn (`TIE-A`) đứng trước; hòa tiếp thời điểm đăng → `postId DESC`. | `TrendingCalculator.POST_RANK_COMPARATOR`. | Đạt |
| `D-CURRENT` (`U=3, C=4, B=2`, 1.000 view → `S≈11.774408`) | Chỉ đếm upvote bài (bỏ upvote comment và upvote đã rút, giữ upvote của user `DELETED`), đếm comment + reply `NORMAL` chưa xóa/gỡ, đếm bookmark hiện có; bỏ qua lượt xem. | `TrendingReadRepository.loadPostActivities`. | Đạt |
| `D-AGE` (`t=28` vào, `t>28` loại) | Đúng `28.0` ngày còn trong kết quả; vượt `28.0` ngày bị loại ở lượt tính kế tiếp. | Điều kiện `p.published_at >= :cutoff28d` + kiểm `ageDays <= 28.0d`. | Đạt |
| `D-BATCH` (`K0 → K1`, `≤ 30` phút, lượt đang mở giữ `K0`) | Chu kỳ `fixedDelay = 15` phút bảo đảm tương tác phản ánh `≤ 30` phút (`FR-M14-03.15`); `K0` được giữ trong 3 lượt của `TrendingSnapshotCache`. | `TrendingJob` + `TrendingSnapshotCache`. | Đạt |
| `D-SCORE-STATUS`, `D-FLAGS` | Tác giả `BANNED`/`HEAVY` tính cùng công thức; cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED` Tắt không làm dừng job hay đổi công thức. | `VisiblePostSql` + không gọi `FeatureSwitchService`. | Đạt |
| `GAP-SC-M14-005` (lỗi giữa chừng khi ghi DB) | Rollback giữ nguyên dữ liệu cũ trong DB, không cập nhật cache, không gián đoạn lượt đọc và tự chạy lại ở chu kỳ sau. | `@Transactional` trên `TrendingServiceImpl.recomputePostTrending()` + cập nhật cache sau commit ở `TrendingJob`. | Đạt (theo đề xuất thiết kế) |

### 4.2 Khuyết thiếu còn lại & ghi chú triển khai

| Mã | Loại | Nội dung | Hướng xử lý |
|---|---|---|---|
| `IMP-M14-PJ-01` | Chỉ mục vật lý cho truy vấn tổng hợp 28 ngày | Truy vấn `loadPostActivities` quét `posts` trong 28 ngày và tổng hợp `upvotes`, `comments`, `bookmarks`. Cần có các chỉ mục vật lý đề xuất ở `ARCH-001` §5.21: `posts(publish_state, mod_state, published_at DESC)`, `upvotes(post_id) WHERE post_id IS NOT NULL`, `comments(post_id) WHERE deleted_at IS NULL AND mod_state = 'NORMAL' AND is_removed_from_group = FALSE`, `bookmarks(post_id)`. | Bổ sung vào Flyway migration của giai đoạn triển khai DB. |
| `IMP-M14-PJ-02` | Bài vừa bị xóa cứng giữa bước đọc (bước 3) và bước ghi (bước 7) | Nếu tác vụ xóa cứng bài viết chạy song song và xóa một hàng `posts` trong vài trăm mili-giây giữa `loadPostActivities` và `saveAll(post_trending_stats)`, FK `R-M14-01` có thể gây `DataIntegrityViolationException`. | Giao dịch rollback an toàn giữ nguyên `K0` và tự thử lại ở kỳ sau (hoặc dùng `INSERT ... ON CONFLICT` lọc tồn tại `posts` nếu tần suất xóa cứng cao trong tương lai). |
| `IMP-M14-PJ-03` | Mở rộng đa instance sau MS1 | Ở MS1, iShare chạy đơn instance (`DEC-135`) nên `@Scheduled(fixedDelay = 900_000L)` và `TrendingSnapshotCache` trong bộ nhớ đáp ứng đủ. Nếu mở rộng nhiều instance sau MS1, cần khóa phân tán (như PostgreSQL advisory lock / ShedLock) và lưu snapshot dùng chung (Redis hoặc cột `run_id` giữ 3 kỳ). | Giữ đúng thiết kế đơn instance của `ARCH-001 v0.5`, ghi nhận điểm mở rộng cho giai đoạn sau MS1. |
