<!-- [Vietnamese Doc] Phân tích và thiết kế tĩnh cho biến thể M14_post-trending-job — Tác vụ nền tính điểm Bài viết thịnh hành. -->

# M14 — Tác vụ nền tính điểm Bài viết thịnh hành (`M14_post-trending-job`): phân tích và thiết kế tĩnh

- **Biến thể đã chốt:** `M14_post-trending-job` (`AUT-M14-001`, `RULE-M14-003`; `FR-M14-03.01..15`, `DEC-259`).
- **Tài liệu liên quan:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Chi tiết thực thi](detail.md) · [Báo cáo thiết kế](report.md).
- **Trạng thái nguồn:** `FR-M14 v1.1` (Đã chốt), `US-M14` (Chờ duyệt — `AUT-M14-001`, `RULE-M14-003`), `SC-M14 v1.5` (Đang soạn — `AUT-M14-001`, `D-AGE`, `D-CURRENT`, `D-BATCH`, `D-SCORE-STATUS`, `D-FLAGS`, bảng bộ điểm `S0`/`S7`/`S14`/`S28`/`SF`/`TIE-A`/`TIE-B`, `GAP-SC-M14-002/005`), `ARCH-001 v0.5` (Chờ duyệt triển khai — §5.6, §5.16, §5.20), `DB-M14 v1.0` & `CD-M14 v1.0` (Đã chốt, lưu ý bảng đầu `CD-M14` còn ghi nháp 0.1).

---

## 1. Phân tích

### 1.1 Đọc theo từng bước hành vi nền (`AUT-M14-001`, `FR-M14-03`)

Biến thể này là **tác vụ nền định kỳ không có giao diện người dùng (không có client, không có endpoint HTTP)**. Bộ lập lịch máy chủ kích hoạt định kỳ cách nhau **15 phút** (`@Scheduled(fixedDelay = 900_000L)`, nằm trong dải 15–30 phút của `BR-M14-14`, đảm bảo mọi tương tác mới phản ánh chậm nhất 30 phút theo `FR-M14-03.15`).

| Bước `AUT-M14-001` & điều kiện nguồn | Điểm kích hoạt / ranh giới | Dữ liệu vào / ra | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `FR-M14-03.03/.04/.15`, `BR-M14-14` (`D-BATCH`): Tới chu kỳ tính lại (15–30 phút) → ghi nhận mốc thời gian tính `T` thống nhất cho toàn bộ lô (`computedAt = T`). | `PostTrendingSchedulerBoundary` (bộ lập lịch nền, không màn hình) | `computedAt = T` (`in`) | `A11` `triggerPostTrendingBatch(now)` → gọi kiểm soát tính toán với mốc `T` cố định suốt lượt chạy · Chủ sở hữu: `PostTrendingSchedulerBoundary`. |
| `FR-M14-03.01/.05/.06/.08/.09/.11/.12/.13`, `BR-M14-04/05/10/11/15/22` (`D-AGE`, `D-CURRENT`, `D-SCORE-STATUS`, `D-FLAGS`): Chọn toàn bộ bài feed chính (ngoài nhóm + nhóm Public đang hiện, tác giả khác `DEACTIVATED`/`DELETED`, bao gồm tác giả `BANNED`/`HEAVY`) có tuổi thực `t = (T - publishedAt) / 24h <= 28.0` và đếm tương tác hiệu lực hiện hành: `U` (upvote bài viết, không tính upvote bình luận), `C` (bình luận gốc + trả lời `NORMAL`, chưa xóa, chưa gỡ khỏi nhóm), `B` (bookmark đang còn). Bỏ qua lượt xem và không xét cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED`. | Tầng đọc dữ liệu | Tập `PostActivity(postId, publishedAt, U, C, B)` (`out`) | `A12` `collectEligiblePostActivities(computedAt)` → trả danh sách bài đạt điều kiện feed chính và `publishedAt >= T - 28 days` kèm `(U, C, B)` hiệu lực tại `T` · Chủ sở hữu: `PostTrendingComputeControl`. |
| `FR-M14-03.01/.02/.07/.10/.12`, `BR-M14-10/11/12/13`, `DEC-259` (`S0`, `S7`, `S14`, `S28`, `SF`, `TIE-A`, `TIE-B`): Tính `t = (T - publishedAt) / 24h` giữ phần lẻ liên tục; tính `score = 0.5^(t / 7.0) * (1 + 2*U + C + B)` cho mọi bài trong phạm vi (không ngưỡng tối thiểu, `U=C=B=0` vẫn có mặt); xếp thứ tự `(score DESC, publishedAt DESC, postId DESC)`. | Tầng tính toán nghiệp vụ | `List<PostActivity>` → `List<PostTrendingStat>` đã xếp hạng (`out`) | `A13` `computeAndRankPostScores(activities, computedAt)` → tính điểm suy giảm hàm mũ bán rã 7 ngày cho từng bài và sắp xếp xác định · Chủ sở hữu: `PostTrendingComputeControl`. |
| `FR-M14-03.04/.14`, `BR-M14-19`, `DB-M14 DD-M14-02`, `GAP-SC-M14-005`: Thay thế nguyên tử bảng `post_trending_stats` trong một giao dịch để người đọc không thấy trạng thái nửa vời; sau khi commit mới đưa bản chụp mới vào bộ nhớ đệm 3 lượt gần nhất để lượt xem mới dùng `K1` còn lượt đang mở tiếp tục giữ `K0`. | Tầng lưu trữ & bộ nhớ đệm | `List<PostTrendingStat>` → bảng `post_trending_stats` + bản chụp mới (`out`) | `A14` `replacePostTrendingStatsAtomically(stats, computedAt)` → ghi đè nguyên tử DB trong giao dịch; sau commit nạp snapshot mới (giữ tối đa 3 lượt) · Chủ sở hữu: `PostTrendingComputeControl`. |

### 1.2 Sơ đồ lớp phân tích

Vì tác vụ nền có cấu trúc biên kích hoạt (`PostTrendingSchedulerBoundary`) và tập thực thể tương tác nguồn (`Upvote`, `Comment`, `Bookmark`) khác hẳn hai luồng đọc phía người xem, biến thể này định nghĩa riêng sơ đồ lớp phân tích chuẩn (giữ nguyên mã quan hệ `R-M14-01`, `R-M03-05`, `R-M03-06`, `R-M04-01`, `R-M12-02`, `R-M02-03` theo CD của từng module):

```mermaid
classDiagram
    class PostTrendingSchedulerBoundary {
        <<boundary>>
        +intervalMinutes
        +onScheduleTick()
    }
    class PostTrendingComputeControl {
        <<control>>
        +recomputePostTrending()
        +calculateDecayScore()
        +replaceTrendingSnapshot()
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
    class PostTrendingStat {
        <<entity>>
        +score
        +age
        +computedAt
    }

    PostTrendingSchedulerBoundary --> PostTrendingComputeControl : triggers periodic batch
    PostTrendingComputeControl --> Post : filters visible posts under 28 days
    PostTrendingComputeControl --> Upvote : counts active post upvotes
    PostTrendingComputeControl --> Comment : counts normal comments and replies
    PostTrendingComputeControl --> Bookmark : counts active bookmarks
    PostTrendingComputeControl --> PostTrendingStat : replaces ranked stats
    Post <|-- PostTrendingStat : R-M14-01
    User "1" -- "0..*" Post : R-M03-05
    Group "0..1" -- "0..*" Post : R-M03-06
    Post "1" *-- "0..*" Comment : R-M04-01
    Post "0..1" -- "0..*" Upvote : R-M12-02
    Post "1" -- "0..*" Bookmark : R-M02-03
```

![Biểu đồ lớp phân tích — M14 Tác vụ nền tính điểm Bài viết thịnh hành](diagrams/analysis-classes.svg)

### 1.3 Kiểm tra quy tắc phân tích

- **Độc lập công nghệ:** Chỉ gồm `<<boundary>>`, `<<control>>`, `<<entity>>`; giữ đúng quan hệ `R-M14-01` (`Post <|-- PostTrendingStat`), `R-M03-05`, `R-M03-06`, `R-M04-01`, `R-M12-02`, `R-M02-03`.
- **Đối chiếu `age` (`DD-M14-01`):** `CD-M14` mức phân tích có thuộc tính khái niệm `age` trên `PostTrendingStat`; sang thiết kế vật lý (`DB-M14` §5.1), cột `age` bị loại khỏi bảng `post_trending_stats` vì tính lại trực tiếp từ `(computedAt - publishedAt) / 24h` trong bộ nhớ.
- **Loại trừ ngoài phạm vi:** Không đọc bảng lượt xem (chưa tồn tại ở MS1, `FR-M14-03.10`), không đọc bảng `upvotes` gắn `comment_id` (`FR-M14-03.12`), không đọc bảng `feature_switches` (`BR-M14-22`).

### 1.4 Quy tắc nghiệp vụ và điều kiện biên cần bảo toàn sang thiết kế

| Quy tắc nguồn | Yêu cầu bất biến | Cách bảo toàn trong thiết kế |
|---|---|---|
| `FR-M14-03.01`, `FR-M14-03.02`, `DEC-259` | `S = 0.5^(t / 7.0) × (1 + 2U + C + B)` với `t = (T - publishedAt) / 24h` giữ phần lẻ liên tục (chu kỳ bán rã 7 ngày). | `TrendingCalculator.postScore(publishedAt, computedAt, u, c, b)` dùng `double` chính xác (`Duration.between(publishedAt, computedAt).toMillis() / 86_400_000.0`, `Math.pow(0.5d, ageDays / 7.0d)`). |
| `FR-M14-03.05`, `BR-M14-11` (`D-AGE`, `S28`) | Bài có `t <= 28.0` (kể cả đúng `28.0` ngày) vẫn được tính; bài có `t > 28.0` bị loại hoàn toàn khỏi `post_trending_stats`. | SQL lọc `p.published_at >= :cutoff28d` (`computedAt.minus(28, ChronoUnit.DAYS)`) kết hợp kiểm tra lại `ageDays <= 28.0d` trong Java. |
| `FR-M14-03.07`, `BR-M14-12` (`S0`) | Không có ngưỡng tương tác/điểm tối thiểu; bài mới `U = C = B = 0` vẫn vào danh sách (`S = 1.0`). | Mọi bài thỏa `VisiblePostSql` và `t <= 28.0` đều được tính và ghi vào `post_trending_stats` (`LEFT JOIN` hoặc subquery đếm trả `0`). |
| `FR-M14-03.12/.13`, `BR-M14-10`, `BR-M04-18` (`D-CURRENT`) | `U` chỉ tính upvote bài (`upvotes.post_id IS NOT NULL`, giữ upvote của người dùng `DELETED` vì `upvoter_id` đã đặt `NULL` nhưng hàng vẫn còn theo `FR-M01-12.09`); `C` tính cả bình luận gốc và trả lời thỏa `deleted_at IS NULL AND mod_state = 'NORMAL' AND is_removed_from_group = FALSE`; `B` chỉ tính hàng hiện có trong `bookmarks` (đã loại bookmark bị rút và của tài khoản `DELETED` theo `FR-M02-07.06`). | Các nhánh đếm trong `TrendingReadRepository.loadPostActivities` lọc chính xác theo lược đồ `DB-M12`, `DB-M04`, `DB-M02`. |
| `FR-M14-03.08`, `FR-M14-03.11`, `BR-M14-15`, `BR-M14-22` (`D-SCORE-STATUS`, `D-FLAGS`) | Không loại hay phạt điểm tác giả `BANNED`/`HEAVY`; không phụ thuộc cờ `GROUP_ENABLED` hay `GAMIFICATION_ENABLED`. | `VisiblePostSql` chỉ loại `u.status IN ('DEACTIVATED', 'DELETED')`; `TrendingJob` không gọi `FeatureSwitchService`. |
| `FR-M14-03.04/.14/.15`, `BR-M14-14/19`, `GAP-SC-M14-002/005` | Chu kỳ 15–30 phút (chậm nhất 30 phút phản ánh tương tác mới); hòa điểm xếp bài đăng mới hơn trước (`publishedAt DESC`), khóa hòa cuối `postId DESC`; thay DB nguyên tử và không ảnh hưởng lượt xem `K0` đang mở. | `@Scheduled(fixedDelay = 900_000L)` (15 phút); ghi DB trong `@Transactional` (`deleteAllInBatch` + `flush` + `saveAll`), chỉ cập nhật `TrendingSnapshotCache` (giữ 3 lượt) **sau khi giao dịch commit**. |

---

## 2. Thiết kế tĩnh

### 2.1 Giao diện và phía Client — Không có Client

> **Biến thể tác vụ nền (`M14_post-trending-job`) không có màn hình UI, không có lớp Client và không mở endpoint HTTP.**

- **Điểm kích hoạt thực tế (`ARCH-001` §5.20):** Phương thức `TrendingJob.refreshPostTrending()` được Spring Scheduler kích hoạt tự động trên tiến trình backend đơn instance (`DEC-135`) với cấu hình:
  - `@Scheduled(fixedDelayString = "${ishare.trending.post-delay-ms:900000}")` (mặc định `900_000 ms` = **15 phút** tính từ lúc lượt trước kết thúc, loại trừ chồng lấp hai lượt chạy song song).
  - Không dùng `@Async` và không dùng Spring Application Events (`ARCH-001` §5.5 & §5.20).
  - Kết quả tính được tiêu thụ gián tiếp qua bảng `post_trending_stats` và bộ nhớ đệm `TrendingSnapshotCache` bởi biến thể đọc [M14_trending-posts](../M14_trending-posts/detail.md).

### 2.2 Phân bổ tầng Backend và phạm vi module

Mọi thành phần của tác vụ nền nằm trong **`vn.ishare.discovery`** (tầng 7 — `ARCH-001` §5.16 & Phụ lục A):

| Tầng | Lớp / Interface (`package`) | Trách nhiệm chính trong `M14_post-trending-job` |
|---|---|---|
| **Scheduler** | `TrendingJob` (`vn.ishare.discovery.service`) | Khai báo `@Scheduled(fixedDelayString = "${ishare.trending.post-delay-ms:900000}")` trên `refreshPostTrending()`. Điều phối gọi `trendingService.recomputePostTrending()` (chạy trong `@Transactional`) rồi chỉ khi giao dịch đã commit mới gọi `snapshotCache.putPostSnapshot(snapshot)`. Bắt và ghi log ngoại lệ ở biên job để lịch chạy tiếp tục ở chu kỳ sau (`GAP-SC-M14-005`). |
| **Service Interface** | `TrendingService` (`vn.ishare.discovery.service.interfaces`) | Khai báo `PostTrendingSnapshot recomputePostTrending()`. |
| **Service Impl** | `TrendingServiceImpl` (`vn.ishare.discovery.service.impl`) | `@Transactional`: lấy `computedAt = Instant.now(clock)`, gọi `readRepository.loadPostActivities(cutoff28d)`, tính điểm từng bài bằng `TrendingCalculator.postScore(...)`, sắp xếp `(score DESC, publishedAt DESC, postId DESC)`, dựng danh sách `PostTrendingStat`, thay thế toàn bộ `post_trending_stats` (`deleteAllInBatch()` → `flush()` → `saveAll(entities)`), trả về `PostTrendingSnapshot` bất biến. |
| **Domain Calculator** | `TrendingCalculator` (`vn.ishare.discovery.service`) | Hàm thuần túy không trạng thái `postScore(Instant publishedAt, Instant computedAt, int upvotes, int comments, int bookmarks) : double` và bộ so sánh `POST_RANK_COMPARATOR` (`score DESC, publishedAt DESC, postId DESC`). |
| **SQL Read-Only Repo** | `TrendingReadRepository` (`vn.ishare.discovery.repository`, `JdbcClient`) | Allowlist `posts`, `users`, `groups`, `upvotes`, `comments`, `bookmarks` (`ARCH-001` §5.6). Phương thức `loadPostActivities(Instant cutoff28d)` ghép `VisiblePostSql.MAIN_FEED_PREDICATE` + `p.published_at >= :cutoff28d` với 3 nhánh tổng hợp đếm live `(U, C, B)`. |
| **SQL Predicate** | `VisiblePostSql` (`vn.ishare.discovery.repository`) | Cung cấp hằng `MAIN_FEED_PREDICATE` chuẩn feed chính dùng chung với `M14_trending-posts` và `M14_topic-tag-trending-job`. |
| **JPA Write Repo** | `PostTrendingStatRepository` (`vn.ishare.discovery.repository`, `extends JpaRepository<PostTrendingStat, Long>`) | Sở hữu quyền ghi bảng `post_trending_stats` (`ARCH-001` §5.16 & Phụ lục A). Dùng `deleteAllInBatch()`, `flush()`, `saveAll(entities)`. |
| **JPA Entity** | `PostTrendingStat` (`vn.ishare.discovery.entity`) | Ánh xạ bảng `post_trending_stats(post_id PK, score double precision, computed_at timestamptz)` theo `DB-M14` §5.1 (không có cột `age`). Factory tĩnh `PostTrendingStat.of(postId, score, computedAt)`. |
| **Snapshot Cache (đề xuất)** | `TrendingSnapshotCache` (`vn.ishare.discovery.service`) | Phương thức `putPostSnapshot(PostTrendingSnapshot)` thêm bản chụp mới vào đầu danh sách, cắt giữ tối đa `MAX_RETAINED_RUNS = 3` lượt gần nhất; thao tác an toàn luồng để các luồng HTTP đang đọc `K0` không bị gián đoạn. |

### 2.3 Ánh xạ thao tác phân tích sang thiết kế

| Mã thao tác phân tích | Đầu vào / đầu ra phân tích | Thiết kế Backend & CSDL |
|---|---|---|
| `A11` `triggerPostTrendingBatch` | Nhịp 15–30 phút, mốc `computedAt` | `TrendingJob.refreshPostTrending()` (`@Scheduled(fixedDelay = 900_000L)`) gọi `TrendingService.recomputePostTrending()`, nhận `Instant computedAt = Instant.now(clock)` một lần duy nhất cho cả lô. |
| `A12` `collectEligiblePostActivities` | Bài feed chính tuổi `≤ 28` ngày + `(U, C, B)` hiệu lực | `TrendingReadRepository.loadPostActivities(computedAt.minus(28 days))` dùng `JdbcClient` + `VisiblePostSql.MAIN_FEED_PREDICATE` + `p.published_at >= :cutoff28d` + đếm `upvotes` (`post_id IS NOT NULL`), `comments` (`deleted_at IS NULL AND mod_state = 'NORMAL' AND is_removed_from_group = FALSE`), `bookmarks`. |
| `A13` `computeAndRankPostScores` | Điểm suy giảm `double` + thứ tự `(score DESC, publishedAt DESC, postId DESC)` | `TrendingCalculator.postScore(publishedAt, computedAt, u, c, b)` (`0.5^(t/7) × (1 + 2U + C + B)`), giữ bài `U=C=B=0`, sắp xếp theo `POST_RANK_COMPARATOR`. |
| `A14` `replacePostTrendingStatsAtomically` | Ghi đè DB nguyên tử + cập nhật cache 3 lượt sau commit | Trong `@Transactional` của `TrendingServiceImpl.recomputePostTrending()`: `postTrendingStatRepository.deleteAllInBatch()` → `flush()` → `saveAll(stats)`. Sau khi proxy commit xong và trả về `PostTrendingSnapshot`, `TrendingJob` mới gọi `snapshotCache.putPostSnapshot(snapshot)`. |
