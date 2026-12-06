<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_post-trending-job — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. Tác vụ nền tính điểm Bài viết thịnh hành (`M14_post-trending-job`)

Biến thể triển khai tác vụ nền định kỳ tính điểm thịnh hành cho toàn bộ bài viết hợp lệ trên feed chính có tuổi thực `≤ 28` ngày bằng công thức suy giảm hàm mũ bán rã 7 ngày `S = 0.5^(t/7) × (1 + 2U + C + B)` (`FR-M14-03`, `DEC-259`), thay thế nguyên tử bảng `post_trending_stats` và cập nhật bộ nhớ đệm 3 lượt tính gần nhất (`TrendingSnapshotCache`) sau khi giao dịch DB commit để lượt xem đang mở (`K0`) không bị xáo trộn khi có kết quả mới (`K1`).

- **Nguồn yêu cầu:** `FR-M14 v1.1` (Đã chốt — `FR-M14-03.01..15`, `BR-M14-04/05/10/11/12/13/14/15/22`, `DEC-259`), `US-M14` (Chờ duyệt — `AUT-M14-001`, `RULE-M14-003`), `SC-M14 v1.5` (Đang soạn — `AUT-M14-001`, `D-AGE`, `D-CURRENT`, `D-BATCH`, `D-SCORE-STATUS`, `D-FLAGS`).
- **Tài liệu kỹ thuật liên quan:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích và thiết kế tĩnh](analysis-design.md) · [Chi tiết thực thi](detail.md).

### 5.14.2. Sơ đồ lớp

Biến thể **không có phía Client** (không màn hình UI, không endpoint HTTP); điểm kích hoạt duy nhất là bộ lập lịch Spring `@Scheduled(fixedDelay = 900_000L)` (15 phút, đơn instance, không dùng `@Async` hay Spring events theo `ARCH-001` §5.20).

Ở phía **Server**, mọi lớp nằm trong module `vn.ishare.discovery` (tầng 7): `TrendingJob` điều phối nhịp chạy và gọi `TrendingServiceImpl.recomputePostTrending()` (mở `@Transactional`), bên trong dùng `TrendingReadRepository` (`JdbcClient`, SQL đọc xuyên module đã duyệt tại `ARCH-001` §5.6 kèm điều kiện `VisiblePostSql` và `published_at >= cutoff28d`), `TrendingCalculator` (tính `score` theo tuổi thực giữ phần lẻ, không ngưỡng tối thiểu, xếp `(score DESC, publishedAt DESC, postId DESC)`), và `PostTrendingStatRepository` (JPA ghi thay thế nguyên tử bảng `post_trending_stats` không lưu cột `age` theo `DB-M14 DD-M14-01`). Sau khi giao dịch DB commit, `TrendingJob` mới nạp `PostTrendingSnapshot` bất biến vào `TrendingSnapshotCache` (lưu tối đa 3 lượt gần nhất).

![Biểu đồ lớp Backend hợp nhất — M14 Tác vụ nền tính điểm Bài viết thịnh hành](diagrams/server-classes.svg)

### 5.14.3. Sơ đồ tuần tự

#### Client

Không có phía Client. Tác vụ được bộ lập lịch máy chủ Spring kích hoạt tự động qua `@Scheduled(fixedDelayString = "${ishare.trending.post-delay-ms:900000}")` (15 phút sau khi lượt trước kết thúc, đáp ứng yêu cầu 15–30 phút của `BR-M14-14` và chậm nhất 30 phút phản ánh tương tác mới của `FR-M14-03.15`).

#### Server

Sơ đồ dưới đây cô đọng luồng tính điểm, ghi nguyên tử và hoàn tác khi lỗi DB từ [Chi tiết thực thi §3](detail.md#3-sơ-đồ-tuần-tự-chi-tiết); bảng đối soát số liệu (`S0`, `S7`, `S14`, `S28`, `SF`, `TIE-A/B`, `D-CURRENT`) xem tại [Chi tiết thực thi §1–2](detail.md#11-truy-vết-quy-tắc-nền-và-bộ-dữ-liệu-đối-soát-sc-m14).

```mermaid
sequenceDiagram
    autonumber
    participant Scheduler as Spring Scheduler (15m)
    participant Job as TrendingJob
    participant Svc as TrendingServiceImpl
    participant ReadRepo as TrendingReadRepository
    participant StatRepo as PostTrendingStatRepository
    participant Cache as TrendingSnapshotCache

    Scheduler->>Job: refreshPostTrending()
    Job->>Svc: recomputePostTrending() (@Transactional)
    Svc->>ReadRepo: loadPostActivities(computedAt - 28 days)
    Note over ReadRepo: SQL JdbcClient áp VisiblePostSql + tuổi <= 28 ngày,<br/>đếm live U (post upvote), C (comment+reply NORMAL), B (bookmark)
    ReadRepo-->>Svc: List<PostActivityRow>

    Svc->>Svc: TrendingCalculator tính 0.5^(t/7) * (1 + 2U + C + B), xếp (score DESC, publishedAt DESC, postId DESC)
    Svc->>StatRepo: deleteAllInBatch() + flush() + saveAll(List<PostTrendingStat>)

    alt Commit giao dịch DB thành công
        StatRepo-->>Svc: Bảng post_trending_stats đã thay nguyên tử (MVCC)
        Svc-->>Job: PostTrendingSnapshot(K1, entries)
        Job->>Cache: putPostSnapshot(K1) (sau commit, giữ tối đa 3 lượt gần nhất)
    else Lỗi CSDL (DataAccessException)
        StatRepo--xSvc: Rollback toàn bộ giao dịch (giữ nguyên dữ liệu K0 trong DB)
        Svc--xJob: DataAccessException (không cập nhật cache, ghi log, chờ chu kỳ kế tiếp)
    end
```

![Sơ đồ tuần tự tóm tắt Server — M14 Tác vụ nền tính điểm Bài viết thịnh hành](diagrams/report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Spring Scheduler (15m)` → `TrendingJob` — `refreshPostTrending()`
2. `TrendingJob` → `TrendingServiceImpl` — `recomputePostTrending() (@Transactional)`
3. `TrendingServiceImpl` → `TrendingReadRepository` — `loadPostActivities(computedAt - 28 days)`
4. `TrendingReadRepository` → `TrendingServiceImpl` — `List<PostActivityRow>`
   - Ngữ cảnh: `SQL JdbcClient áp VisiblePostSql + tuổi <= 28 ngày, / đếm live U (post upvote), C (comment+reply NORMAL), B (bookmark)`
5. `TrendingServiceImpl` → `TrendingServiceImpl` — `TrendingCalculator tính 0.5^(t/7) * (1 + 2U + C + B), xếp (score DESC, publishedAt DESC, postId DESC)`
6. `TrendingServiceImpl` → `PostTrendingStatRepository` — `deleteAllInBatch() + flush() + saveAll(List<PostTrendingStat>)`
7. `PostTrendingStatRepository` → `TrendingServiceImpl` — `Bảng post_trending_stats đã thay nguyên tử (MVCC)` · Nhánh `Commit giao dịch DB thành công`
8. `TrendingServiceImpl` → `TrendingJob` — `PostTrendingSnapshot(K1, entries)`
9. `TrendingJob` → `TrendingSnapshotCache` — `putPostSnapshot(K1) (sau commit, giữ tối đa 3 lượt gần nhất)`
10. `PostTrendingStatRepository` → `TrendingServiceImpl` — `Rollback toàn bộ giao dịch (giữ nguyên dữ liệu K0 trong DB)` · Nhánh `Lỗi CSDL (DataAccessException)`
11. `TrendingServiceImpl` → `TrendingJob` — `DataAccessException (không cập nhật cache, ghi log, chờ chu kỳ kế tiếp)`

<!-- sequence-steps:end -->
