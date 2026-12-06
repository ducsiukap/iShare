<!-- [Vietnamese Doc] -->

# M06 — Tìm kiếm nội dung học tập

Người tìm đi từ gợi ý hoặc đường dẫn Topic/Tag đến trang bài và tên liên quan. Server tính đúng một lượt cho mỗi thay đổi tiêu chí, giữ phiên phân trang, kiểm quyền lại khi tải thêm. [Phân tích và thiết kế](analysis-design.md) · [Chi tiết](detail.md).

## 5.1.2. Biểu đồ lớp

### Phía client

[![Lớp client tìm kiếm](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Phía server

[![Lớp server tìm kiếm](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5.1.3. Biểu đồ tuần tự

### Phía client

[![Tuần tự client tìm kiếm](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người tìm` → `SearchBox` — `focus(), onChange(q)`
2. `SearchBox` → `SearchHistory` — `recent()`
3. `SearchHistory` → `SearchBox` — `10 truy vấn gần nhất`
4. `SearchBox` → `DiscoveryApi` — `suggest(q)` · Nhánh `Draft có chữ sau debounce 300 ms`
5. `DiscoveryApi` → `SharedApi.apiFetch` — `apiFetch GET /search/suggest với q`
6. `SharedApi.apiFetch` → `Server` — `GET /api/v1/search/suggest?q`
7. `Server` → `SharedApi.apiFetch` — `200 EntityBuckets hoặc 429 SUGGEST_RATE_LIMITED`
8. `SharedApi.apiFetch` → `DiscoveryApi` — `buckets hoặc ApiError`
9. `DiscoveryApi` → `SearchBox` — `kết quả đúng request version`
10. `Người tìm` → `SearchBox` — `commit(q)` · Nhánh `Enter, Nút tìm hoặc chọn lịch sử`
11. `SearchBox` → `SearchPage` — `updateCriteria(q)`
12. `Người tìm` → `SearchPage` — `updateCriteria(filter, sort)` · Nhánh `Đổi filter/sort hoặc mở Topic/Tag`
13. `SearchPage` → `SearchPage` — `showSignInPrompt(), giữ tiêu chí` · Nhánh `Guest chọn Following hoặc Tìm kiếm thông minh`
14. `SearchPage` → `SearchPage` — `giữ trang và không gọi HTTP` · Nhánh `Q rỗng và không có bộ lọc`
15. `SearchPage` → `SearchHistory` — `remember(q)` · Nhánh `Có q`
16. `SearchHistory` → `SearchHistory` — `Đưa lên đầu, dedup, cắt còn 10, setItem`
17. `SearchPage` → `DiscoveryApi` — `submit(criteria)`
18. `DiscoveryApi` → `SharedApi.apiFetch` — `apiFetch GET /search với criteria`
19. `SharedApi.apiFetch` → `Server` — `GET /api/v1/search`
20. `Server` → `SharedApi.apiFetch` — `SearchResponse` · Nhánh `200`
21. `SharedApi.apiFetch` → `DiscoveryApi` — `decoded SearchResponse`
22. `DiscoveryApi` → `SearchPage` — `SearchResponse`
23. `SearchPage` → `SearchPage` — `replaceResult(result) nếu queryKey hiện hành`
24. `SearchPage` → `DiscoveryApi` — `next(cursor)` · Nhánh `200` → `Tới cuối và còn cursor`
25. `DiscoveryApi` → `SharedApi.apiFetch` — `apiFetch GET /search/posts với cursor`
26. `SharedApi.apiFetch` → `Server` — `GET /api/v1/search/posts?cursor`
27. `Server` → `SharedApi.apiFetch` — `PostPage` · Nhánh `200` → `Tới cuối và còn cursor` → `200`
28. `SharedApi.apiFetch` → `DiscoveryApi` — `decoded PostPage`
29. `DiscoveryApi` → `SearchPage` — `PostPage`
30. `SearchPage` → `SearchPage` — `appendPage(page), giữ điểm cuộn`
31. `Server` → `SharedApi.apiFetch` — `INVALID_CURSOR hoặc CURSOR_EXPIRED` · Nhánh `200` → `Tới cuối và còn cursor` → `400 hoặc 410`
32. `SharedApi.apiFetch` → `DiscoveryApi` — `ApiError`
33. `DiscoveryApi` → `SearchPage` — `ApiError`
34. `SearchPage` → `SearchPage` — `setPagingError(code), giữ trang cũ`
35. `SearchPage` → `SearchPage` — `showNarrowSearchHint(), không gọi HTTP` · Nhánh `200` → `Đã có 120 bài và người tìm tiếp tục cuộn`
36. `Server` → `SharedApi.apiFetch` — `problem+json` · Nhánh `429 hoặc 400`
37. `SharedApi.apiFetch` → `DiscoveryApi` — `ApiError`
38. `DiscoveryApi` → `SearchPage` — `ApiError`
39. `SearchPage` → `SearchPage` — `Hiện lỗi theo code`

<!-- sequence-steps:end -->

### Phía server

#### Gợi ý

[![Tuần tự server gợi ý](diagrams/server-suggest.svg)](diagrams/server-suggest.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `HTTP client` → `SearchController` — `GET /api/v1/search/suggest?q`
2. `SearchController` → `EntitySuggestServiceImpl` — `suggest(viewer, q, now)`
3. `EntitySuggestServiceImpl` → `DiscoveryLimits` — `consumeSuggest(viewer, now)`
4. `DiscoveryLimits` → `EntitySuggestServiceImpl` — `SUGGEST_RATE_LIMITED` · Nhánh `Vượt hạn mức gợi ý`
5. `EntitySuggestServiceImpl` → `SearchController` — `SUGGEST_RATE_LIMITED`
6. `SearchController` → `HTTP client` — `HTTP 429 problem+json`
7. `DiscoveryLimits` → `EntitySuggestServiceImpl` — `permitted`
8. `EntitySuggestServiceImpl` → `EntityNameRepository` — `findNames(viewer, normalize(q), 3)`
9. `EntityNameRepository` → `EntitySuggestServiceImpl` — `EntityHit list theo loại`
   - Ngữ cảnh: `SQL lọc ACTIVE và membership, map EntityHit(id, kind, label, href)`
10. `EntitySuggestServiceImpl` → `EntityBuckets` — `new EntityBuckets(users, tags, topics, groups)`
11. `EntityBuckets` → `EntitySuggestServiceImpl` — `EntityBuckets`
12. `EntitySuggestServiceImpl` → `SearchController` — `EntityBuckets`
13. `SearchController` → `HTTP client` — `HTTP 200 EntityBuckets`

<!-- sequence-steps:end -->

#### Gửi và đọc tiếp

[![Tuần tự server gửi và đọc tiếp](diagrams/server-search.svg)](diagrams/server-search.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `HTTP client` → `SearchController` — `GET /api/v1/search` · Nhánh `Gửi tiêu chí mới`
2. `SearchController` → `SearchCriteria` — `parse(query)`
3. `SearchCriteria` → `SearchController` — `SearchCriteria hoặc lỗi`
4. `SearchController` → `HTTP client` — `HTTP 400 INVALID_CRITERIA` · Nhánh `Gửi tiêu chí mới` → `Tiêu chí không hợp lệ`
5. `SearchController` → `SearchServiceImpl` — `submit(viewer, criteria, now)` · Nhánh `Gửi tiêu chí mới`
6. `SearchServiceImpl` → `DiscoveryLimits` — `consumeSubmit(viewer, now)`
7. `DiscoveryLimits` → `SearchServiceImpl` — `SEARCH_RATE_LIMITED` · Nhánh `Gửi tiêu chí mới` → `Vượt ngân sách`
8. `SearchServiceImpl` → `SearchController` — `SEARCH_RATE_LIMITED`
9. `SearchController` → `HTTP client` — `HTTP 429 problem+json`
10. `DiscoveryLimits` → `SearchServiceImpl` — `permitted` · Nhánh `Gửi tiêu chí mới`
11. `SearchServiceImpl` → `AiService` — `embed(q)` · Nhánh `Gửi tiêu chí mới` → `Thành viên có q và hai cờ AI bật`
12. `AiService` → `SearchServiceImpl` — `Embedding hoặc thất bại sau retry M13`
13. `SearchServiceImpl` → `SearchServiceImpl` — `chọn SEMANTIC, FULL_TEXT hoặc FILTER_ONLY` · Nhánh `Gửi tiêu chí mới`
14. `SearchServiceImpl` → `SearchReadRepository` — `selectCandidates(scope, mode, vector)`
15. `SearchReadRepository` → `SearchServiceImpl` — `SearchCandidate[]`
   - Ngữ cảnh: `SQL quyền và bộ lọc trước giới hạn, mapper tạo SearchCandidate từ từng dòng`
16. `SearchServiceImpl` → `SearchRanking` — `rank(candidates, criteria.sort)`
17. `SearchRanking` → `SearchRanking` — `tính điểm và new RankedPost(id, finalScore) theo ứng viên`
18. `SearchRanking` → `SearchServiceImpl` — `thứ tự RankedPost[]`
19. `SearchServiceImpl` → `EntitySuggestServiceImpl` — `searchNames(viewer, q, 3) khi có chữ`
20. `EntitySuggestServiceImpl` → `SearchServiceImpl` — `EntityBuckets từ projection tên và constructor`
21. `SearchServiceImpl` → `SearchCursorStore` — `create(viewer, orderedIds, expiresAt)`
22. `SearchCursorStore` → `SearchServiceImpl` — `SearchCursorState, offset 0`
23. `HTTP client` → `SearchController` — `GET /api/v1/search/posts?cursor` · Nhánh `Tải thêm`
24. `SearchController` → `SearchServiceImpl` — `next(viewer, cursor, now)`
25. `SearchServiceImpl` → `SearchCursorStore` — `load(viewer, cursor, now)`
26. `SearchCursorStore` → `SearchServiceImpl` — `INVALID_CURSOR hoặc CURSOR_EXPIRED` · Nhánh `Tải thêm` → `Sai chủ cursor hoặc đã hết hạn`
27. `SearchServiceImpl` → `SearchController` — `lỗi cursor`
28. `SearchController` → `HTTP client` — `HTTP 400 hoặc 410 problem+json`
29. `SearchCursorStore` → `SearchServiceImpl` — `SearchCursorState, offset hợp lệ` · Nhánh `Tải thêm`
30. `SearchServiceImpl` → `SearchServiceImpl` — `readSlice(viewer, state, offset)`
31. `SearchServiceImpl` → `SearchReadRepository` — `findVisibleCards(viewer, orderedIds)`
32. `SearchReadRepository` → `SearchServiceImpl` — `PostCardData[] quyền hiện hành`
33. `SearchServiceImpl` → `PostCardAssembler` — `toView(row)` · Nhánh `từng dòng được phép, tối đa 15`
34. `PostCardAssembler` → `PostSummary / PostPage / SearchResponse` — `new PostSummary(id, title, snippet, authorBanned)`
35. `PostSummary / PostPage / SearchResponse` → `PostCardAssembler` — `PostSummary`
36. `PostCardAssembler` → `SearchServiceImpl` — `PostSummary`
37. `SearchServiceImpl` → `SearchCursorStore` — `token(state, scannedOffset)` · Nhánh `Còn kết quả trong phiên`
38. `SearchCursorStore` → `SearchServiceImpl` — `nextCursor`
39. `SearchServiceImpl` → `PostSummary / PostPage / SearchResponse` — `new PostPage(items, nextCursor, limitReached)`
40. `PostSummary / PostPage / SearchResponse` → `SearchServiceImpl` — `PostPage`
41. `SearchServiceImpl` → `PostSummary / PostPage / SearchResponse` — `new SearchResponse(page, buckets, mode)` · Nhánh `Gửi tiêu chí mới`
42. `PostSummary / PostPage / SearchResponse` → `SearchServiceImpl` — `SearchResponse`
43. `SearchServiceImpl` → `SearchController` — `SearchResponse`
44. `SearchController` → `HTTP client` — `HTTP 200 SearchResponse`
45. `SearchServiceImpl` → `SearchController` — `PostPage` · Nhánh `Tải thêm`
46. `SearchController` → `HTTP client` — `HTTP 200 PostPage`

<!-- sequence-steps:end -->
