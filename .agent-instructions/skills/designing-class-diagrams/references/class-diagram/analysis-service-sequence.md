# AnalysisService — kịch bản 44 bước

Trích mục 5.1.3, trang in 35–36 của báo cáo thiết kế của Phạm Văn Đức. Hình 5.13 và kịch bản FE nằm trong [bản trích PDF](report-5.1.2-5.1.3.pdf).

1. Client gửi GET /api/analysis/products?productIds=.
2. ApiGateway forward request tới ProductAnalysisController.
3. ProductAnalysisController gọi hàm analyzeProducts() (controller).
4. Hàm analyzeProducts() (controller) gọi ProductAnalysisService để xử lý.
5. ProductAnalysisService gọi hàm analyzeProducts() (service).
6. Hàm analyzeProducts() (service) gọi ProductClient để lấy danh sách sản phẩm theo id.
7. ProductClient gọi hàm findByProductIds().
8. Hàm findByProductIds() gọi RestProductClient để xử lý.
9. RestProductClient gọi hàm findAllByProductIds() để yêu cầu dữ liệu Products từ ProductService.
10. Hàm findAllByProductIds() gửi GET /api/products?ids= tới ProductService.
11. ProductService trả kết quả về findAllByProductIds().
12. Hàm findAllByProductIds() gọi Product để đóng gói kết quả.
13. Product gọi constructor của nó.
14. Product trả kết quả về hàm findAllByProductIds().
15. Hàm findAllByProductIds() trả kết quả về findByProductIds().
16. Hàm findByProductIds() trả kết quả về hàm analyzeProducts() (service).
17. Hàm analyzeProducts() (service) gọi CategoryFeatureRepository để lấy danh sách CategoryFeature.
18. CategoryFeatureRepository gọi hàm findByCategoryId().
19. Hàm findByCategoryId() gọi CategoryFeature để đóng gói kết quả.
20. CategoryFeature gọi constructor của nó.
21. CategoryFeature trả kết quả về findByCategoryId().
22. Hàm findByCategoryId() trả kết quả về hàm analyzeProducts() (service).
23. Hàm analyzeProducts() (service) gọi ReviewSentimentRepository để lấy dữ liệu.
24. ReviewSentimentRepository gọi hàm findAllByProductIds().
25. Hàm findAllByProductIds() gọi ReviewSentiment để đóng gói kết quả.
26. ReviewSentiment gọi constructor của nó.
27. ReviewSentiment trả kết quả về findAllByProductIds().
28. Hàm findAllByProductIds() trả kết quả về analyzeProducts().
29. Hàm analyzeProducts() gọi FeatureDetectedSentimentRepository để xử lý.
30. FeatureDetectedSentimentRepository gọi hàm findAllByProductIds().
31. Hàm findAllByProductIds() gọi FeatureDetectedSentiment để xử lý.
32. FeatureDetectedSentiment gọi constructor của nó.
33. FeatureDetectedSentiment trả kết quả về findAllByProductIds().
34. Hàm findAllByProductIds() phản hồi về analyzeProducts().
35. Hàm analyzeProducts gọi FeatureAnalysis để đóng gói kết quả phân tích theo phản hồi trên thuộc tính.
36. FeatureAnalysis gọi constructor của nó.
37. FeatureAnalysis phản hồi về analyzeProducts().
38. Hàm analyzeProducts() gọi ProductAnalysis để đóng gói kết quả.
39. ProductAnalysis gọi constructor của nó.
40. ProductAnalysis phản hồi về analyzeProducts().
41. Hàm analyzeProducts() (service) phản hồi về analyzeProducts() (controller).
42. Hàm analyzeProducts() (controller) trả kết quả về ApiGateway.
43. ApiGateway phản hồi vềClient.
44. Client hiển thị kết quả so sánh cho User.
