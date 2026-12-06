<!-- [Vietnamese Doc] Phân tích và thiết kế tĩnh cho biến thể M14_topic-tag-trending-job — Tác vụ nền tính điểm Chủ đề & Tag thịnh hành. -->

# M14 — Tác vụ nền tính điểm Chủ đề & Tag thịnh hành (`M14_topic-tag-trending-job`): phân tích và thiết kế tĩnh

- **Biến thể đã chốt:** `M14_topic-tag-trending-job` (`AUT-M05-001`, `RULE-M05-002`; `FR-M05-05.01..14`, `BR-M05-26/29/30/31`).
- **Tài liệu liên quan:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Chi tiết thực thi](detail.md) · [Báo cáo thiết kế](report.md).
- **Trạng thái nguồn:** `FR-M05 v1.7` (Đã chốt — `FR-M05-05`, `BR-M05-26/29/30/31`), `FR-M14 v1.1` (Đã chốt — `FR-M14-02.06`, `BR-M14-24`), `SC-M05 v1.5` (Đang soạn — `AUT-M05-001`, `RULE-M05-002`, mục `Minh họa đối soát Trending`), `SC-M14 v1.5` (Đang soạn — `GAP-SC-M14-002/005`), `ARCH-001 v0.5` (Chờ duyệt triển khai — §5.6, §5.16, §5.20, §9 #2, Phụ lục A), `DB-M05 v1.0` & `CD-M05 v1.0` (Đã chốt, lưu ý bảng đầu `CD-M05` còn ghi nháp 0.1).

---

## 1. Phân tích

### 1.1 Đọc theo từng bước hành vi nền (`AUT-M05-001`, `FR-M05-05`)

Biến thể này là **tác vụ nền định kỳ không có giao diện người dùng (không có client, không có endpoint HTTP)**. Bộ lập lịch máy chủ kích hoạt định kỳ cách nhau **15 phút** (`@Scheduled(fixedDelay = 900_000L)`, nằm trong dải 15–30 phút của `BR-M05-30`, bảo đảm tương tác đủ điều kiện phản ánh chậm nhất 30 phút theo `FR-M05-05.02`).

| Bước `AUT-M05-001` & điều kiện nguồn | Điểm kích hoạt / ranh giới | Dữ liệu vào / ra | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `FR-M05-05.01/.02/.03`, `BR-M05-30`: Tới kỳ tính lại (15–30 phút) → chốt mốc `T = computedAt` và cửa sổ trượt liên tục `7 × 24` giờ `[T - 7 days, T]` (không phải tuần lịch thứ Hai–Chủ nhật). | `TopicTagTrendingSchedulerBoundary` (bộ lập lịch nền, không màn hình) | `computedAt = T`, `windowStart = T - 7 days` (`in`) | `A15` `triggerTaxonomyTrendingBatch(now)` → gọi kiểm soát tính toán cho cả Topic và Tag trên cùng một mốc thời gian `T` · Chủ sở hữu: `TopicTagTrendingSchedulerBoundary`. |
| `FR-M05-05.04/.05/.06/.07/.08/.11/.12/.13`, `BR-M05-26/29`, `FR-M01-12.08/.09`: Xét mọi bài đang hiện trên feed chính (bất kể ngày đăng) liên kết với `Topic` chưa xóa (`deleted_at IS NULL`) hoặc `Tag` đang `ACTIVE`. Với mỗi bài, đếm hoạt động phát sinh trong `[windowStart, T]`: bài đăng mới `+1`, upvote bài (giữ upvote của tài khoản `DELETED`, loại upvote bình luận và upvote đã rút) `+2`, bình luận & trả lời `NORMAL` chưa xóa/gỡ `+1`, bookmark đang còn (đã loại bookmark bị rút và của tài khoản `DELETED`) `+1`; bỏ qua lượt xem. Bài nhiều Topic/Tag cộng **đủ** điểm bài cho từng Topic và từng Tag `ACTIVE` (không chia). | Tầng đọc dữ liệu | Tập hoạt động cửa sổ 7 ngày gom theo `Topic` và theo `Tag` (`out`) | `A16` `aggregateWindowActivitiesForTopicsAndTags(windowStart, computedAt)` → trả `(newPostCount, upvoteInWindow, commentInWindow, bookmarkInWindow)` cho từng Topic sống và từng Tag `ACTIVE` · Chủ sở hữu: `TopicTagTrendingComputeControl`. |
| `FR-M05-05.09/.14`, `BR-M05-31`, `DB-M05 DD-M05-01`: Tính `score = newPostCount + 2*U_7d + C_7d + B_7d` (số nguyên); loại bỏ toàn bộ mục `score <= 0`; xếp theo `(score DESC, newPostCount DESC, name ASC [tiếng Việt], id ASC)`. Không lưu cột `rank` vào DB (dẫn xuất lúc đọc). | Tầng tính toán nghiệp vụ | `List<TopicTrendingStat>` (`score > 0`), `List<TagTrendingStat>` (`score > 0`) và hai bản chụp đã xếp hạng (`out`) | `A17` `computeAndFilterPositiveTaxonomyScores(aggregates, computedAt)` → lọc `score > 0`, sắp xếp xác định và tạo tập bản ghi thống kê · Chủ sở hữu: `TopicTagTrendingComputeControl`. |
| `FR-M05-05.01/.10`, `DB-M05` §5.1, `GAP-SC-M14-005`: Thay thế nguyên tử đồng thời `topic_trending_stats` và `tag_trending_stats` trong một giao dịch DB; sau khi commit mới đẩy hai snapshot mới vào `TrendingSnapshotCache` (giữ tối đa 3 lượt gần nhất). | Tầng lưu trữ & bộ nhớ đệm | Hai bảng `topic_trending_stats`, `tag_trending_stats` + 2 snapshot mới (`out`) | `A18` `replaceTaxonomyTrendingStatsAtomically(topicStats, tagStats, computedAt)` → ghi đè nguyên tử trong giao dịch; cập nhật cache sau commit · Chủ sở hữu: `TopicTagTrendingComputeControl`. |

### 1.2 Sơ đồ lớp phân tích

Tác vụ nền Chủ đề & Tag nối toàn bộ cây phân loại (`Topic`, `Tag`, `PostTopic`, `PostTag`) với bài feed chính (`Post`, `User`, `Group`), các thực thể tương tác trong cửa sổ 7 ngày (`Upvote`, `Comment`, `Bookmark`) và hai thực thể thống kê (`TopicTrendingStat`, `TagTrendingStat`), giữ đúng mã quan hệ `R-M05-01..04/15/16`, `R-M03-05/06`, `R-M04-01`, `R-M12-02`, `R-M02-03`:

```mermaid
classDiagram
    class TopicTagTrendingSchedulerBoundary {
        <<boundary>>
        +intervalMinutes
        +onScheduleTick()
    }
    class TopicTagTrendingComputeControl {
        <<control>>
        +recomputeTopicAndTagTrending()
        +calculateWindowScore()
        +replaceTaxonomySnapshots()
    }
    class Topic {
        <<entity>>
        +id
        +name
        +deletedAt
    }
    class Tag {
        <<entity>>
        +id
        +name
        +status
    }
    class PostTopic {
        <<entity>>
        +id
    }
    class PostTag {
        <<entity>>
        +id
    }
    class Post {
        <<entity>>
        +id
        +publishedAt
        +publishState
        +modState
        +isRemovedFromGroup
    }
    class User {
        <<entity>>
        +id
        +status
    }
    class Group {
        <<entity>>
        +id
        +privacy
        +modState
        +isDeleted
    }
    class Upvote {
        <<entity>>
        +id
        +upvotedAt
        +upvoterId
    }
    class Comment {
        <<entity>>
        +id
        +publishedAt
        +modState
        +deletedAt
        +isRemovedFromGroup
    }
    class Bookmark {
        <<entity>>
        +id
        +savedAt
    }
    class TopicTrendingStat {
        <<entity>>
        +score
        +newPostCount
        +rank
        +computedAt
    }
    class TagTrendingStat {
        <<entity>>
        +score
        +newPostCount
        +rank
        +computedAt
    }

    TopicTagTrendingSchedulerBoundary --> TopicTagTrendingComputeControl : triggers periodic batch
    TopicTagTrendingComputeControl --> Topic : reads non-deleted topics
    TopicTagTrendingComputeControl --> Tag : reads ACTIVE tags
    TopicTagTrendingComputeControl --> Post : filters main feed posts
    TopicTagTrendingComputeControl --> TopicTrendingStat : replaces positive stats
    TopicTagTrendingComputeControl --> TagTrendingStat : replaces positive stats
    Topic "1" -- "0..*" PostTopic : R-M05-01
    Post "1" o-- "0..3" PostTopic : R-M05-02
    Tag "1" -- "0..*" PostTag : R-M05-03
    Post "1" o-- "0..5" PostTag : R-M05-04
    Topic <|-- TopicTrendingStat : R-M05-15
    Tag <|-- TagTrendingStat : R-M05-16
    User "1" -- "0..*" Post : R-M03-05
    Group "0..1" -- "0..*" Post : R-M03-06
    Post "1" *-- "0..*" Comment : R-M04-01
    Post "0..1" -- "0..*" Upvote : R-M12-02
    Post "1" -- "0..*" Bookmark : R-M02-03
```

![Biểu đồ lớp phân tích — M14 Tác vụ nền tính điểm Chủ đề và Tag thịnh hành](diagrams/analysis-classes.svg)

### 1.3 Kiểm tra quy tắc phân tích

- **Độc lập công nghệ:** Chỉ dùng `<<boundary>>`, `<<control>>`, `<<entity>>` với mã quan hệ chuẩn CD (`R-M05-01..04/15/16`, `R-M03-05/06`, `R-M04-01`, `R-M12-02`, `R-M02-03`).
- **Quyền sở hữu vật lý (`ARCH-001` §5.16, §9 #2, Phụ lục A):** Dù nghiệp vụ công thức nằm ở `FR-M05-05` (`CD-M05`/`DB-M05`), theo `ARCH-001 v0.5`, hai bảng `topic_trending_stats` và `tag_trending_stats` thuộc quyền sở hữu mã nguồn của **`vn.ishare.discovery`** (tầng 7).
- **Loại bỏ cột `rank` ở thiết kế vật lý (`DD-M05-01`):** Sơ đồ phân tích giữ thuộc tính khái niệm `rank` theo `CD-M05`; thiết kế chi tiết không ghi cột `rank` xuống bảng DB vì thứ hạng được tính dẫn xuất lúc đọc trong `M14_trending-topics-tags`.

### 1.4 Quy tắc nghiệp vụ và điều kiện biên cần bảo toàn sang thiết kế

| Quy tắc nguồn | Yêu cầu bất biến | Cách bảo toàn trong thiết kế |
|---|---|---|
| `FR-M05-05.03/.04`, `BR-M05-29` | Cửa sổ trượt `7 × 24` giờ ngược từ `T` (`[T - 7d, T]`); tính trên mọi bài feed chính bất kể ngày đăng bài (bài đăng từ tháng trước vẫn đóng góp điểm nếu có upvote/comment/bookmark trong 7 ngày qua). | KHÔNG giới hạn `p.published_at >= T - 7d` ở điều kiện lọc bài; chỉ kiểm `p.published_at BETWEEN windowStart AND T` khi cộng điểm bài mới `+1` và `new_post_count`. |
| `FR-M05-05.05`, `VisiblePostSql` | Chỉ tính bài đang hiển thị feed chính (ngoài nhóm + nhóm Public đang hiện, `PUBLISHED`, `NORMAL`, chưa gỡ khỏi nhóm, tác giả khác `DEACTIVATED`/`DELETED`); loại bài nhóm Private, bị ẩn/xóa. | Áp dụng chung `VisiblePostSql.MAIN_FEED_PREDICATE` trước khi cộng điểm. |
| `FR-M05-05.06`, `FR-M05-05.07`, `BR-M05-26` | Bài gắn nhiều Topic/Tag cộng **đủ** điểm của bài cho từng Topic và từng Tag `ACTIVE` (không chia); bỏ qua Topic đã xóa (`deleted_at IS NOT NULL`) và Tag `DISABLED`. | Tính tổng điểm cửa sổ `7` ngày **một lần cho mỗi bài hợp lệ** trong CTE (`post_window_scores`), sau đó `JOIN post_topics` + `topics (deleted_at IS NULL)` và `JOIN post_tags` + `tags (status = 'ACTIVE')` để cộng nguyên điểm bài vào từng mục. |
| `FR-M05-05.08/.11/.12/.13`, `FR-M01-12.08/.09`, `BR-M05-29` | Điểm bài mới `+1`, upvote bài `+2` (giữ upvote của tài khoản `DELETED`), comment + reply `NORMAL` `+1`, bookmark hiện có `+1` (loại bookmark đã rút và của tài khoản `DELETED`); không tính view và upvote comment. | Nhánh đếm trong `TrendingReadRepository` lọc chính xác `upvotes.post_id IS NOT NULL AND upvoted_at BETWEEN :windowStart AND :computedAt`, `comments` (`deleted_at IS NULL AND mod_state = 'NORMAL' AND is_removed_from_group = FALSE AND published_at BETWEEN ...`), `bookmarks (saved_at BETWEEN ...)`. |
| `FR-M05-05.09/.14`, `BR-M05-31`, `DD-M05-01` | Chỉ lưu mục có `score > 0`; không lưu `rank` xuống DB; thứ tự xếp hạng trong snapshot: `score DESC` → `newPostCount DESC` → `name ASC` (tiếng Việt) → `id ASC` (`GAP-SC-M14-002`). | Lọc `HAVING score > 0` (và kiểm `score > 0` trong Java); sắp xếp bằng `TrendingCalculator.TAXONOMY_RANK_COMPARATOR` dùng `VI_COLLATOR`. |
| `FR-M05-05.02`, `BR-M05-30`, `GAP-SC-M14-005` | Chu kỳ 15–30 phút (phản ánh chậm nhất 30 phút); thay thế nguyên tử DB trong giao dịch; cập nhật cache sau commit. | `@Scheduled(fixedDelay = 900_000L)` (15 phút); `@Transactional` trên `recomputeTopicAndTagTrending()`, chỉ đẩy `TrendingSnapshotCache` sau khi giao dịch commit. |

---

## 2. Thiết kế tĩnh

### 2.1 Giao diện và phía Client — Không có Client

> **Biến thể tác vụ nền (`M14_topic-tag-trending-job`) không có màn hình UI, không có lớp Client và không mở endpoint HTTP.**

- **Điểm kích hoạt thực tế (`ARCH-001` §5.20):** Phương thức `TrendingJob.refreshTopicAndTagTrending()` được Spring Scheduler kích hoạt tự động trên tiến trình backend đơn instance (`DEC-135`):
  - `@Scheduled(fixedDelayString = "${ishare.trending.taxonomy-delay-ms:900000}")` (mặc định `900_000 ms` = **15 phút** tính sau khi lượt trước kết thúc, bảo đảm chu kỳ 15–30 phút và độ trễ tối đa 30 phút theo `FR-M05-05.02`, `BR-M05-30`).
  - Không dùng `@Async` và không dùng Spring Application Events (`ARCH-001` §5.5 & §5.20).
  - Kết quả tính được tiêu thụ bởi biến thể đọc [M14_trending-topics-tags](../M14_trending-topics-tags/detail.md).

### 2.2 Phân bổ tầng Backend và phạm vi module

Mọi thành phần của tác vụ nền nằm trong **`vn.ishare.discovery`** (tầng 7 — `ARCH-001` §5.16, §9 #2 & Phụ lục A):

| Tầng | Lớp / Interface (`package`) | Trách nhiệm chính trong `M14_topic-tag-trending-job` |
|---|---|---|
| **Scheduler** | `TrendingJob` (`vn.ishare.discovery.service`) | Khai báo `@Scheduled(fixedDelayString = "${ishare.trending.taxonomy-delay-ms:900000}")` trên `refreshTopicAndTagTrending()`. Gọi `trendingService.recomputeTopicAndTagTrending()` (chạy trong `@Transactional`) rồi **chỉ sau khi commit** mới gọi `snapshotCache.putTopicSnapshot(...)` và `snapshotCache.putTagSnapshot(...)`. Bắt và ghi log lỗi ở biên job (`GAP-SC-M14-005`). |
| **Service Interface** | `TrendingService` (`vn.ishare.discovery.service.interfaces`) | Khai báo `TaxonomyTrendingBatch recomputeTopicAndTagTrending()`. |
| **Service Impl** | `TrendingServiceImpl` (`vn.ishare.discovery.service.impl`) | `@Transactional`: chốt `computedAt = Instant.now(clock)` và `windowStart = computedAt.minus(7, ChronoUnit.DAYS)`; gọi `readRepository.loadTopicWindowActivities` và `loadTagWindowActivities`; tính `score` nguyên bằng `TrendingCalculator.taxonomyScore(...)`, lọc `score > 0`, xếp theo `TAXONOMY_RANK_COMPARATOR`; thay thế nguyên tử `topic_trending_stats` và `tag_trending_stats` qua 2 JPA repository; trả `TaxonomyTrendingBatch(topicSnapshot, tagSnapshot)`. |
| **Domain Calculator** | `TrendingCalculator` (`vn.ishare.discovery.service`) | Hàm thuần túy `taxonomyScore(int newPosts, int upvotes, int comments, int bookmarks) : int` (`newPosts + 2*upvotes + comments + bookmarks`) và `TAXONOMY_RANK_COMPARATOR` (`score DESC, newPostCount DESC, VI_COLLATOR(name) ASC, entityId ASC`). |
| **SQL Read-Only Repo** | `TrendingReadRepository` (`vn.ishare.discovery.repository`, `JdbcClient`) | Allowlist `posts`, `users`, `groups`, `upvotes`, `comments`, `bookmarks`, `topics`, `tags`, `post_topics`, `post_tags` (`ARCH-001` §5.6). Phương thức `loadTopicWindowActivities(windowStart, computedAt)` và `loadTagWindowActivities(windowStart, computedAt)` dùng chung CTE tính hoạt động 7 ngày trên bài thỏa `VisiblePostSql`. |
| **JPA Write Repos** | `TopicTrendingStatRepository`, `TagTrendingStatRepository` (`vn.ishare.discovery.repository`, `extends JpaRepository`) | Sở hữu quyền ghi `topic_trending_stats` và `tag_trending_stats` (`ARCH-001` §5.16 & Phụ lục A). Dùng `deleteAllInBatch()`, `flush()`, `saveAll(...)`. |
| **JPA Entities** | `TopicTrendingStat`, `TagTrendingStat` (`vn.ishare.discovery.entity`) | Ánh xạ `topic_trending_stats(topic_id PK, score INT, new_post_count INT, computed_at TIMESTAMPTZ)` và `tag_trending_stats(tag_id PK, score INT, new_post_count INT, computed_at TIMESTAMPTZ)` — không có cột `rank` (`DB-M05 DD-M05-01`). |
| **Snapshot Cache (đề xuất)** | `TrendingSnapshotCache` (`vn.ishare.discovery.service`) | Lưu song song tối đa 3 lượt tính gần nhất cho `TopicTrendingSnapshot` và `TagTrendingSnapshot`, phục vụ cuộn trang ổn định ở `M14_trending-topics-tags`. |

### 2.3 Ánh xạ thao tác phân tích sang thiết kế

| Mã thao tác phân tích | Đầu vào / đầu ra phân tích | Thiết kế Backend & CSDL |
|---|---|---|
| `A15` `triggerTaxonomyTrendingBatch` | Nhịp 15–30 phút, cửa sổ `[T - 7d, T]` | `TrendingJob.refreshTopicAndTagTrending()` (`@Scheduled(fixedDelay = 900_000L)`) gọi `TrendingService.recomputeTopicAndTagTrending()`, chốt `computedAt = Instant.now(clock)` và `windowStart = computedAt.minus(7, ChronoUnit.DAYS)`. |
| `A16` `aggregateWindowActivitiesForTopicsAndTags` | Hoạt động 7 ngày của bài feed chính (bất kể tuổi bài), gom đủ điểm cho mỗi Topic sống và Tag `ACTIVE` | `TrendingReadRepository.loadTopicWindowActivities(windowStart, computedAt)` và `loadTagWindowActivities(windowStart, computedAt)` dùng CTE `post_window_activity` (lọc `VisiblePostSql`, đếm theo `published_at`, `upvoted_at`, `comments.published_at`, `saved_at` trong `[windowStart, computedAt]`) rồi `JOIN post_topics` (`topics.deleted_at IS NULL`) và `JOIN post_tags` (`tags.status = 'ACTIVE'`). |
| `A17` `computeAndFilterPositiveTaxonomyScores` | `score > 0`, xếp `(score DESC, newPostCount DESC, name ASC, id ASC)`, không lưu `rank` | `TrendingCalculator.taxonomyScore(...)`, lọc `score > 0`, sắp xếp bằng `TAXONOMY_RANK_COMPARATOR` (dùng `VI_COLLATOR`), dựng `TopicTrendingStat.of(...)` và `TagTrendingStat.of(...)`. |
| `A18` `replaceTaxonomyTrendingStatsAtomically` | Ghi đè nguyên tử 2 bảng DB + cập nhật cache 3 lượt sau commit | Trong `@Transactional`: `deleteAllInBatch()` → `flush()` → `saveAll(...)` cho cả `TopicTrendingStatRepository` và `TagTrendingStatRepository`. Sau khi commit trả về `TaxonomyTrendingBatch`, `TrendingJob` mới gọi `snapshotCache.putTopicSnapshot(...)` và `putTagSnapshot(...)`. |
