<!-- [Vietnamese Doc] Chi tiết thực thi cho biến thể M14_topic-tag-trending-job — Tác vụ nền tính điểm Chủ đề & Tag thịnh hành. -->

# M14 — Tác vụ nền tính điểm Chủ đề & Tag thịnh hành (`M14_topic-tag-trending-job`): chi tiết thực thi

- **Biến thể đã chốt:** `M14_topic-tag-trending-job` (`AUT-M05-001`, `RULE-M05-002`).
- **Tác nhân / Kích hoạt:** Bộ lập lịch Spring `@Scheduled(fixedDelayString = "${ishare.trending.taxonomy-delay-ms:900000}")` (mặc định 15 phút tính sau khi lượt trước kết thúc; **không có client, không có UI, không có HTTP endpoint**).
- **Tiền điều kiện:** Ứng dụng Spring Boot đang chạy (đơn instance theo `DEC-135`), PostgreSQL sẵn sàng kết nối. Không phụ thuộc `MAINTENANCE_MODE`, `GROUP_ENABLED` hay `GAMIFICATION_ENABLED`.
- **Kết quả nghiệp vụ:** Tính điểm nguyên trên cửa sổ trượt `7 × 24` giờ `[T - 7d, T]` cho mọi Chủ đề chưa bị xóa (`topics.deleted_at IS NULL`) và Tag đang hoạt động (`tags.status = 'ACTIVE'`) dựa trên bài feed chính bất kể ngày đăng bài; chỉ ghi mục có `score > 0` vào `topic_trending_stats` và `tag_trending_stats` (không lưu cột `rank` theo `DD-M05-01`) trong một giao dịch nguyên tử và cập nhật `TrendingSnapshotCache` (giữ 3 lượt gần nhất) sau khi commit.
- **Liên kết:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

## 1. Yêu cầu và hợp đồng thiết kế

### 1.1 Truy vết quy tắc nền và ví dụ đối soát (`SC-M05` §5 `AUT-M05-001`)

| Kịch bản đối soát `SC-M05` §5 (`T = 09/11/2026 10:00+07`, cửa sổ từ `02/11 10:00`) | Yêu cầu nguồn | Thao tác & phép tính đảm bảo |
|---|---|---|
| **Bài A** (Toán học + Tin học + `#bayes` ACTIVE, đăng `05/11`, `3` upvote bài, `1` comment gốc + `1` reply `NORMAL`, `1` bookmark trong cửa sổ) → đóng góp `1 + 3×2 + 2 + 1 = 10` cho **cả** Toán học, Tin học và `#bayes` (không chia). | `FR-M05-05.06/.08`, `BR-M05-29` | CTE `post_window_activity` tính cho Bài A: `new_post = 1, u = 3, c = 2, b = 1` → `JOIN post_topics` và `JOIN post_tags` cộng đủ `(1, 3, 2, 1)` vào từng Topic và từng Tag `ACTIVE`. |
| **Bài B** (Toán học, đăng `20/10` ngoài cửa sổ, `2` upvote trong cửa sổ + `1` upvote `01/11` ngoài cửa sổ) → đóng góp `0 + 2×2 = 4` điểm (bài cũ vẫn tính tương tác trong 7 ngày). | `FR-M05-05.03/.04`, `BR-M05-29` | Không lọc `p.published_at >= windowStart` khi lấy bài; chỉ lọc `upvoted_at BETWEEN :windowStart AND :computedAt` khi đếm upvote. |
| **Bài C** (Toán học, đăng `02/11 09:00` ngoài cửa sổ `10:00`, `1` comment `03/11`) → đóng góp `0 + 1 = 1` điểm (`new_post_count` không tăng). | `FR-M05-05.03/.04`, `BR-M05-29` | Cửa sổ trượt chính xác theo `TIMESTAMPTZ` (`02/11 10:00` đến `09/11 10:00`), không làm tròn theo ngày lịch. Toán học nhận tổng `10 + 4 + 1 = 15`. |
| **Bài D** (thuộc nhóm `Private`, `20` upvote) → `0` điểm (bị loại hoàn toàn). | `FR-M05-05.05`, `VisiblePostSql` | `VisiblePostSql.MAIN_FEED_PREDICATE` loại mọi nhóm `Private`, nhóm ẩn/xóa, bài gỡ khỏi nhóm, bài ẩn/xóa, tác giả `DEACTIVATED`/`DELETED`. |
| **Tài khoản `DELETED` & tương tác rút:** Bookmark ở Bài A bị xóa trước giờ tính (kể cả do user `DELETED`) → Bài A còn `9` điểm; upvote của user `DELETED` còn giữ (`upvoter_id = NULL`) → vẫn cộng `+2`; view và upvote comment → `0` điểm. | `FR-M05-05.11/.12/.13`, `FR-M01-12.08/.09`, `BR-M05-29` | `upvotes WHERE post_id IS NOT NULL` (không yêu cầu `upvoter_id IS NOT NULL`); `bookmarks` chỉ chứa hàng còn sống vì đã xóa cứng khi rút hoặc xóa tài khoản. |
| **Tag vô hiệu hóa & mục điểm `0`:** Tag `DISABLED` không tính; `Góc Chill` có `score = 0` bị loại; bộ hòa điểm (`Ngữ văn 12/0`, `Tin học 10/2`, `Hướng nghiệp 10/1`, `Toán học 10/1`) xếp đúng thứ tự và **không** lưu cột `rank` vào DB. | `FR-M05-05.07/.09/.10/.14`, `BR-M05-26/31`, `DD-M05-01` | Lọc `tags.status = 'ACTIVE'`, `topics.deleted_at IS NULL`, `score > 0`; sắp xếp trong snapshot bằng `TAXONOMY_RANK_COMPARATOR` (`VI_COLLATOR` + `entityId ASC`). |
| **Độ trễ phản ánh ≤ 30 phút:** Tương tác lúc `10:05` phải có trong điểm chậm nhất `10:35`. | `FR-M05-05.02`, `BR-M05-30` | `@Scheduled(fixedDelay = 900_000L)` (15 phút) đáp ứng biên 15–30 phút và thời gian phản ánh `≤ 30` phút. |

### 1.2 Sơ đồ lớp thiết kế

> **Không có Client:** Biến thể chỉ chạy ở tầng máy chủ (`vn.ishare.discovery`), được kích hoạt bởi Spring Scheduler (`@Scheduled`).

#### Backend hợp nhất (`M14_topic-tag-trending-job`)

```mermaid
classDiagram
    class TrendingJob {
        <<discovery.service @Scheduled>>
        -trendingService: TrendingService
        -snapshotCache: TrendingSnapshotCache
        +refreshTopicAndTagTrending() void
    }
    class TrendingService {
        <<interface discovery.service>>
        +recomputeTopicAndTagTrending() TaxonomyTrendingBatch
    }
    class TrendingServiceImpl {
        <<discovery.service.impl>>
        -readRepository: TrendingReadRepository
        -topicTrendingStatRepository: TopicTrendingStatRepository
        -tagTrendingStatRepository: TagTrendingStatRepository
        -calculator: TrendingCalculator
        -clock: Clock
        +recomputeTopicAndTagTrending() TaxonomyTrendingBatch
    }
    class TrendingCalculator {
        <<discovery.service>>
        +WINDOW_DAYS: long
        +TAXONOMY_RANK_COMPARATOR: Comparator~TaxonomyRankEntry~
        +taxonomyScore(newPosts: int, upvotes: int, comments: int, bookmarks: int) int
    }
    class TrendingReadRepository {
        <<discovery.repository JdbcClient>>
        -jdbc: JdbcClient
        +loadTopicWindowActivities(windowStart: Instant, computedAt: Instant) List~TaxonomyActivityRow~
        +loadTagWindowActivities(windowStart: Instant, computedAt: Instant) List~TaxonomyActivityRow~
    }
    class VisiblePostSql {
        <<discovery.repository>>
        +MAIN_FEED_PREDICATE: String
    }
    class TaxonomyActivityRow {
        <<record>>
        +entityId: long
        +name: String
        +newPostCount: int
        +upvoteCount: int
        +commentCount: int
        +bookmarkCount: int
    }
    class TopicTrendingStatRepository {
        <<interface discovery.repository JpaRepository>>
        +deleteAllInBatch() void
        +flush() void
        +saveAll(entities: Iterable~TopicTrendingStat~) List~TopicTrendingStat~
    }
    class TagTrendingStatRepository {
        <<interface discovery.repository JpaRepository>>
        +deleteAllInBatch() void
        +flush() void
        +saveAll(entities: Iterable~TagTrendingStat~) List~TagTrendingStat~
    }
    class TopicTrendingStat {
        <<discovery.entity>>
        +topicId: Long
        +score: int
        +newPostCount: int
        +computedAt: Instant
        +of(topicId: long, score: int, newPostCount: int, computedAt: Instant)$ TopicTrendingStat
    }
    class TagTrendingStat {
        <<discovery.entity>>
        +tagId: Long
        +score: int
        +newPostCount: int
        +computedAt: Instant
        +of(tagId: long, score: int, newPostCount: int, computedAt: Instant)$ TagTrendingStat
    }
    class TrendingSnapshotCache {
        <<discovery.service proposed>>
        -topicRuns: ConcurrentHashMap~Instant, TopicTrendingSnapshot~
        -tagRuns: ConcurrentHashMap~Instant, TagTrendingSnapshot~
        +MAX_RETAINED_RUNS: int
        +putTopicSnapshot(snapshot: TopicTrendingSnapshot) void
        +putTagSnapshot(snapshot: TagTrendingSnapshot) void
    }
    class TaxonomyTrendingBatch {
        <<record>>
        +topicSnapshot: TopicTrendingSnapshot
        +tagSnapshot: TagTrendingSnapshot
    }
    class Topic {
        <<topic.entity read-only>>
        +id: Long
        +name: String
        +deletedAt: Instant
    }
    class Tag {
        <<topic.entity read-only>>
        +id: Long
        +name: String
        +status: TagStatus
    }
    class Post {
        <<post.entity read-only>>
        +id: Long
        +publishedAt: Instant
        +publishState: PublishState
        +modState: ModState
        +removedFromGroup: boolean
    }

    TrendingJob --> TrendingService : runs transactional recompute
    TrendingJob --> TrendingSnapshotCache : updates topic and tag cache after commit
    TrendingService <|.. TrendingServiceImpl : implements
    TrendingServiceImpl --> TrendingReadRepository : loads 7-day window aggregates
    TrendingServiceImpl --> TrendingCalculator : computes integer scores and sorts
    TrendingServiceImpl --> TopicTrendingStatRepository : replaces topic_trending_stats
    TrendingServiceImpl --> TagTrendingStatRepository : replaces tag_trending_stats
    TrendingServiceImpl ..> TopicTrendingStat : constructs entities
    TrendingServiceImpl ..> TagTrendingStat : constructs entities
    TrendingServiceImpl ..> TaxonomyTrendingBatch : returns both snapshots
    TrendingReadRepository ..> VisiblePostSql : applies main feed filter
    TrendingReadRepository ..> TaxonomyActivityRow : projects rows
    TrendingReadRepository ..> Topic : filters deletedAt is null
    TrendingReadRepository ..> Tag : filters status is ACTIVE
    TrendingReadRepository ..> Post : joins visible posts of any age
    TopicTrendingStatRepository ..> TopicTrendingStat : persists
    TagTrendingStatRepository ..> TagTrendingStat : persists
    TrendingSnapshotCache ..> TaxonomyTrendingBatch : stores topic and tag snapshots
```

![Biểu đồ lớp thiết kế Backend hợp nhất — M14 Tác vụ nền tính điểm Chủ đề và Tag thịnh hành](diagrams/server-classes.svg)

### 1.3 Hợp đồng SQL cửa sổ trượt 7 ngày và lưu trữ vật lý

**Truy vấn `TrendingReadRepository.loadTopicWindowActivities(windowStart, computedAt)` (tương tự cho Tag bằng `post_tags` + `tags WHERE t.status = 'ACTIVE'`):**

```sql
WITH visible_posts AS (
    SELECT p.id, p.published_at
    FROM posts p
    JOIN users u ON u.id = p.author_id
    LEFT JOIN groups g ON g.id = p.group_id
    WHERE /* VisiblePostSql.MAIN_FEED_PREDICATE */
          p.publish_state = 'PUBLISHED'
      AND p.mod_state = 'NORMAL'
      AND p.is_removed_from_group = FALSE
      AND u.status NOT IN ('DEACTIVATED', 'DELETED')
      AND (p.group_id IS NULL OR (g.privacy = 'PUBLIC' AND g.is_deleted = FALSE AND g.mod_state <> 'HIDDEN'))
),
post_window_activity AS (
    SELECT vp.id AS post_id,
           CASE WHEN vp.published_at >= :windowStart AND vp.published_at <= :computedAt THEN 1 ELSE 0 END AS new_post,
           COALESCE(u_win.cnt, 0) AS upvote_cnt,
           COALESCE(c_win.cnt, 0) AS comment_cnt,
           COALESCE(b_win.cnt, 0) AS bookmark_cnt
    FROM visible_posts vp
    LEFT JOIN (
        SELECT post_id, COUNT(*) AS cnt
        FROM upvotes
        WHERE post_id IS NOT NULL
          AND upvoted_at >= :windowStart AND upvoted_at <= :computedAt
        GROUP BY post_id
    ) u_win ON u_win.post_id = vp.id
    LEFT JOIN (
        SELECT post_id, COUNT(*) AS cnt
        FROM comments
        WHERE deleted_at IS NULL
          AND mod_state = 'NORMAL'
          AND is_removed_from_group = FALSE
          AND published_at >= :windowStart AND published_at <= :computedAt
        GROUP BY post_id
    ) c_win ON c_win.post_id = vp.id
    LEFT JOIN (
        SELECT post_id, COUNT(*) AS cnt
        FROM bookmarks
        WHERE saved_at >= :windowStart AND saved_at <= :computedAt
        GROUP BY post_id
    ) b_win ON b_win.post_id = vp.id
    WHERE (vp.published_at >= :windowStart AND vp.published_at <= :computedAt)
       OR u_win.cnt IS NOT NULL
       OR c_win.cnt IS NOT NULL
       OR b_win.cnt IS NOT NULL
)
SELECT t.id AS entity_id,
       t.name,
       SUM(pwa.new_post)::int AS new_post_count,
       SUM(pwa.upvote_cnt)::int AS upvote_count,
       SUM(pwa.comment_cnt)::int AS comment_count,
       SUM(pwa.bookmark_cnt)::int AS bookmark_count
FROM topics t
JOIN post_topics pt ON pt.topic_id = t.id
JOIN post_window_activity pwa ON pwa.post_id = pt.post_id
WHERE t.deleted_at IS NULL
GROUP BY t.id, t.name;
```

- **Lược đồ ghi (`DB-M05` §5.1, sở hữu mã nguồn bởi `vn.ishare.discovery` theo `ARCH-001` §9 #2 & Phụ lục A):**
  - `topic_trending_stats(topic_id BIGINT PRIMARY KEY REFERENCES topics(id), score INTEGER NOT NULL, new_post_count INTEGER NOT NULL, computed_at TIMESTAMPTZ NOT NULL)`
  - `tag_trending_stats(tag_id BIGINT PRIMARY KEY REFERENCES tags(id), score INTEGER NOT NULL, new_post_count INTEGER NOT NULL, computed_at TIMESTAMPTZ NOT NULL)`
  - Cả hai bảng **không** lưu cột `rank` (`DD-M05-01`).

## 2. Thực thi theo thứ tự lời gọi

Phạm vi `@Transactional` nằm trên `TrendingServiceImpl.recomputeTopicAndTagTrending()` để thay thế đồng bộ cả hai bảng `topic_trending_stats` và `tag_trending_stats` trên cùng một mốc `computedAt`. Nếu một trong hai bảng gặp lỗi ghi (bước 10), toàn bộ giao dịch rollback, giữ nguyên bản cũ cho cả hai bảng và không đẩy dữ liệu dở dang lên `TrendingSnapshotCache`.

| Thứ tự & chủ thể | Lời gọi, tham số và dữ liệu đọc/ghi | Điều kiện, gán trường & phạm vi giao dịch | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 · Spring Scheduler | Kích hoạt `TrendingJob.refreshTopicAndTagTrending()` theo `@Scheduled(fixedDelay = 900_000L)`. | Chạy đơn luồng; không mở giao dịch tại `TrendingJob`. | Gọi `trendingService.recomputeTopicAndTagTrending()` trong `try / catch`. |
| 2 · `TrendingServiceImpl` | Bắt đầu `@Transactional` (`READ COMMITTED`). Chốt `computedAt = Instant.now(clock)` và `windowStart = computedAt.minus(7, ChronoUnit.DAYS)`. | Một cặp `(windowStart, computedAt)` cố định cho cả Topic và Tag (ví dụ `02/11 10:00` → `09/11 10:00+07`). | Khóa cửa sổ trượt `7 × 24` giờ. |
| 3 · `TrendingReadRepository` (nhánh Topic) | `loadTopicWindowActivities(windowStart, computedAt)` qua `JdbcClient`. | CTE `visible_posts` áp `VisiblePostSql` (bất kể tuổi bài); đếm `new_post`, `upvote` (`post_id IS NOT NULL`, giữ user `DELETED`), `comment` (gốc + reply `NORMAL`), `bookmark` hiện có trong `[windowStart, computedAt]`; `JOIN post_topics` + `topics (deleted_at IS NULL)` cộng đủ điểm bài cho từng Topic. | Trả `List<TaxonomyActivityRow>` cho các Topic có hoạt động trong 7 ngày (ví dụ Toán học: `newPost=1, U=5, C=3, B=1` → điểm `15`). |
| 4 · `TrendingReadRepository` (nhánh Tag) | `loadTagWindowActivities(windowStart, computedAt)` qua `JdbcClient`. | Cùng CTE `post_window_activity`, `JOIN post_tags` + `tags WHERE status = 'ACTIVE'` (loại hoàn toàn Tag `DISABLED`). | Trả `List<TaxonomyActivityRow>` cho các Tag `ACTIVE` có hoạt động trong 7 ngày. |
| 5 · `TrendingCalculator` | Với mỗi dòng Topic và Tag: tính `score = taxonomyScore(newPostCount, upvoteCount, commentCount, bookmarkCount)`. | `score = newPostCount + 2 * upvoteCount + commentCount + bookmarkCount`. Lọc chặt chỉ giữ `score > 0` (`FR-M05-05.14`; `Góc Chill = 0` bị loại). | Hai tập `List<TaxonomyRankEntry(entityId, name, score, newPostCount)>` chỉ gồm mục điểm dương. |
| 6 · `TrendingServiceImpl` | Sắp xếp hai danh sách bằng `TrendingCalculator.TAXONOMY_RANK_COMPARATOR`. | `(score DESC, newPostCount DESC, VI_COLLATOR(name) ASC, entityId ASC)` (`Ngữ văn 12/0 → Tin học 10/2 → Hướng nghiệp 10/1 → Toán học 10/1`). | Hai danh sách xếp hạng xác định tuyệt đối. |
| 7 · `TopicTrendingStatRepository` | Dựng `List<TopicTrendingStat>` bằng `TopicTrendingStat.of(id, score, newPostCount, computedAt)` (không có `rank`); gọi `deleteAllInBatch()` → `flush()` → `saveAll(topicStats)`. | Chạy trong cùng giao dịch `@Transactional`; MVCC bảo toàn dữ liệu cũ cho luồng HTTP đang đọc. | Bảng `topic_trending_stats` sẵn sàng commit. |
| 8 · `TagTrendingStatRepository` | Dựng `List<TagTrendingStat>` bằng `TagTrendingStat.of(id, score, newPostCount, computedAt)` (không có `rank`); gọi `deleteAllInBatch()` → `flush()` → `saveAll(tagStats)`. | Chạy trong cùng giao dịch `@Transactional`; kết thúc phương thức và **commit nguyên tử** cả hai bảng. | Cả `topic_trending_stats` và `tag_trending_stats` cùng chuyển sang bản `computedAt` mới; trả `TaxonomyTrendingBatch`. |
| 9 · `TrendingJob` & `TrendingSnapshotCache` | Sau khi `recomputeTopicAndTagTrending()` trả về thành công (DB đã commit): gọi `snapshotCache.putTopicSnapshot(batch.topicSnapshot())` và `snapshotCache.putTagSnapshot(batch.tagSnapshot())`. | Giữ tối đa `MAX_RETAINED_RUNS = 3` lượt gần nhất cho mỗi loại để các phiên cuộn đang mở ở `M14_trending-topics-tags` tiếp tục ổn định (`GAP-SC-M14-002`). Ghi log tổng số Topic/Tag dương và thời gian chạy. | Hoàn tất lượt tính; lần đọc mới nhận bảng xếp hạng mới. |
| 10 · **Ca lỗi cụ thể (lỗi DB khi ghi bước 7 hoặc bước 8)** | Ví dụ `TagTrendingStatRepository.saveAll` gặp `DataAccessException` (lỗi kết nối hoặc FK sau khi `topic_trending_stats` vừa ghi). | Spring **rollback toàn bộ giao dịch** `@Transactional` → cả `topic_trending_stats` và `tag_trending_stats` đều quay về nguyên trạng kỳ trước (không bị lệch thời điểm giữa Topic và Tag). `TrendingJob` bắt ngoại lệ, **không** gọi `putTopicSnapshot`/`putTagSnapshot`, ghi log `ERROR`. | Cache và DB giữ nguyên kỳ trước, không làm gián đoạn người xem; tự chạy lại sau 15 phút (`fixedDelay`). |

## 3. Sơ đồ tuần tự chi tiết

> **Không có sơ đồ tuần tự Client:** Biến thể là tác vụ nền `@Scheduled(fixedDelay = 900_000L)`.

### 3.1 Phía Server (`TrendingJob` → `TrendingServiceImpl` → `TrendingReadRepository` → `Topic/TagTrendingStatRepository` → `TrendingSnapshotCache`)

```mermaid
sequenceDiagram
    autonumber
    participant Scheduler as Spring Scheduler (@Scheduled fixedDelay=15m)
    participant Job as TrendingJob
    participant Svc as TrendingServiceImpl
    participant ReadRepo as TrendingReadRepository
    participant Calc as TrendingCalculator
    participant TopicRepo as TopicTrendingStatRepository
    participant TagRepo as TagTrendingStatRepository
    participant DB as PostgreSQL
    participant Cache as TrendingSnapshotCache

    Scheduler->>Job: refreshTopicAndTagTrending()
    Job->>Svc: recomputeTopicAndTagTrending()
    Note over Svc: Mở giao dịch @Transactional (READ COMMITTED),<br/>chốt computedAt = Instant.now(clock) và windowStart = computedAt - 7 days

    Svc->>ReadRepo: loadTopicWindowActivities(windowStart, computedAt)
    ReadRepo->>DB: CTE visible_posts (VisiblePostSql, mọi tuổi bài) + hoạt động [windowStart, T] JOIN post_topics + topics (deleted_at IS NULL)
    DB-->>ReadRepo: ResultSet tổng hợp theo Topic sống
    ReadRepo-->>Svc: List<TaxonomyActivityRow> (topics)

    Svc->>ReadRepo: loadTagWindowActivities(windowStart, computedAt)
    ReadRepo->>DB: CTE visible_posts + hoạt động [windowStart, T] JOIN post_tags + tags (status = 'ACTIVE')
    DB-->>ReadRepo: ResultSet tổng hợp theo Tag ACTIVE
    ReadRepo-->>Svc: List<TaxonomyActivityRow> (tags)

    Svc->>Calc: Tính taxonomyScore = newPosts + 2U + C + B cho từng Topic và Tag, lọc score > 0
    Calc-->>Svc: Tập Topic và Tag điểm dương đã xếp (score DESC, newPostCount DESC, VI name ASC, id ASC)

    Svc->>TopicRepo: deleteAllInBatch() + flush() + saveAll(List<TopicTrendingStat>)
    TopicRepo->>DB: DELETE & INSERT batch topic_trending_stats (không lưu cột rank)
    Svc->>TagRepo: deleteAllInBatch() + flush() + saveAll(List<TagTrendingStat>)

    alt Ghi cả hai bảng thành công và commit giao dịch
        TagRepo->>DB: DELETE & INSERT batch tag_trending_stats và COMMIT nguyên tử
        DB-->>TagRepo: Đã commit cả hai bảng (MVCC)
        TagRepo-->>Svc: List<TagTrendingStat>
        Svc-->>Job: TaxonomyTrendingBatch(topicSnapshot, tagSnapshot)
        Note over Job,Cache: Chỉ cập nhật bộ nhớ đệm SAU KHI giao dịch DB đã commit
        Job->>Cache: putTopicSnapshot(topicSnapshot)
        Job->>Cache: putTagSnapshot(tagSnapshot)
        Note over Cache: Giữ tối đa 3 lượt gần nhất cho cả Topic và Tag
        Cache-->>Job: void
    else Lỗi CSDL (DataAccessException)
        TagRepo--xDB: ROLLBACK toàn bộ giao dịch (khôi phục đồng thời cả topic_trending_stats và tag_trending_stats)
        Svc--xJob: DataAccessException
        Note over Job: Không cập nhật TrendingSnapshotCache,<br/>ghi log ERROR và chờ chu kỳ fixedDelay 15 phút kế tiếp
    end
```

![Sơ đồ tuần tự chi tiết phía Server — M14 Tác vụ nền tính điểm Chủ đề và Tag thịnh hành](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt tác vụ nền tính điểm Chủ đề & Tag:** `Spring Scheduler` (`@Scheduled(fixedDelay = 15m)`) gọi `TrendingJob.refreshTopicAndTagTrending()` sau mỗi chu kỳ 15 phút kể từ khi lượt trước hoàn tất, đáp ứng độ trễ phản ánh `≤ 30` phút theo `FR-M05-05.02` và `BR-M05-30`.
2. **Mở giao dịch đồng bộ cho cả hai bảng thống kê:** `TrendingJob` gọi sang bean tách biệt `TrendingServiceImpl.recomputeTopicAndTagTrending()`, mở một giao dịch PostgreSQL `@Transactional(READ COMMITTED)` và chốt chung một cặp mốc cửa sổ trượt `7 × 24` giờ `[windowStart = computedAt - 7 days, computedAt]` cho cả Chủ đề và Tag.
3. **Yêu cầu tổng hợp hoạt động 7 ngày theo Chủ đề:** `TrendingServiceImpl` gọi `TrendingReadRepository.loadTopicWindowActivities(windowStart, computedAt)` để gom hoạt động trong cửa sổ trượt của mọi Chủ đề còn tồn tại.
4. **Thực thi truy vấn CTE tổng hợp Chủ đề trên CSDL:** `TrendingReadRepository` gửi câu lệnh SQL qua `JdbcClient` tới `PostgreSQL`: CTE `visible_posts` áp `VisiblePostSql` trên mọi bài feed chính **bất kể ngày đăng bài**, gom bài mới + upvote bài (kể cả từ tài khoản `DELETED`) + comment/reply `NORMAL` + bookmark còn tồn tại trong `[windowStart, computedAt]`, rồi ghép `post_topics` và `topics` (`deleted_at IS NULL`) để cộng đủ điểm cho từng Chủ đề.
5. **Nhận kết quả tổng hợp Chủ đề từ CSDL:** `PostgreSQL` trả `ResultSet` gồm `entity_id`, `name`, `new_post_count`, `upvote_count`, `comment_count`, `bookmark_count` của từng Chủ đề còn hoạt động.
6. **Chuyển đổi kết quả Chủ đề sang DTO đọc:** `TrendingReadRepository` ánh xạ các dòng SQL thành `List<TaxonomyActivityRow>` (nhánh Chủ đề) trả về cho `TrendingServiceImpl`.
7. **Yêu cầu tổng hợp hoạt động 7 ngày theo Tag:** `TrendingServiceImpl` gọi tiếp `TrendingReadRepository.loadTagWindowActivities(windowStart, computedAt)` trên cùng cửa sổ thời gian để gom hoạt động của mọi Tag đang hoạt động.
8. **Thực thi truy vấn CTE tổng hợp Tag trên CSDL:** `TrendingReadRepository` gửi truy vấn tương tự xuống `PostgreSQL`, ghép `post_tags` và `tags` với điều kiện lọc `tags.status = 'ACTIVE'` để loại hoàn toàn Tag đã bị vô hiệu hóa (`DISABLED`).
9. **Nhận kết quả tổng hợp Tag từ CSDL:** `PostgreSQL` trả `ResultSet` tổng hợp các chỉ số 7 ngày cho từng Tag `ACTIVE`.
10. **Chuyển đổi kết quả Tag sang DTO đọc:** `TrendingReadRepository` ánh xạ kết quả thành `List<TaxonomyActivityRow>` (nhánh Tag) trả về cho `TrendingServiceImpl`.
11. **Tính điểm nguyên, lọc điểm dương và sắp xếp xếp hạng:** `TrendingServiceImpl` gọi `TrendingCalculator` tính `taxonomyScore = newPosts + 2U + C + B` cho từng Chủ đề và Tag, loại bỏ hoàn toàn các mục có `score <= 0` (`FR-M05-05.14`), rồi sắp xếp theo `TAXONOMY_RANK_COMPARATOR` (`score DESC`, `newPostCount DESC`, tên tiếng Việt `VI_COLLATOR` `ASC`, `entityId ASC`).
12. **Nhận hai danh sách xếp hạng đã chuẩn hóa:** `TrendingCalculator` trả hai tập `TaxonomyRankEntry` chỉ gồm Chủ đề và Tag điểm dương đã được sắp thứ tự xác định tuyệt đối.
13. **Thay thế bảng `topic_trending_stats` trong giao dịch:** `TrendingServiceImpl` dựng `List<TopicTrendingStat>` (chỉ gồm `topicId`, `score`, `newPostCount`, `computedAt`, **không** có cột `rank` theo `DD-M05-01`) rồi gọi `TopicTrendingStatRepository.deleteAllInBatch()`, `flush()` và `saveAll(...)`.
14. **Ghi lô bảng Chủ đề thịnh hành xuống CSDL:** `TopicTrendingStatRepository` thực thi `DELETE` và `INSERT` theo lô xuống `topic_trending_stats` trên `PostgreSQL` trong giao dịch hiện hành (chưa commit để giữ đồng bộ với bảng Tag).
15. **Thay thế bảng `tag_trending_stats` trong cùng giao dịch:** `TrendingServiceImpl` dựng `List<TagTrendingStat>` (không lưu `rank`) rồi gọi `TagTrendingStatRepository.deleteAllInBatch()`, `flush()` và `saveAll(...)`.
16. **Ghi lô bảng Tag và commit nguyên tử cả hai bảng (`Nhánh Ghi cả hai bảng thành công`):** `TagTrendingStatRepository` thực thi `DELETE` và `INSERT` theo lô xuống `tag_trending_stats` trên `PostgreSQL` và thực hiện `COMMIT` đồng thời cho cả hai bảng thống kê.
17. **Xác nhận hoàn tất commit MVCC từ CSDL:** `PostgreSQL` hoàn tất chuyển trạng thái nguyên tử cho cả `topic_trending_stats` và `tag_trending_stats` cùng mốc `computedAt`, bảo đảm người đọc đồng thời không bao giờ thấy trạng thái nửa vời.
18. **Trả tập entity Tag đã lưu về service:** `TagTrendingStatRepository` trả `List<TagTrendingStat>` về cho `TrendingServiceImpl`.
19. **Trả gói hai bản chụp bất biến sau commit về tác vụ nền:** Giao dịch `@Transactional` kết thúc thành công; `TrendingServiceImpl` trả `TaxonomyTrendingBatch(topicSnapshot, tagSnapshot)` về cho `TrendingJob`.
20. **Cập nhật bộ nhớ đệm Chủ đề sau commit:** `TrendingJob` gọi `TrendingSnapshotCache.putTopicSnapshot(topicSnapshot)` để nạp bảng xếp hạng Chủ đề mới nhất vào bộ nhớ đệm (chỉ chạy sau khi DB đã commit).
21. **Cập nhật bộ nhớ đệm Tag sau commit:** `TrendingJob` gọi tiếp `TrendingSnapshotCache.putTagSnapshot(tagSnapshot)` để nạp bảng xếp hạng Tag mới nhất tương ứng.
22. **Xác nhận hoàn tất cập nhật cache 3 kỳ:** `TrendingSnapshotCache` giữ tối đa 3 lượt gần nhất cho cả Chủ đề lẫn Tag (để các lượt cuộn đang mở ở `M14_trending-topics-tags` tiếp tục ổn định theo `GAP-SC-M14-002`) và trả `void` về cho `TrendingJob`.
23. **Hoàn tác đồng thời cả hai bảng khi gặp lỗi CSDL (`Nhánh Lỗi CSDL DataAccessException`):** Nếu xảy ra lỗi kết nối hoặc ràng buộc khóa ngoại ở bất kỳ bước ghi nào của `topic_trending_stats` hay `tag_trending_stats`, giao dịch PostgreSQL tự `ROLLBACK` hoàn toàn, khôi phục nguyên trạng dữ liệu kỳ trước cho cả hai bảng để tránh lệch mốc `computedAt`.
24. **Thoát ngoại lệ về `TrendingJob` để ghi nhật ký và chờ chu kỳ kế tiếp:** `TrendingServiceImpl` ném `DataAccessException` ra `TrendingJob`; `TrendingJob` bắt ngoại lệ, không cập nhật `TrendingSnapshotCache`, ghi log mức `ERROR` và giữ scheduler chạy lại ở chu kỳ `fixedDelay` 15 phút kế tiếp.

<!-- sequence-steps:authored:end -->

## 4. Kiểm chứng thiết kế theo kịch bản và yêu cầu

### 4.1 Ma trận kiểm chứng `AUT-M05-001` & `FR-M05-05`

| Đối tượng kiểm chứng | Kết quả mong đợi theo FR/SC | Lớp & bước đảm bảo | Đánh giá |
|---|---|---|---|
| **Cửa sổ trượt 7×24 giờ & bài cũ có tương tác mới** (Bài B đăng `20/10` → `+4`, Bài C đăng `02/11 09:00` → `+1`) | Chỉ đếm hoạt động có timestamp trong `[T - 7d, T]`, không loại bài xuất bản trước cửa sổ. | CTE `visible_posts` không lọc `published_at`; các subquery lọc `upvoted_at`, `comments.published_at`, `saved_at` trong `[windowStart, T]`. | Đạt |
| **Bài nhiều Topic/Tag** (Bài A gắn Toán học + Tin học + `#bayes` → cộng đủ `10` điểm cho từng mục) | Không chia điểm giữa các Topic/Tag của cùng một bài (`FR-M05-05.06`). | CTE tính tổng hoạt động theo từng bài trước rồi `JOIN post_topics` / `post_tags` để `SUM` nguyên vẹn. | Đạt |
| **Phạm vi bài feed chính** (Bài D nhóm `Private` → `0`) | Chỉ tính bài feed chính; loại nhóm `Private`, nhóm ẩn/xóa, bài gỡ khỏi nhóm, bài ẩn/xóa, tác giả `DEACTIVATED`/`DELETED`. | `VisiblePostSql.MAIN_FEED_PREDICATE`. | Đạt |
| **Upvote `DELETED` vs Bookmark `DELETED` vs View / Upvote comment** | Giữ upvote của user `DELETED` (`+2`), loại bookmark đã xóa, loại view và upvote comment (`FR-M05-05.11..13`, `FR-M01-12.08/.09`). | `upvotes.post_id IS NOT NULL` (không lọc `upvoter_id`), `bookmarks` hiện hành, không truy vấn view hay `upvotes.comment_id`. | Đạt |
| **Topic đã xóa, Tag `DISABLED`, mục điểm `0` & không lưu `rank`** (`Góc Chill = 0`, `DD-M05-01`) | Loại `topics.deleted_at IS NOT NULL`, `tags.status = 'DISABLED'`, `score <= 0`; không lưu cột `rank` xuống DB; bộ hòa điểm xếp đúng thứ tự. | `WHERE deleted_at IS NULL`, `WHERE status = 'ACTIVE'`, lọc `score > 0`, `TAXONOMY_RANK_COMPARATOR`, entity không có `rank`. | Đạt |
| **Chu kỳ 15–30 phút & rollback nguyên tử** (`BR-M05-30`, `GAP-SC-M14-005`) | Phản ánh tương tác chậm nhất 30 phút; lỗi DB rollback đồng thời cả 2 bảng và không làm bẩn cache. | `@Scheduled(fixedDelay = 900_000L)`, `@Transactional` trên `recomputeTopicAndTagTrending()`, cập nhật cache sau commit. | Đạt |

### 4.2 Khuyết thiếu còn lại & ghi chú triển khai

| Mã | Loại | Nội dung | Hướng xử lý |
|---|---|---|---|
| `IMP-M14-TJ-01` | Chỉ mục vật lý cho truy vấn cửa sổ trượt 7 ngày | Các subquery theo thời gian tương tác cần chỉ mục trên cột thời gian để tránh quét toàn bảng khi dữ liệu lớn (`ARCH-001` §5.21): `upvotes(upvoted_at) WHERE post_id IS NOT NULL`, `comments(published_at) WHERE deleted_at IS NULL AND mod_state = 'NORMAL' AND is_removed_from_group = FALSE`, `bookmarks(saved_at)`, `post_topics(topic_id, post_id)`, `post_tags(tag_id, post_id)`. | Bổ sung vào Flyway migration của giai đoạn triển khai DB. |
| `IMP-M14-TJ-02` | Đồng bộ quyền sở hữu bảng giữa `ARCH-001 v0.5` và `DB-M05` / `CD-M05` | `ARCH-001` §9 #2 & Phụ lục A giao quyền sở hữu mã nguồn `topic_trending_stats` và `tag_trending_stats` cho `vn.ishare.discovery`, khác với chủ sở hữu BA `M05` trong `DB-SYS` và bảng đầu `CD-M05` còn ghi bản nháp `0.1`. | Đặt entity và JPA repository trong `vn.ishare.discovery`; đồng bộ bảng quyền sở hữu DB/CD ở lượt cập nhật downstream. |
| `IMP-M14-TJ-03` | Phân vùng thời gian chạy với `refreshPostTrending()` | Hai tác vụ `@Scheduled` của `TrendingJob` đều chạy chu kỳ 15 phút trên cùng một scheduler pool mặc định của Spring (1 luồng). Nhờ dùng `fixedDelay`, hai tác vụ không bao giờ tranh chấp khóa hay chạy song song chồng lấp, và có thể đặt `initialDelay` lệch nhẹ (ví dụ `60_000 ms` vs `120_000 ms`) để tránh đỉnh CPU lúc khởi động. | Cấu hình `initialDelayString` khác nhau cho hai phương thức trong `TrendingJob`. |
