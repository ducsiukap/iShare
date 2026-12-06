<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_topic-tag-trending-job — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. M14 — Tác vụ nền tính điểm Chủ đề & Tag thịnh hành (`M14_topic-tag-trending-job`)

- **Tác nhân và kích hoạt:** Bộ lập lịch máy chủ Spring `@Scheduled(fixedDelayString = "${ishare.trending.taxonomy-delay-ms:900000}")` (mặc định 15 phút tính sau khi lượt trước kết thúc, chạy đơn instance theo `DEC-135`; **không có phía Client, không có giao diện và không có HTTP endpoint**).
- **Phạm vi và quy tắc nghiệp vụ:** Định kỳ tính điểm nguyên trên cửa sổ trượt `7 × 24` giờ `[T - 7d, T]` (`score = newPosts + 2U + C + B`) cho mọi Chủ đề chưa bị xóa (`topics.deleted_at IS NULL`) và Tag đang hoạt động (`tags.status = 'ACTIVE'`) dựa trên mọi bài viết feed chính **bất kể ngày đăng bài** (`AUT-M05-001`, `RULE-M05-002`, `FR-M05-05`, `BR-M05-26/29/30/31`). Bài gắn nhiều Chủ đề/Tag đóng góp đủ điểm cho từng mục; upvote của tài khoản `DELETED` được giữ, bookmark đã xóa bị loại, lượt xem và upvote bình luận không tính.
- **Kết quả nghiệp vụ:** Chỉ các mục có `score > 0` được thay thế nguyên tử đồng thời xuống cả hai bảng `topic_trending_stats` và `tag_trending_stats` (không lưu cột `rank` theo `DB-M05 DD-M05-01`) trong một giao dịch `@Transactional`; sau khi commit, nạp đồng bộ cả hai bản chụp vào `TrendingSnapshotCache` (giữ tối đa 3 lượt gần nhất).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M05 v1.7](../../../../../../../docs/specs/fr/FR-M05.md) và [FR-M14 v1.1](../../../../../../../docs/specs/fr/FR-M14.md), kịch bản [SC-M05 v1.5 (Đang soạn)](../../../../../../../docs/specs/scenarios/M05/SC-M05.md), [Thiết kế chung M14-00](../M14_common/detail.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết thực thi (`detail.md`)](detail.md).

### 5.14.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các cấu trúc phụ trợ (`VisiblePostSql`, `TaxonomyActivityRow`, `TaxonomyTrendingBatch`, `TopicTrendingSnapshot`, `TagTrendingSnapshot`, `Clock` và enum) cùng câu lệnh SQL CTE 7 ngày được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md) và [`detail.md`](detail.md).

#### Phía client

Biến thể **không có phía Client** (không màn hình UI, không API client và không endpoint HTTP); điểm kích hoạt duy nhất là bộ lập lịch Spring `@Scheduled(fixedDelay = 900_000L)` ở tầng máy chủ (không dùng `@Async` hay Spring events theo `ARCH-001` §5.20).

#### Phía server

Phía Server (Spring Boot + `JdbcClient` + JPA theo `ARCH-001` v0.5, toàn bộ gồm cả hai entity/repository thống kê thuộc quyền sở hữu mã nguồn của module `vn.ishare.discovery` tầng 7 theo `ARCH-001` §9 #2 & Phụ lục A) được tổ chức thành **4 tầng**:

- **Tầng tác vụ nền (`Job`):**
  - `TrendingJob`: tiếp nhận lịch `@Scheduled(fixedDelay = 900_000L)` (`refreshTopicAndTagTrending()`), gọi `TrendingService.recomputeTopicAndTagTrending()` và chỉ nạp cả hai snapshot Chủ đề/Tag vào `TrendingSnapshotCache` **sau khi giao dịch DB đã commit**.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `TrendingService` / `TrendingServiceImpl`: mở một giao dịch `@Transactional` duy nhất cho cả hai bảng với cùng mốc cửa sổ `[windowStart = computedAt - 7 days, computedAt]`, gọi đọc hoạt động 7 ngày, tính điểm nguyên, lọc `score > 0`, sắp xếp và thay thế nguyên tử `topic_trending_stats` và `tag_trending_stats`.
  - `TrendingCalculator`: đóng gói công thức `taxonomyScore(newPosts, upvotes, comments, bookmarks)` và bộ so sánh `TAXONOMY_RANK_COMPARATOR` (`score DESC`, `newPostCount DESC`, tên tiếng Việt `ASC`, `entityId ASC`).
  - `TrendingSnapshotCache` *(đề xuất thiết kế)*: lưu đồng bộ tối đa 3 lượt gần nhất cho cả Chủ đề và Tag sau commit (`putTopicSnapshot`, `putTagSnapshot`).
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `TrendingReadRepository` (`JdbcClient`, `ARCH-001` §5.6): chạy truy vấn CTE cửa sổ trượt 7 ngày cho Chủ đề sống (`loadTopicWindowActivities`) và Tag `ACTIVE` (`loadTagWindowActivities`).
  - `TopicTrendingStatRepository` và `TagTrendingStatRepository` (`JpaRepository`): xóa lô cũ (`deleteAllInBatch`), `flush()` và ghi lô kết quả điểm dương (`saveAll`) trong cùng giao dịch.
- **Tầng thực thể (`Entities`):**
  - `TopicTrendingStat` và `TagTrendingStat` (không chứa cột `rank` theo `DD-M05-01`), cùng các thực thể tham chiếu chỉ đọc `Topic`, `Tag` và `Post`.

```mermaid
classDiagram
    direction TB

    namespace Job {
        class TrendingJob {
            -trendingService: TrendingService
            -snapshotCache: TrendingSnapshotCache
            +refreshTopicAndTagTrending() void
        }
    }

    namespace Service {
        class TrendingService {
            <<interface>>
            +recomputeTopicAndTagTrending() TaxonomyTrendingBatch
        }

        class TrendingServiceImpl {
            -readRepository: TrendingReadRepository
            -topicTrendingStatRepository: TopicTrendingStatRepository
            -tagTrendingStatRepository: TagTrendingStatRepository
            -calculator: TrendingCalculator
            +recomputeTopicAndTagTrending() TaxonomyTrendingBatch
        }

        class TrendingCalculator {
            +WINDOW_DAYS: long
            +taxonomyScore(newPosts: int, upvotes: int, comments: int, bookmarks: int) int
        }

        class TrendingSnapshotCache {
            +MAX_RETAINED_RUNS: int
            +putTopicSnapshot(snapshot: TopicTrendingSnapshot) void
            +putTagSnapshot(snapshot: TagTrendingSnapshot) void
        }
    }

    namespace Repository {
        class TrendingReadRepository {
            +loadTopicWindowActivities(windowStart: Instant, computedAt: Instant) List~TaxonomyActivityRow~
            +loadTagWindowActivities(windowStart: Instant, computedAt: Instant) List~TaxonomyActivityRow~
        }

        class TopicTrendingStatRepository {
            <<interface>>
            +deleteAllInBatch() void
            +flush() void
            +saveAll(entities: Iterable~TopicTrendingStat~) List~TopicTrendingStat~
        }

        class TagTrendingStatRepository {
            <<interface>>
            +deleteAllInBatch() void
            +flush() void
            +saveAll(entities: Iterable~TagTrendingStat~) List~TagTrendingStat~
        }
    }

    namespace Entities {
        class TopicTrendingStat {
            -topicId: Long
            -score: int
            -newPostCount: int
            -computedAt: Instant
            +of(topicId: long, score: int, newPostCount: int, computedAt: Instant)$ TopicTrendingStat
        }

        class TagTrendingStat {
            -tagId: Long
            -score: int
            -newPostCount: int
            -computedAt: Instant
            +of(tagId: long, score: int, newPostCount: int, computedAt: Instant)$ TagTrendingStat
        }

        class Topic {
            -id: Long
            -name: String
            -deletedAt: Instant
        }

        class Tag {
            -id: Long
            -name: String
            -status: TagStatus
        }

        class Post {
            -id: Long
            -publishedAt: Instant
            -publishState: PublishState
            -modState: ModState
            -removedFromGroup: boolean
        }
    }

    TrendingJob --> TrendingService : chạy tính lại đồng bộ trong giao dịch
    TrendingJob --> TrendingSnapshotCache : nạp 2 snapshot sau commit
    TrendingService <|.. TrendingServiceImpl
    TrendingServiceImpl --> TrendingReadRepository : tổng hợp hoạt động cửa sổ 7 ngày
    TrendingServiceImpl --> TrendingCalculator : tính điểm nguyên và xếp hạng
    TrendingServiceImpl --> TopicTrendingStatRepository : thay thế bảng Chủ đề thịnh hành
    TrendingServiceImpl --> TagTrendingStatRepository : thay thế bảng Tag thịnh hành
    TrendingServiceImpl ..> TopicTrendingStat : khởi tạo entity lưu trữ
    TrendingServiceImpl ..> TagTrendingStat : khởi tạo entity lưu trữ
    TrendingReadRepository ..> Topic : lọc deletedAt IS NULL
    TrendingReadRepository ..> Tag : lọc status là ACTIVE
    TrendingReadRepository ..> Post : lọc VisiblePostSql mọi tuổi bài
    TopicTrendingStatRepository ..> TopicTrendingStat : lưu trữ
    TagTrendingStatRepository ..> TagTrendingStat : lưu trữ
    Topic "1" -- "0..1" TopicTrendingStat : R-M05-15
    Tag "1" -- "0..1" TagTrendingStat : R-M05-16
```

[![Biểu đồ lớp phía server — M14 Tác vụ nền tính điểm Chủ đề và Tag thịnh hành](diagrams/M14-topic-tag-trending-job-report-server-classes.svg)](diagrams/M14-topic-tag-trending-job-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Cửa sổ trượt chính xác `7 × 24` giờ theo `TIMESTAMPTZ` (không làm tròn ngày lịch); bài xuất bản trước cửa sổ nhưng có tương tác mới trong 7 ngày vẫn đóng góp điểm (`FR-M05-05.04`); bài nhiều Chủ đề/Tag cộng đủ điểm cho từng mục (`FR-M05-05.06`); loại mục `score <= 0`, Topic đã xóa mềm và Tag `DISABLED`; không lưu cột `rank` xuống DB (`DD-M05-01`).
- **Đề xuất thiết kế đã ghi nhận:** Thay thế đồng thời cả `topic_trending_stats` và `tag_trending_stats` trong cùng một giao dịch `@Transactional` để hai bảng luôn đồng bộ mốc `computedAt`, chỉ cập nhật `TrendingSnapshotCache` sau commit và lệch nhẹ `initialDelay` so với job bài viết (`IMP-M14-TJ-03`).
- **Phụ thuộc triển khai & đồng bộ:** Bổ sung chỉ mục thời gian trên `upvotes(upvoted_at)`, `comments(published_at)`, `bookmarks(saved_at)`, `post_topics`, `post_tags` (`IMP-M14-TJ-01`); đồng bộ chủ sở hữu bảng `topic_trending_stats`/`tag_trending_stats` về `vn.ishare.discovery` trong `DB-CODE-MODULES` và tiêu đề `CD-M05` (`IMP-M14-TJ-02`).

### 5.14.3. Biểu đồ tuần tự

Biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.14.2` (không vẽ nhánh lỗi CSDL hay rollback). Kịch bản lỗi `DataAccessException` rollback đồng thời cả hai bảng thống kê và không làm bẩn cache cùng các ví dụ đối soát số liệu (`Bài A/B/C/D`, `Góc Chill`, bộ hòa điểm) được đặc tả chi tiết trong [`detail.md`](detail.md#3-sơ-đồ-tuần-tự-chi-tiết).

#### Phía client

Không có phía Client. Tác vụ được bộ lập lịch máy chủ Spring kích hoạt tự động mỗi 15 phút (`@Scheduled(fixedDelay = 900_000L)`), đáp ứng chu kỳ 15–30 phút (`BR-M05-30`) và độ trễ phản ánh tương tác mới chậm nhất 30 phút (`FR-M05-05.02`).

#### Phía server

Trình bày luồng chuẩn một chu kỳ tính điểm Chủ đề & Tag thịnh hành: `Spring Scheduler` kích hoạt `TrendingJob.refreshTopicAndTagTrending()`, `TrendingServiceImpl` mở giao dịch `@Transactional`, đọc tổng hợp cửa sổ 7 ngày của Chủ đề sống và Tag `ACTIVE` qua `TrendingReadRepository`, tính điểm nguyên và lọc `score > 0` qua `TrendingCalculator`, thay thế nguyên tử cả `topic_trending_stats` và `tag_trending_stats`, commit giao dịch rồi cập nhật đồng bộ hai snapshot vào `TrendingSnapshotCache` sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant Sch as Spring Scheduler
    participant J as TrendingJob
    participant S as TrendingServiceImpl
    participant RR as TrendingReadRepository
    participant Calc as TrendingCalculator
    participant TR as TopicTrendingStatRepository
    participant TGR as TagTrendingStatRepository
    participant SC as TrendingSnapshotCache

    Sch->>J: refreshTopicAndTagTrending() (@Scheduled fixedDelay=15m)
    J->>S: recomputeTopicAndTagTrending()
    Note over S: Mở @Transactional (READ COMMITTED), chốt windowStart = computedAt - 7 days và computedAt
    S->>RR: loadTopicWindowActivities(windowStart, computedAt)
    Note over RR: CTE visible_posts (VisiblePostSql, mọi tuổi bài) + hoạt động 7 ngày JOIN post_topics và topics sống
    RR-->>S: List(TaxonomyActivityRow) (Chủ đề)
    S->>RR: loadTagWindowActivities(windowStart, computedAt)
    Note over RR: CTE visible_posts + hoạt động 7 ngày JOIN post_tags và tags ACTIVE
    RR-->>S: List(TaxonomyActivityRow) (Tag)
    S->>Calc: taxonomyScore(newPosts, u, c, b) cho từng Chủ đề và Tag, lọc score > 0
    Calc-->>S: Hai danh sách điểm dương đã xếp (score DESC, newPostCount DESC, VI name ASC, id ASC)
    S->>TR: deleteAllInBatch(), flush() và saveAll(List(TopicTrendingStat))
    Note over TR: Thay thế topic_trending_stats trong giao dịch (không lưu cột rank)
    TR-->>S: List(TopicTrendingStat)
    S->>TGR: deleteAllInBatch(), flush() và saveAll(List(TagTrendingStat))
    Note over TGR: Thay thế tag_trending_stats và commit nguyên tử đồng thời cả hai bảng (MVCC)
    TGR-->>S: List(TagTrendingStat)
    S-->>J: TaxonomyTrendingBatch(topicSnapshot, tagSnapshot)
    Note over J,SC: Chỉ cập nhật bộ nhớ đệm SAU KHI giao dịch DB đã commit
    J->>SC: putTopicSnapshot(topicSnapshot)
    J->>SC: putTagSnapshot(tagSnapshot)
    SC-->>J: void (lưu đồng bộ và giữ tối đa 3 lượt gần nhất)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — M14 Tác vụ nền tính điểm Chủ đề và Tag thịnh hành](diagrams/M14-topic-tag-trending-job-report-server-sequence.svg)](diagrams/M14-topic-tag-trending-job-report-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt chu kỳ tính điểm Chủ đề & Tag:** `Spring Scheduler` gọi `TrendingJob.refreshTopicAndTagTrending()` theo lịch `@Scheduled(fixedDelay = 15m)` sau khi lượt trước kết thúc, bảo đảm phản ánh tương tác mới chậm nhất 30 phút (`FR-M05-05.02`).
2. **Mở giao dịch đồng bộ cho cả hai bảng thống kê:** `TrendingJob` gọi sang bean tách biệt `TrendingServiceImpl.recomputeTopicAndTagTrending()`, mở giao dịch `@Transactional(READ COMMITTED)` và chốt chung một cặp mốc cửa sổ trượt `7 × 24` giờ `[windowStart = computedAt - 7 days, computedAt]`.
3. **Đọc tổng hợp hoạt động 7 ngày theo Chủ đề:** `TrendingServiceImpl` gọi `TrendingReadRepository.loadTopicWindowActivities(windowStart, computedAt)` chạy truy vấn CTE qua `JdbcClient` áp `VisiblePostSql` trên mọi bài feed chính (bất kể ngày đăng), cộng đủ điểm cho từng Chủ đề chưa bị xóa mềm (`topics.deleted_at IS NULL`).
4. **Nhận tập dữ liệu hoạt động 7 ngày của Chủ đề:** `TrendingReadRepository` trả `List<TaxonomyActivityRow>` gồm số bài mới, upvote bài (kể cả user `DELETED`), bình luận/reply `NORMAL` và bookmark hiện có của từng Chủ đề.
5. **Đọc tổng hợp hoạt động 7 ngày theo Tag:** `TrendingServiceImpl` gọi `TrendingReadRepository.loadTagWindowActivities(windowStart, computedAt)` chạy cùng CTE cửa sổ trượt 7 ngày, ghép `post_tags` và lọc chặt `tags.status = 'ACTIVE'` để loại bỏ Tag vô hiệu hóa.
6. **Nhận tập dữ liệu hoạt động 7 ngày của Tag:** `TrendingReadRepository` trả `List<TaxonomyActivityRow>` cho toàn bộ Tag `ACTIVE` có hoạt động trong 7 ngày.
7. **Tính điểm nguyên, lọc điểm dương và sắp xếp xếp hạng:** `TrendingServiceImpl` gọi `TrendingCalculator.taxonomyScore(newPosts, u, c, b)` (`newPosts + 2U + C + B`), loại hoàn toàn mục có `score <= 0` (`FR-M05-05.14`) và sắp xếp theo `(score DESC, newPostCount DESC, tên tiếng Việt ASC, entityId ASC)`.
8. **Nhận hai danh sách xếp hạng chuẩn hóa:** `TrendingCalculator` trả về hai tập `TaxonomyRankEntry` điểm dương đã sắp thứ tự xác định tuyệt đối cho Chủ đề và Tag.
9. **Thay thế bảng `topic_trending_stats` trong giao dịch:** `TrendingServiceImpl` dựng `List<TopicTrendingStat>` (không chứa cột `rank` theo `DD-M05-01`) rồi gọi `TopicTrendingStatRepository.deleteAllInBatch()`, `flush()` và `saveAll(...)`.
10. **Xác nhận ghi lô Chủ đề thịnh hành:** `TopicTrendingStatRepository` hoàn tất ghi lô xuống `topic_trending_stats` trong giao dịch hiện hành (chưa commit để chờ đồng bộ với bảng Tag) và trả `List<TopicTrendingStat>` về cho `TrendingServiceImpl`.
11. **Thay thế bảng `tag_trending_stats` và commit nguyên tử cả hai bảng:** `TrendingServiceImpl` dựng `List<TagTrendingStat>` (không lưu `rank`) rồi gọi `TagTrendingStatRepository.deleteAllInBatch()`, `flush()` và `saveAll(...)`; khi kết thúc phương thức `@Transactional`, PostgreSQL commit nguyên tử cả hai bảng thống kê theo MVCC.
12. **Xác nhận ghi lô Tag và hoàn tất commit:** `TagTrendingStatRepository` trả `List<TagTrendingStat>` đã lưu về cho `TrendingServiceImpl`.
13. **Trả gói hai bản chụp bất biến sau commit về tác vụ nền:** `TrendingServiceImpl` trả `TaxonomyTrendingBatch(topicSnapshot, tagSnapshot)` về cho `TrendingJob` sau khi giao dịch DB đã commit thành công.
14. **Nạp bản chụp Chủ đề mới vào bộ nhớ đệm:** `TrendingJob` gọi `TrendingSnapshotCache.putTopicSnapshot(topicSnapshot)` để cập nhật bảng xếp hạng Chủ đề hiện hành sau commit.
15. **Nạp bản chụp Tag mới vào bộ nhớ đệm:** `TrendingJob` gọi tiếp `TrendingSnapshotCache.putTagSnapshot(tagSnapshot)` để cập nhật đồng bộ bảng xếp hạng Tag hiện hành.
16. **Hoàn tất cập nhật cache 3 kỳ:** `TrendingSnapshotCache` lưu cả hai bản chụp, giữ lại tối đa 3 lượt gần nhất cho các phiên cuộn đang mở (`GAP-SC-M14-002`) và trả `void` kết thúc lượt chạy.

<!-- sequence-steps:authored:end -->
