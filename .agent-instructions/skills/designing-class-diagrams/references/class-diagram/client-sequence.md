# Kịch bản phía client — 53 bước

Trích phần mô tả phía client ở mục 5.1.3, trang in 26–28 của [báo cáo thiết kế](report-5.1.2-5.1.3.pdf#page=8). Tên lớp, hàm và đường dẫn HTTP trong ví dụ thuộc hệ thống của báo cáo mẫu.

1. Ở giao diện chính, người dùng chọn chức năng thống kê.
2. Trang HomePage.tsx gọi StatisticConfiguration.tsx.
3. Trang StatisticConfiguration.tsx hiện lên cho người dùng.
4. Người dùng chọn chức năng so sánh sản phẩm.
5. Trang StatisticConfiguration.tsx gọi trang SelectCategory.tsx.
6. Trang SelectCategory.tsx gọi useEffect() để lấy danh sách Catalog.
7. useEffect() gọi catalog.api.ts xử lý.
8. catalog.api.ts gọi hàm getCatalogs().
9. Hàm getCatalogs() gửi GET /api/catalogs tới ApiGateway.
10. ApiGateway phản hồi về getCatalogs().
11. Hàm getCatalogs() gọi Catalog để đóng gói các Catalog.
12. Catalog gọi constructor của nó.
13. Catalog trả kết quả về catalog.api.ts.
14. catalog.api.ts trả kết quả về useEffect().
15. Trang SelectCategory.tsx hiển thị cho người dùng.
16. Người dùng nhập từ khóa tìm kiếm và click tìm.
17. Trang SelectCategory.tsx gọi hàm handleSearch().
18. Hàm handleSearch() gọi catalog.api.ts để xử lý.
19. catalog.api.ts gọi hàm searchCategories().
20. Hàm searchCategories() gửi request GET /api/categories&catalogId=&query= tới ApiGateway.
21. ApiGateway phản hồi về searchCategories().
22. Hàm searchCategories() gọi Category để đóng gói các Category.
23. Category gọi constructor của nó.
24. Category trả kết quả về catalog.api.ts.
25. catalog.api.ts trả kết quả về cho handleSearch().
26. Giao diện hiện danh sách các danh mục chi tiết.
27. Người dùng click vào 1 danh mục.
28. Trang SelectCategory.tsx gọi hàm handleSelectCategory().
29. Hàm handleSelectCategory() gọi trang SelectProduct.tsx.
30. Trang SelectProduct.tsx hiển thị ra cho người dùng.
31. Người dùng nhập tên sản phẩm và click tìm.
32. Trang SelectProduct.tsx gọi hàm handleSearch()
33. Hàm handleSearch() gọi product.api.ts để xử lý.
34. product.api.ts gọi hàm searchProducts().
35. Hàm searchProducts() gửi request GET /api/products?categoryId=&query=&page=&size= tới ApiGateway.
36. ApiGateway phản hồi về searchProducts().
37. Hàm searchProducts() gọi Product để đóng gói các Product.
38. Product gọi constructor của nó.
39. Product trả kết quả về product.api.ts.
40. product.api.ts trả kết quả về handleSearch().
41. Giao diện hiển thị danh sách sản phẩm.
42. Người dùng click vào 1 số sản phẩm và click So sánh.
43. Trang SelectProduct.tsx gọi trang ProductCompareResult.tsx.
44. Trang ProductCompareResult.tsx gọi hàm useEffect() để lấy dữ liệu.
45. Hàm useEffect() gọi analysis.api.ts để xử lý.
46. analysis.api.ts gọi hàm getProductsAnalysis() để lấy kết quả phân tích các sản phẩm được chọn.
47. Hàm getProductsAnalysis() gửi request GET /api/analysis/products?productIds= tới ApiGateway.
48. ApiGateway phản hồi về cho getProductsAnalysis().
49. Hàm getProductsAnalysis() gọi ProductAnalysis để đóng gói các ProductAnalysis.
50. ProductAnalysis gọi constructor của nó.
51. ProductAnalysis trả kết quả về analysis.api.ts.
52. analysis.api.ts trả kết quả về cho useEffect().
53. Trang ProductCompareResult.tsx hiển thị kết quả phân tích cho người dùng.
