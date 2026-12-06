<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_topic-tag-trending-job — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. Tác vụ nền tính điểm Chủ đề & Tag thịnh hành (`M14_topic-tag-trending-job`)

Biến thể triển khai tác vụ nền định kỳ tính điểm thịnh hành theo cửa sổ trượt `7 × 24` giờ (`[T - 7d, T]`) cho toàn bộ Chủ đề còn hoạt động (`topics.deleted_at IS NULL`) và Tag `ACTIVE` (`tags.status = 'ACTIVE'`) dựa trên các bài viết hiển thị trên feed chính bất kể ngày đăng bài (`FR-M05-05`, `BR-M05-29/30/31`). Bài gắn nhiều Chủ đề/Tag đóng góp đủ điểm cho từng mục; upvote của tài khoản `DELETED` vẫn được giữ còn bookmark đã xóa bị loại; chỉ các mục có `score > 0` được thay thế nguyên tử xuống `topic_trending_stats` và `tag_trending_stats` (không lưu cột `rank` theo `DB-M05 DD-M05-01`) trước khi cập nhật `TrendingSnapshotCache` (giữ 3 lượt gần nhất) sau commit.

- **Nguồn yêu cầu:** `FR-M05 v1.7` (Đã chốt — `FR-M05-05.01..14`, `BR-M05-26/29/30/31`), `FR-M14 v1.1` (Đã chốt — `FR-M14-02.06`, `BR-M14-24`), `SC-M05 v1.5` (Đang soạn — `AUT-M05-001`, `RULE-M05-002`).
- **Tài liệu kỹ thuật liên quan:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích và thiết kế tĩnh](analysis-design.md) · [Chi tiết thực thi](detail.md).

### 5.14.2. Sơ đồ lớp

Biến thể **không có phía Client** (không màn hình UI, không endpoint HTTP); điểm kích hoạt duy nhất là bộ lập lịch Spring `@Scheduled(fixedDelay = 900_000L)` (15 phút, đơn instance, không dùng `@Async` hay Spring events theo `ARCH-001` §5.20).

Ở phía **Server**, theo `ARCH-001` §5.16, §9 #2 và Phụ lục A, toàn bộ các lớp gồm cả hai entity/repository thống kê (`TopicTrendingStat`/`TopicTrendingStatRepository` và `TagTrendingStat`/`TagTrendingStatRepository`) thuộc quyền sở hữu mã nguồn của module `vn.ishare.discovery` (tầng 7). `TrendingJob` gọi `TrendingServiceImpl.recomputeTopicAndTagTrending()` (`@Transactional`), bên trong dùng `TrendingReadRepository` (`JdbcClient`, áp `VisiblePostSql` và gom hoạt động 7 ngày theo `post_topics` / `post_tags`), `TrendingCalculator` (tính `score = newPosts + 2U + C + B`, lọc `score > 0`, xếp `(score DESC, newPostCount DESC, VI name ASC, entityId ASC)`), và thay thế nguyên tử đồng thời cả hai bảng thống kê trước khi nạp hai snapshot mới vào `TrendingSnapshotCache` sau khi DB commit.

![Biểu đồ lớp Backend hợp nhất — M14 Tác vụ nền tính điểm Chủ đề và Tag thịnh hành](diagrams/server-classes.svg)

### 5.14.3. Sơ đồ tuần tự

#### Client

Không có phía Client. Tác vụ được bộ lập lịch máy chủ Spring kích hoạt tự động qua `@Scheduled(fixedDelayString = "${ishare.trending.taxonomy-delay-ms:900000}")` (15 phút sau khi lượt trước kết thúc, đáp ứng yêu cầu 15–30 phút của `BR-M05-30` và chậm nhất 30 phút phản ánh tương tác mới của `FR-M05-05.02`).

#### Server

Sơ đồ dưới đây cô đọng luồng tính điểm cửa sổ 7 ngày, thay thế nguyên tử hai bảng thống kê và hoàn tác khi lỗi DB từ [Chi tiết thực thi §3](detail.md#3-sơ-đồ-tuần-tự-chi-tiết); ví dụ đối soát số liệu (`Bài A/B/C/D`, `Góc Chill`, bộ hòa điểm) xem tại [Chi tiết thực thi §1–2](detail.md#11-truy-vết-quy-tắc-nền-và-ví-dụ-đối-soát-sc-m05-5-aut-m05-001).

```mermaid
sequenceDiagram
    autonumber
    participant Scheduler as Spring Scheduler (15m)
    participant Job as TrendingJob
    participant Svc as TrendingServiceImpl
    participant ReadRepo as TrendingReadRepository
    participant StatRepos as Topic & Tag StatRepos
    participant Cache as TrendingSnapshotCache

    Scheduler->>Job: refreshTopicAndTagTrending()
    Job->>Svc: recomputeTopicAndTagTrending() (@Transactional)
    Svc->>ReadRepo: loadTopicWindowActivities([T-7d, T]) và loadTagWindowActivities([T-7d, T])
    Note over ReadRepo: SQL JdbcClient áp VisiblePostSql (mọi tuổi bài), cộng đủ điểm cho mỗi Topic sống & Tag ACTIVE,<br/>giữ upvote user DELETED, loại bookmark đã xóa, view và upvote comment
    ReadRepo-->>Svc: Hoạt động 7 ngày của Topic và Tag

    Svc->>Svc: TrendingCalculator tính score nguyên, lọc score > 0, xếp (score DESC, newPostCount DESC, VI name ASC, id ASC)
    Svc->>StatRepos: deleteAllInBatch() + flush() + saveAll() cho cả topic_trending_stats và tag_trending_stats (không lưu rank)

    alt Commit giao dịch DB thành công
        StatRepos-->>Svc: Thay thế nguyên tử cả 2 bảng (MVCC)
        Svc-->>Job: TaxonomyTrendingBatch(topicSnapshot, tagSnapshot)
        Job->>Cache: putTopicSnapshot(topicSnapshot) & putTagSnapshot(tagSnapshot) (sau commit, giữ 3 lượt)
    else Lỗi CSDL (DataAccessException)
        StatRepos--xSvc: Rollback đồng thời cả 2 bảng (giữ nguyên dữ liệu kỳ trước)
        Svc--xJob: DataAccessException (không cập nhật cache, ghi log, chờ chu kỳ kế tiếp)
    end
```

![Sơ đồ tuần tự tóm tắt Server — M14 Tác vụ nền tính điểm Chủ đề và Tag thịnh hành](diagrams/report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Spring Scheduler (15m)` → `TrendingJob` — `refreshTopicAndTagTrending()`
2. `TrendingJob` → `TrendingServiceImpl` — `recomputeTopicAndTagTrending() (@Transactional)`
3. `TrendingServiceImpl` → `TrendingReadRepository` — `loadTopicWindowActivities([T-7d, T]) và loadTagWindowActivities([T-7d, T])`
4. `TrendingReadRepository` → `TrendingServiceImpl` — `Hoạt động 7 ngày của Topic và Tag`
   - Ngữ cảnh: `SQL JdbcClient áp VisiblePostSql (mọi tuổi bài), cộng đủ điểm cho mỗi Topic sống & Tag ACTIVE, / giữ upvote user DELETED, loại bookmark đã xóa, view và upvote comment`
5. `TrendingServiceImpl` → `TrendingServiceImpl` — `TrendingCalculator tính score nguyên, lọc score > 0, xếp (score DESC, newPostCount DESC, VI name ASC, id ASC)`
6. `TrendingServiceImpl` → `Topic & Tag StatRepos` — `deleteAllInBatch() + flush() + saveAll() cho cả topic_trending_stats và tag_trending_stats (không lưu rank)`
7. `Topic & Tag StatRepos` → `TrendingServiceImpl` — `Thay thế nguyên tử cả 2 bảng (MVCC)` · Nhánh `Commit giao dịch DB thành công`
8. `TrendingServiceImpl` → `TrendingJob` — `TaxonomyTrendingBatch(topicSnapshot, tagSnapshot)`
9. `TrendingJob` → `TrendingSnapshotCache` — `putTopicSnapshot(topicSnapshot) & putTagSnapshot(tagSnapshot) (sau commit, giữ 3 lượt)`
10. `Topic & Tag StatRepos` → `TrendingServiceImpl` — `Rollback đồng thời cả 2 bảng (giữ nguyên dữ liệu kỳ trước)` · Nhánh `Lỗi CSDL (DataAccessException)`
11. `TrendingServiceImpl` → `TrendingJob` — `DataAccessException (không cập nhật cache, ghi log, chờ chu kỳ kế tiếp)`

<!-- sequence-steps:end -->
