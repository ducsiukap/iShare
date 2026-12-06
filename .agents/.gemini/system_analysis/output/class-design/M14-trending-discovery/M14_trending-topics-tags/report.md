<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_trending-topics-tags — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. Xem Chủ đề & Tag thịnh hành (`M14_trending-topics-tags`)

Luồng cho phép mọi vai trò người xem (`Guest`, `User`, `Mod`, `Admin`) trong tab **Thịnh hành** (`SCR-M14-01`) chuyển sang mục con **Chủ đề** (`/?sub=topic`) hoặc **Tag** (`/?sub=tag`) để khám phá toàn bộ các Chủ đề còn hoạt động và Tag `ACTIVE` có điểm thịnh hành dương (`score > 0`), tối đa 20 mục mỗi lần tải theo đúng thứ tự xếp hạng của M05 (`score DESC`, `newPostCount DESC`, `name ASC`, `id ASC`), rồi bấm một dòng để chuyển sang màn hình duyệt lọc bài viết (`SCR-M06-02`). Khác với nhánh Bài viết thịnh hành, nhánh này không gọi `VisiblePostSql` hay `PostCardAssembler`, mà lọc trực tiếp trạng thái danh mục sống tại thời điểm đọc (`topics.deleted_at IS NULL`, `tags.status = 'ACTIVE'`) và tính dẫn xuất cột thứ hạng `rank` lúc đọc theo `DB-M05` §5.1 (`DD-M05-01`).

- **Nguồn yêu cầu:** `FR-M14 v1.1` (Đã chốt — `FR-M14-02.01/.02/.06/.07/.10/.11/.12`, `BR-M14-19/24`), `FR-M05 v1.7` (Đã chốt — `FR-M05-05.07/.09/.10/.14`, `BR-M05-26/31`), `US-M14` (Chờ duyệt — `UC-M14-020`, `UC-M14-002`, `UC-M14-004`), `SC-M14 v1.5` (Đang soạn — `SC-M14-002` M1–M4, E1–E7).
- **Tài liệu kỹ thuật liên quan:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích và thiết kế tĩnh](analysis-design.md) · [Chi tiết thực thi](detail.md).

### 5.14.2. Sơ đồ lớp

Ở phía **Client**, `HomeFeedPage` và `TrendingTabs` giữ nguyên `trendingSessionNonce` khi chuyển giữa các mục con `Bài viết / Chủ đề / Tag` để không làm mất kết quả đã ghim của mục con kia (`SC-M14-001 E3`). `TrendingTaxonomyList` dùng `useTrendingTopics` / `useTrendingTags` (TanStack Query cuộn vô hạn) gọi qua `discoveryApi` và `apiFetch`, render `<List ordered>` chứa các `<TrendingRow rank kind name href points />` dùng chung cho cả Chủ đề (`<Icon name="category" />`, `href="/search?topic={id}"`) và Tag (tiền tố `#`, `href="/search?tag={name}"`, theo `DD-UI-49`). Danh mục đầy đủ control và trạng thái ẩn nằm ở [Phân tích và thiết kế tĩnh §2.1–2.2](analysis-design.md#21-bố-cục-và-trạng-thái-màn-hình-scr-m14-01--mục-con-chủ-đề-và-tag).

![Biểu đồ lớp Client — SCR-M14-01 Tab Thịnh hành](../M14_common/diagrams/common-client-classes.svg)

Ở phía **Server**, yêu cầu `GET /api/v1/trending/topics?cursor=` và `GET /api/v1/trending/tags?cursor=` đi qua `RequestGateFilter` (`permitAll`, kiểm `MAINTENANCE_MODE` và `AccountGate` khi có JWT) vào `TrendingController` và `TrendingServiceImpl`. Service đọc bản chụp đã ghim từ `TrendingSnapshotCache` (lưu 3 lần tính gần nhất trong bộ nhớ, tự nạp từ `topic_trending_stats` / `tag_trending_stats` khi cold start), dùng `TrendingReadRepository` (`JdbcClient`, `ARCH-001` §5.6) kiểm tra lại danh mục sống (`topics.deleted_at IS NULL` / `tags.status = 'ACTIVE'`) và điều kiện `score > 0`, tính `rank` tuần tự không đồng hạng từ `lastDisplayedRank + 1` (`DD-M05-01`), rồi trả `CursorPage<TrendingTopicView | TrendingTagView>` với khóa hòa cuối `entityId ASC` (`GAP-SC-M14-002`).

![Biểu đồ lớp Backend hợp nhất — M14 Xem Chủ đề và Tag thịnh hành](diagrams/server-classes.svg)

### 5.14.3. Sơ đồ tuần tự

Hai sơ đồ dưới đây cô đọng các tương tác chính, nhánh lỗi và điều hướng từ [Chi tiết thực thi §3](detail.md#3-sơ-đồ-tuần-tự-chi-tiết); bảng ánh xạ trường và kịch bản lỗi đầy đủ xem tại [Chi tiết thực thi §2](detail.md#2-thực-thi-theo-thứ-tự-lời-gọi).

#### Client

```mermaid
sequenceDiagram
    autonumber
    actor Viewer as Người xem
    participant Page as HomeFeedPage & TrendingTabs
    participant TaxList as TrendingTaxonomyList
    participant Api as discoveryApi & apiFetch
    participant Server as Server (/api/v1/trending/{topics|tags})

    Viewer->>Page: Chọn mục con "Chủ đề" (?sub=topic) hoặc "Tag" (?sub=tag)
    Page->>TaxList: Mount danh sách (giữ nguyên sessionNonce của tab Thịnh hành)
    TaxList->>Api: getTrendingTopics(undefined) / getTrendingTags(undefined)
    Api->>Server: GET /api/v1/trending/{topics|tags} (optional Bearer, auto refresh khi 401)

    alt 200 OK
        Server-->>Api: 200 CursorPage (T01..T20 hoặc TG01..TG20, rank 1..20, nextCursor)
        Api-->>TaxList: Nạp trang 1 vào cache
        TaxList-->>Viewer: Hiển thị <List ordered> + 20 <TrendingRow> (DD-UI-49)
    else 200 OK rỗng hoặc lỗi mạng / 503 / 403
        Server-->>Api: Trang rỗng hoặc ProblemDetail / NETWORK_ERROR
        Api-->>TaxList: EmptyState trung tính, nút "Thử lại", hoặc AppGate chặn toàn cục
    end

    Viewer->>TaxList: Cuộn cuối danh sách (M3 / E1.3)
    TaxList->>Api: getTrendingTopics(nextCursor) / getTrendingTags(nextCursor)
    Api->>Server: GET /api/v1/trending/{topics|tags}?cursor=...

    alt 200 OK (còn T21..T23 hoặc TG21..TG23)
        Server-->>Api: 200 CursorPage (3 mục cuối, rank 21..23, nextCursor = null)
        Api-->>TaxList: Nối trang 2 và dừng tải thêm
        TaxList-->>Viewer: Hiển thị đủ 23 TrendingRow
    else 409 CONFLICT (snapshot quá 3 lượt tính)
        Server-->>Api: 409 ProblemDetail (code=CONFLICT)
        Api-->>TaxList: Giữ 20 mục cũ, hiện InlineAlert + nút "Tải danh sách mới"
    end

    opt Người xem bấm một dòng Chủ đề hoặc Tag
        Viewer->>TaxList: Click TrendingRow
        TaxList-->>Viewer: Điều hướng sang SCR-M06-02 (/search?topic={id} hoặc /search?tag={name})
    end
```

![Sơ đồ tuần tự tóm tắt Client — M14 Xem Chủ đề và Tag thịnh hành](diagrams/report-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem` → `HomeFeedPage & TrendingTabs` — `Chọn mục con "Chủ đề" (?sub=topic) hoặc "Tag" (?sub=tag)`
2. `HomeFeedPage & TrendingTabs` → `TrendingTaxonomyList` — `Mount danh sách (giữ nguyên sessionNonce của tab Thịnh hành)`
3. `TrendingTaxonomyList` → `discoveryApi & apiFetch` — `getTrendingTopics(undefined) / getTrendingTags(undefined)`
4. `discoveryApi & apiFetch` → `Server (/api/v1/trending/{topics|tags})` — `GET /api/v1/trending/{topics|tags} (optional Bearer, auto refresh khi 401)`
5. `Server (/api/v1/trending/{topics|tags})` → `discoveryApi & apiFetch` — `200 CursorPage (T01..T20 hoặc TG01..TG20, rank 1..20, nextCursor)` · Nhánh `200 OK`
6. `discoveryApi & apiFetch` → `TrendingTaxonomyList` — `Nạp trang 1 vào cache`
7. `TrendingTaxonomyList` → `Người xem` — `Hiển thị <List ordered> + 20 <TrendingRow> (DD-UI-49)`
8. `Server (/api/v1/trending/{topics|tags})` → `discoveryApi & apiFetch` — `Trang rỗng hoặc ProblemDetail / NETWORK_ERROR` · Nhánh `200 OK rỗng hoặc lỗi mạng / 503 / 403`
9. `discoveryApi & apiFetch` → `TrendingTaxonomyList` — `EmptyState trung tính, nút "Thử lại", hoặc AppGate chặn toàn cục`
10. `Người xem` → `TrendingTaxonomyList` — `Cuộn cuối danh sách (M3 / E1.3)`
11. `TrendingTaxonomyList` → `discoveryApi & apiFetch` — `getTrendingTopics(nextCursor) / getTrendingTags(nextCursor)`
12. `discoveryApi & apiFetch` → `Server (/api/v1/trending/{topics|tags})` — `GET /api/v1/trending/{topics|tags}?cursor=...`
13. `Server (/api/v1/trending/{topics|tags})` → `discoveryApi & apiFetch` — `200 CursorPage (3 mục cuối, rank 21..23, nextCursor = null)` · Nhánh `200 OK (còn T21..T23 hoặc TG21..TG23)`
14. `discoveryApi & apiFetch` → `TrendingTaxonomyList` — `Nối trang 2 và dừng tải thêm`
15. `TrendingTaxonomyList` → `Người xem` — `Hiển thị đủ 23 TrendingRow`
16. `Server (/api/v1/trending/{topics|tags})` → `discoveryApi & apiFetch` — `409 ProblemDetail (code=CONFLICT)` · Nhánh `409 CONFLICT (snapshot quá 3 lượt tính)`
17. `discoveryApi & apiFetch` → `TrendingTaxonomyList` — `Giữ 20 mục cũ, hiện InlineAlert + nút "Tải danh sách mới"`
18. `Người xem` → `TrendingTaxonomyList` — `Click TrendingRow` · Nhánh `Người xem bấm một dòng Chủ đề hoặc Tag`
19. `TrendingTaxonomyList` → `Người xem` — `Điều hướng sang SCR-M06-02 (/search?topic={id} hoặc /search?tag={name})`

<!-- sequence-steps:end -->

#### Server

```mermaid
sequenceDiagram
    autonumber
    participant Ctrl as TrendingController
    participant Svc as TrendingServiceImpl
    participant Cache as TrendingSnapshotCache
    participant Repo as TrendingReadRepository
    participant Handler as ApiExceptionHandler

    Note over Ctrl: Đã qua RequestGateFilter (cổng bảo trì & tài khoản, không kiểm cờ Group/Gamification)
    Ctrl->>Svc: topics(cursor) hoặc tags(cursor)

    alt cursor == null (trang đầu)
        Svc->>Cache: latestTopicSnapshot() / latestTagSnapshot() (cold start đọc DB)
        Cache-->>Svc: Snapshot hiện hành hoặc rỗng
        opt Chưa có dữ liệu điểm dương
            Svc-->>Ctrl: CursorPage.last([])
        end
    else cursor != null (cuộn tải tiếp)
        Svc->>Svc: Cursors.decodeTaxonomyTrending(cursor)
        alt Cursor hỏng định dạng
            Svc--xHandler: BusinessException(VALIDATION_FAILED)
            Handler-->>Ctrl: 400 ProblemDetail (VALIDATION_FAILED)
        else Cursor hợp lệ
            Svc->>Cache: findTopicSnapshot(computedAt) / findTagSnapshot(computedAt)
            alt Không còn trong 3 lượt gần nhất
                Svc--xHandler: BusinessException(CONFLICT)
                Handler-->>Ctrl: 409 ProblemDetail (CONFLICT)
            else Tìm thấy snapshot đã ghim
                Cache-->>Svc: Snapshot đã ghim
            end
        end
    end

    Svc->>Repo: findActiveTopicIds(candidateIds) / findActiveTagIds(candidateIds)
    Note over Repo: SQL JdbcClient lọc sống topics.deleted_at IS NULL hoặc tags.status = 'ACTIVE'
    Repo-->>Svc: Tập ID còn hoạt động

    Svc->>Svc: Giữ mục score > 0, cắt tối đa 20 mục, tính rank = baseRank + 1..N (DD-M05-01), mã hóa nextCursor
    Svc-->>Ctrl: CursorPage<TrendingTopicView | TrendingTagView>(items, nextCursor)
```

![Sơ đồ tuần tự tóm tắt Server — M14 Xem Chủ đề và Tag thịnh hành](diagrams/report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `TrendingController` → `TrendingServiceImpl` — `topics(cursor) hoặc tags(cursor)`
   - Ngữ cảnh: `Đã qua RequestGateFilter (cổng bảo trì & tài khoản, không kiểm cờ Group/Gamification)`
2. `TrendingServiceImpl` → `TrendingSnapshotCache` — `latestTopicSnapshot() / latestTagSnapshot() (cold start đọc DB)` · Nhánh `cursor == null (trang đầu)`
3. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Snapshot hiện hành hoặc rỗng`
4. `TrendingServiceImpl` → `TrendingController` — `CursorPage.last([])` · Nhánh `cursor == null (trang đầu)` → `Chưa có dữ liệu điểm dương`
5. `TrendingServiceImpl` → `TrendingServiceImpl` — `Cursors.decodeTaxonomyTrending(cursor)` · Nhánh `cursor != null (cuộn tải tiếp)`
6. `TrendingServiceImpl` → `ApiExceptionHandler` — `BusinessException(VALIDATION_FAILED)` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hỏng định dạng`
7. `ApiExceptionHandler` → `TrendingController` — `400 ProblemDetail (VALIDATION_FAILED)`
8. `TrendingServiceImpl` → `TrendingSnapshotCache` — `findTopicSnapshot(computedAt) / findTagSnapshot(computedAt)` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hợp lệ`
9. `TrendingServiceImpl` → `ApiExceptionHandler` — `BusinessException(CONFLICT)` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hợp lệ` → `Không còn trong 3 lượt gần nhất`
10. `ApiExceptionHandler` → `TrendingController` — `409 ProblemDetail (CONFLICT)`
11. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Snapshot đã ghim` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hợp lệ` → `Tìm thấy snapshot đã ghim`
12. `TrendingServiceImpl` → `TrendingReadRepository` — `findActiveTopicIds(candidateIds) / findActiveTagIds(candidateIds)`
13. `TrendingReadRepository` → `TrendingServiceImpl` — `Tập ID còn hoạt động`
   - Ngữ cảnh: `SQL JdbcClient lọc sống topics.deleted_at IS NULL hoặc tags.status = 'ACTIVE'`
14. `TrendingServiceImpl` → `TrendingServiceImpl` — `Giữ mục score > 0, cắt tối đa 20 mục, tính rank = baseRank + 1..N (DD-M05-01), mã hóa nextCursor`
15. `TrendingServiceImpl` → `TrendingController` — `CursorPage<TrendingTopicView | TrendingTagView>(items, nextCursor)`

<!-- sequence-steps:end -->
