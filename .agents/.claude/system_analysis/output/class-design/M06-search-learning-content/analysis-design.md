<!-- [Vietnamese Doc] -->

# M06 — Phân tích và thiết kế tĩnh luồng tìm kiếm nội dung học tập

[Tài liệu triển khai](detail.md) · [Report](report.md)

## 1. Căn cứ và ranh giới

| Nguồn | Baseline áp dụng |
|---|---|
| [FR-M06](../../../../../../docs/specs/fr/FR-M06.md) | 1.5, đã chốt. Quyền, công thức, giới hạn tần suất, phân trang. |
| [US-M06](../../../../../../docs/specs/us/US-M06.md) | Chờ duyệt, skill 2.3. EP-SEARCH-AUX gắn với kết quả bài. |
| [SC-M06](../../../../../../docs/specs/scenarios/M06/SC-M06.md) | Đang soạn, 29/11/2026. SC-001 gợi ý, SC-002 gửi, SC-003 lọc, SC-004 từ Topic/Tag, SC-005/006 lịch sử. |
| [ARCH-001](../../architecture/ARCH-001-kien-truc-va-skeleton.md) | 0.4, chờ duyệt. §5.16 owner discovery, phần SearchPage và Discovery API định hình endpoint dự kiến. |
| [CD-M06](../../data-model/cd/CD-M06.md) · [DB-M06](../../data-model/db/DB-M06.md) | Thiết kế dữ liệu discovery, các điểm suy ra từ bài và điều kiện đọc theo quyền. |
| [Handoff](../../../../../../docs/specs/design/handoff/routes.md) | SCR-M06-01 (header), SCR-M06-02 (/search). Trang và HTTP controller theo thiết kế, skeleton hiện có cơ chế apiFetch và định tuyến. |

Hành trình từ ô tìm kiếm hoặc link Topic/Tag đến trang kết quả và tải hết phần được xem. Guest, User, Mod và Admin đi cùng lộ trình. Quyền Guest và AI fallback thay tập đầu vào và thuật toán cho cùng kết quả, dùng chung bộ lớp. Lượt gợi ý, thay lọc và đọc thêm nằm trong hành trình này.

## 2. Phân tích theo mẫu

| Bước actor và lớp biên | in | out | sub | Lý do dùng lớp |
|---|---|---|---|---|
| Đặt con trỏ, nhập từ khoá — SearchInputBoundary | q | history, gợi ý tên theo bốn nhóm | chọn lịch sử, chọn tên, xóa lịch sử, Enter | Header tái dùng ở trang thường và trang kết quả. |
| Gửi và nhận kết quả — SearchResultBoundary | criteria từ URL | bài, tên phụ, loading, hết lượt, trống | bấm tìm, mở bài hoặc tên phụ | Hai vùng dữ liệu nằm trên cùng trang cuộn. |
| Đổi lọc/sort hoặc mở từ Topic/Tag — SearchResultBoundary | topic, tag, time, following, sort | tập kết quả thay thế, nhắc đăng nhập | chọn giá trị, bỏ lọc | Một thao tác thay điều kiện đọc; cùng boundary. |
| Cuộn — SearchResultBoundary | vị trí cuộn | trang bài nối thêm, thông báo đạt giới hạn | tải trang tiếp theo | Giữ phiên kết quả đang đọc. |

| Thao tác suy ra | Input → output | Owner nghiệp vụ và lý do |
|---|---|---|
| Gợi ý tên | chuỗi đang gõ, viewer → bốn nhóm tên | Tập kết quả tên chứa dữ liệu nhiều chủ sở hữu nên discovery phối hợp. |
| Gửi/đổi lọc | criteria, viewer → kết quả bài, tên phụ, chế độ, trang tiếp | Lượt tìm chịu quota, quyền, chế độ và xếp hạng nên use case phối hợp. Post giữ thuộc tính bài, giá trị điểm là kết quả dẫn xuất. |
| Đọc thêm | cursor, viewer → bài còn được phép xem | Phiên tìm giữ thứ tự; use case kiểm lại quyền đọc. |
| Ghi và xóa lịch sử | q hoặc logout → state trình duyệt | Lịch sử thuộc thiết bị; trình duyệt sở hữu. |

```mermaid
classDiagram
    class SearchInputBoundary {
        q in
        history out
        nameSuggestions out
        submitSearch() sub
        clearHistory() sub
    }
    class SearchResultBoundary {
        criteria in
        posts out
        entities out
        updateFilters() sub
        loadMore() sub
    }
    class SearchJourney {
        suggest(q, viewer)
        search(criteria, viewer)
        next(cursor, viewer)
    }
    class SearchResult {
        posts
        entityBuckets
        nextCursor
    }
    class PostMatch {
        postId
        relevanceScore
        finalScore
        snippet
    }
    SearchInputBoundary ..> SearchJourney
    SearchResultBoundary ..> SearchJourney
    SearchJourney ..> SearchResult
    SearchResult "1" *-- "0..*" PostMatch
```

![Lớp phân tích tìm kiếm](diagrams/analysis-classes.svg)

## 3. Thiết kế tĩnh

| Biên → lớp cụ thể | Thuộc tính tường minh | Thuộc tính ẩn và vòng đời |
|---|---|---|
| SearchInputBoundary → SearchBox, SearchHistory | q:string, suggestions:EntityBuckets, recent:string[] | debounce timer và request version do SearchBox sở hữu, reset khi đổi draft/unmount; history lưu localStorage, tối đa 10 và xóa khi logout. |
| SearchResultBoundary → SearchPage, SearchFilters, PostCard | Criteria, PostSummary[], EntityBuckets, giới hạn và lỗi | queryKey từ URL và ngữ cảnh phiên, cursor từ response, reset danh sách khi key đổi, bỏ response stale. |
| Gợi ý và kết quả → DiscoveryApi, SharedApi | reply, ApiError | feature API khai báo kiểu response, shared apiFetch tạo URL và decode mà không giữ criteria. |

| Tầng / owner | Input → kết quả | Trách nhiệm |
|---|---|---|
| discovery.controller.SearchController | q hoặc SearchCriteria, principal/remote context → EntityBuckets hoặc SearchResponse, cursor → PostPage | Parse query, resolve viewer, ánh xạ HTTP. |
| discovery.service.impl.EntitySuggestServiceImpl | q, viewer, limit → EntityBuckets | Tách đường gợi ý tính quota khỏi đường đọc tên phụ. |
| discovery.service.impl.SearchServiceImpl | criteria/viewer/now → SearchResponse | Quota một lần, chọn thuật toán, đọc tập ứng viên, xếp hạng, tạo phiên phân trang. |
| discovery.service.SearchRanking | List<SearchCandidate>, Criteria → List<RankedPost> | Điểm tương tác, hệ số HEAVY và sort ổn định. |
| discovery.repository.SearchReadRepository | SearchScope, Mode, vector → SearchCandidate[]; viewer/orderedIds → PostCardData[] | Đọc SQL theo quyền, projection constructor, filter trước cap, đọc lại quyền khi cuộn. |
| discovery.repository.EntityNameRepository | viewer, normalized q, top → EntityHit[] | Tìm gần đúng/prefix, sort độ khớp, giới hạn theo loại. |
| discovery.repository.SearchCursorStore | viewer, ordered IDs, mode, expiry → opaque id | TTL và offset ổn định, lưu khóa truy vấn bằng digest và ID, tránh giữ chữ truy vấn. |
| ai.service.AiService | q → embedding hoặc lỗi | Quản lý hai lần thử theo M13. Không gọi lại khi cuộn. |

Chi tiết members, quan hệ, kiểu trả về và giao dịch đọc nằm trong [Chi tiết triển khai](detail.md).
