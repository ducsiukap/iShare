# Bản viết lại Chương 1 và Chương 2 (để review)

> **Ghi chú cho người review — không đưa phần này vào báo cáo.**
>
> - Giọng văn lấy theo Lời cảm ơn và đoạn "Nhóm em biết đến vấn đề này…" trong Lời mở đầu: xưng "nhóm em", câu ngắn, có ví dụ cụ thể, nói thẳng lý do chọn.
> - Đã bỏ các cụm hay gặp ở văn máy: "góp phần", "đóng vai trò trung tâm", "Nhìn chung", "nâng cao hiệu quả", "đa dạng", "linh hoạt", "tạo điều kiện thuận lợi".
> - Thêm ba mục lý thuyết mới trong Chương 1: 1.2 HTTP Client – Server, 1.3 Server-Sent Events, 1.4 Modular Monolith. Phần khảo sát và tính năng giữ nguyên nội dung, chỉ viết lại cho gọn.
> - Thêm mục 2.6 Kiến trúc hệ thống, lấy nội dung từ ARCH-001 (§3, §5.1–5.3, §5.19–5.20, §6.6, §6.9, §7.1–7.2). Năm hình 2.1–2.5 dùng các tệp `bao-cao-*.svg` đã vẽ trong `.agents/.claude/system_analysis/output/architecture/diagrams/`. Khi chuyển sang docx thì chèn ảnh từ thư mục đó.
> - Số trích dẫn được đánh lại theo thứ tự xuất hiện. Danh mục tài liệu tham khảo ở cuối file thay cho mục đang trống ở đoạn 1085 của docx.
> - **Cần mở lại để kiểm tra trước khi nộp** (mình không mở được trang gốc, chỉ thấy qua kết quả tìm kiếm):
>   - [1] Hoc24: trang danh hiệu theo mốc điểm GP. Bản cũ có ý này, mình giữ nguyên nhưng chưa thấy trang chính thức.
>   - [2]–[4] Stack Overflow: trang trợ giúp chặn truy cập tự động.
>   - [5] Quora: không tìm thấy bài trợ giúp riêng về Spaces, đang dẫn trang Help Center chung.
>   - [25] trang mô hình GPT-4o-mini.
> - Ngày truy cập ghi chung là 12/12/2026. Nếu nhóm mở lại vào ngày khác thì sửa theo.

---

# CHƯƠNG 1: CƠ SỞ LÝ THUYẾT

## 1.1. Khảo sát hệ thống

Trước khi phân tích yêu cầu, nhóm em tìm hiểu bốn nền tảng hỏi đáp đang được dùng nhiều: Hoc24, Stack Overflow, Quora và Brainly. Mỗi nền tảng có đối tượng người dùng khác nhau. Nhóm không định làm lại các nền tảng này mà muốn xem họ tổ chức câu hỏi, câu trả lời và việc quản lý nội dung ra sao, rồi lấy những điểm hợp với học sinh THPT.

### 1.1.1. Hoc24 [1]

Hoc24 là nền tảng học trực tuyến cho học sinh Việt Nam. Ở mục Hỏi đáp, học sinh đăng câu hỏi và nhận trả lời từ giáo viên hoặc các bạn khác. Ngoài hỏi đáp, trang còn có hướng dẫn học, lời giải bài tập và đề thi tham khảo.

Câu hỏi trên Hoc24 được xem theo lớp và môn. Chẳng hạn, một bạn lớp 11 chọn lớp của mình rồi chọn môn Toán là danh sách câu hỏi đã gọn đi nhiều. Mở một câu hỏi ra thì thấy đề bài và các câu trả lời ngay bên dưới. Người chưa đăng nhập vẫn đọc được, chỉ khi muốn đăng câu hỏi mới phải đăng nhập.

Hoc24 có điểm GP và các danh hiệu theo mốc điểm. Trang cũng tuyển cộng tác viên để trả lời bài tập, góp ý cho thành viên và duyệt bài trên diễn đàn. Nói cách khác, Hoc24 vừa có cách ghi nhận người trả lời tốt, vừa có một nhóm người lo việc quản lý bài đăng.

Điều nhóm em lấy từ Hoc24 là cách sắp xếp câu hỏi theo lớp, theo môn và để câu trả lời nằm ngay dưới câu hỏi. Diễn đàn của nhóm cũng xếp bài theo chủ đề, thẻ và khối lớp (nếu bài có ghi khối lớp), để học sinh khóa sau tìm lại được.

### 1.1.2. Stack Overflow [2]–[4]

Stack Overflow là nơi hỏi đáp về lập trình. Người hỏi mô tả vấn đề, chẳng hạn một lỗi gặp khi chạy chương trình, và ghi những cách mình đã thử. Các câu trả lời nằm ngay dưới câu hỏi nên người đọc sau có thể xem cả vấn đề ban đầu lẫn các cách giải.

Mỗi câu hỏi được gắn thẻ, thường là tên ngôn ngữ hoặc công cụ [2]. Ví dụ, khi cần tìm cách xử lý ngày tháng trong Python, người dùng có thể chỉ tìm trong các câu hỏi có thẻ Python. Một lỗi tương tự có thể gặp ở nhiều ngôn ngữ, nên thẻ giúp bỏ bớt những kết quả không liên quan.

Cộng đồng bình chọn cho câu hỏi và câu trả lời. Người hỏi có thể đánh dấu câu trả lời đã giúp mình giải quyết vấn đề [3]. Dấu này cho biết câu trả lời có tác dụng với người hỏi, còn số phiếu thì cho biết cộng đồng thấy nó tốt đến đâu. Câu hỏi và câu trả lời được bình chọn giúp người viết tăng điểm uy tín, ngoài ra còn có huy hiệu theo mốc tham gia [4].

Từ Stack Overflow, nhóm em lấy ý tưởng gắn thẻ để tìm lại nội dung và dùng bình chọn để ghi nhận đóng góp. Trên diễn đàn của nhóm, học sinh có thể đánh giá bài viết và bình luận hữu ích, người đóng góp được cộng điểm và nhận huy hiệu.

### 1.1.3. Quora [5]

Quora là nền tảng hỏi đáp chung, không giới hạn lĩnh vực. Khi gõ câu hỏi vào ô tìm kiếm, người dùng thấy ngay các câu hỏi gần giống đã có. Nếu chưa có thì đăng câu hỏi mới và nhận thông báo khi có người trả lời.

Quora phân loại câu hỏi theo chủ đề và cho người dùng theo dõi chủ đề. Khi đã theo dõi, câu hỏi và câu trả lời mới trong chủ đề đó sẽ hiện trên trang chủ của người dùng. Như vậy người đọc không phải gõ lại cùng một từ khóa mỗi ngày để xem có gì mới.

Quora còn có Spaces, là các không gian để mọi người cùng đăng bài, câu trả lời hoặc liên kết về một mối quan tâm chung. Người được cấp quyền đóng góp thì đăng thẳng vào không gian. Người khác có thể gửi bài để quản lý không gian xem trước rồi mới đăng.

Hai điều nhóm em lấy từ Quora là theo dõi chủ đề và trao đổi theo nhóm. Trên diễn đàn, học sinh theo dõi chủ đề để thấy bài mới, và tham gia nhóm học tập để trao đổi với những bạn có cùng mối quan tâm.

### 1.1.4. Brainly [6], [7]

Brainly bắt đầu từ mô hình hỏi đáp cộng đồng về bài tập. Học sinh đặt câu hỏi và tham khảo lời giải các thành viên khác chia sẻ. Hiện nay Brainly có thêm công cụ học bằng AI và phần luyện tập trước kỳ kiểm tra, nhưng nhóm em chỉ khảo sát phần hỏi đáp vì đó là phần gần với đề tài.

Trang hỏi đáp có ô tìm câu trả lời và danh mục theo môn như Toán, Lịch sử, Sinh học, Vật lý. Học sinh nhập câu hỏi để xem lời giải đã có. Nếu chưa có thì đăng câu hỏi để cộng đồng giúp. Một lời giải đã đăng vì thế có thể giúp nhiều bạn khác gặp bài tương tự sau này.

Hướng dẫn của Brainly đề nghị người hỏi ghi đủ dữ kiện, chọn đúng môn và kiểm tra xem câu hỏi đã có trên trang chưa [6]. Câu hỏi khó thì nên tách thành từng phần nhỏ. Brainly cũng yêu cầu nội dung phải liên quan đến việc học [7].

Từ Brainly, nhóm em thấy việc giữ lại câu hỏi cùng lời giải để người sau tra cứu là rất có ích. Đây cũng chính là điều giáo viên mà nhóm trao đổi mong muốn: những gì học sinh đã hỏi và đã giải không bị mất đi sau khi cuộc trao đổi kết thúc.

### 1.1.5. Tổng hợp từ khảo sát

| Nền tảng | Điểm nhóm em tham khảo | Áp dụng trong diễn đàn |
|---|---|---|
| Hoc24 | Xếp câu hỏi theo lớp, môn; câu trả lời nằm dưới câu hỏi | Xếp bài theo chủ đề, thẻ và khối lớp |
| Stack Overflow | Gắn thẻ; bình chọn; điểm uy tín và huy hiệu | Thẻ từ khóa; đánh giá bài viết, bình luận; điểm đóng góp và huy hiệu |
| Quora | Theo dõi chủ đề; Spaces | Theo dõi chủ đề; nhóm học tập |
| Brainly | Giữ câu hỏi cùng lời giải để tra cứu lại | Tìm kiếm theo từ khóa và theo ngữ nghĩa |

Cả bốn nền tảng đều có cách để người dùng báo cáo nội dung xấu và có người duyệt. Tuy vậy, người dùng của diễn đàn nhóm em phần lớn chưa đủ 18 tuổi, nên phần kiểm duyệt phải chặt hơn và được thiết kế ngay từ đầu, như đã nói ở Lời mở đầu.

## 1.2. Kiến trúc Client – Server và giao thức HTTP

### 1.2.1. Mô hình Client – Server

Trong mô hình Client – Server, một bên gửi yêu cầu (client) và một bên nhận yêu cầu, xử lý rồi trả kết quả (server). Fielding coi tách client và server là ràng buộc đầu tiên khi xây dựng kiến trúc của Web. Lý do là khi tách riêng phần giao diện khỏi phần lưu trữ và xử lý dữ liệu, mỗi bên có thể phát triển riêng mà không làm ảnh hưởng bên kia [8].

Với diễn đàn của nhóm em, client là ứng dụng React chạy trong trình duyệt của học sinh. Server là ứng dụng Spring Boot, kết nối với cơ sở dữ liệu PostgreSQL. Ví dụ khi học sinh bấm "Đăng bài", trình duyệt gửi nội dung bài lên server. Server kiểm tra quyền, lưu bài và trả kết quả về. Trình duyệt chỉ lo hiển thị, mọi quy tắc nghiệp vụ như ai được đăng, bài có cần kiểm duyệt không đều nằm ở server.

Tách như vậy có một cái lợi rõ ràng cho nhóm: phần giao diện và phần server được làm song song. Hai bên chỉ cần thống nhất với nhau về các API, tức là đường dẫn nào, gửi dữ liệu gì và nhận về gì.

### 1.2.2. Giao thức HTTP

Client và server nói chuyện với nhau qua HTTP (Hypertext Transfer Protocol). Mỗi lần trao đổi gồm một yêu cầu (request) từ client và một phản hồi (response) từ server [9], [10].

Một yêu cầu HTTP có các phần chính:

- **Phương thức** cho biết client muốn làm gì. RFC 9110 định nghĩa các phương thức như GET để lấy dữ liệu, POST để gửi dữ liệu mới, PUT để thay thế, DELETE để xóa [9]. Trong diễn đàn, lấy danh sách bài viết dùng GET, gửi bình luận dùng POST.
- **Đường dẫn** chỉ ra tài nguyên cần thao tác, chẳng hạn `/api/v1/posts/123` là bài viết có mã 123.
- **Header** mang thông tin đi kèm như kiểu dữ liệu gửi lên hoặc thông tin đăng nhập.
- **Nội dung** (body) chứa dữ liệu gửi lên. Diễn đàn của nhóm dùng định dạng JSON.

Phản hồi có **mã trạng thái** để client biết kết quả. Mã 2xx là thành công, 4xx là lỗi phía client, 5xx là lỗi phía server [9]. Ví dụ, khi học sinh xem một bài đã bị ẩn, server trả mã 404 và giao diện hiện thông báo "Bài viết không tồn tại".

### 1.2.3. Tính phi trạng thái

HTTP là giao thức phi trạng thái (stateless): server không nhớ gì về các yêu cầu trước đó của client [10]. Theo Fielding, mỗi yêu cầu phải tự mang đủ thông tin để server hiểu nó mà không cần dựa vào yêu cầu trước [8].

Nhưng diễn đàn cần biết ai đang đăng nhập. Cách làm thường gặp là client gửi kèm thông tin xác thực (cookie hoặc token) trong mỗi yêu cầu, server đọc nó để biết người gửi là ai [10]. Như vậy giao thức vẫn phi trạng thái nhưng ứng dụng vẫn có phiên đăng nhập. Diễn đàn của nhóm em dùng token JWT gửi trong header `Authorization` (mục 2.6.2).

Fielding cũng nói phi trạng thái là một sự đánh đổi [8]. Mỗi yêu cầu phải gửi lặp lại một số thông tin, đổi lại server dễ xử lý hơn vì không phải giữ trạng thái của từng người dùng.

### 1.2.4. Hạn chế: server không tự gửi dữ liệu cho client

Trong HTTP, chỉ client được bắt đầu cuộc trao đổi. Server chỉ trả lời khi được hỏi [10]. Điều này đủ cho phần lớn chức năng của diễn đàn, nhưng có vài chỗ không đủ.

Ví dụ, bạn A đang mở trang tin nhắn thì bạn B gửi tin cho A. Server đã nhận và lưu tin của B, nhưng không có cách nào "đẩy" tin này xuống trình duyệt của A, vì A không hỏi. Cách đơn giản nhất là cứ vài giây trình duyệt của A lại hỏi server "có tin mới không" (polling). Cách này gửi rất nhiều yêu cầu thừa, và tin mới vẫn đến chậm vài giây. Vì vậy nhóm em dùng thêm Server-Sent Events, trình bày ở mục 1.3.

## 1.3. Server-Sent Events (SSE)

### 1.3.1. Khái niệm

Server-Sent Events là một chuẩn trong HTML Living Standard của WHATWG [11]. Nó cho phép server gửi dữ liệu xuống trình duyệt qua một kết nối HTTP được giữ mở. Trình duyệt mở kết nối một lần bằng đối tượng `EventSource`, sau đó server gửi sự kiện bất cứ lúc nào có dữ liệu mới [12].

Điểm quan trọng là SSE chỉ đi một chiều, từ server xuống client. Khi client muốn gửi gì lên server, ví dụ gửi tin nhắn, client vẫn dùng yêu cầu HTTP bình thường.

### 1.3.2. Cách hoạt động

1. Trình duyệt tạo `EventSource` với một đường dẫn, ví dụ `/api/v1/stream`. Trình duyệt gửi một yêu cầu GET tới đường dẫn đó.
2. Server trả về với kiểu nội dung `text/event-stream` và không đóng kết nối [12].
3. Mỗi khi có dữ liệu, server ghi một khối văn bản xuống kết nối. Mỗi khối là một sự kiện và kết thúc bằng một dòng trống [11], [12]. Ví dụ một sự kiện báo tin nhắn mới:

   ```text
   event: message.created
   id: 1042
   data: {"conversationId": 7, "messageId": 1042}

   ```

4. Ở trình duyệt, đoạn mã đã đăng ký cho loại sự kiện `message.created` được gọi và giao diện hiện tin nhắn mới.

Trong một sự kiện, trường `event` là tên loại sự kiện, `data` là nội dung, `id` là mã sự kiện. Ngoài ra còn trường `retry` để báo trình duyệt chờ bao lâu thì kết nối lại khi mất kết nối [12].

### 1.3.3. Tự kết nối lại

Nếu kết nối bị đứt, chẳng hạn mạng chập chờn hoặc server khởi động lại, trình duyệt tự kết nối lại mà không cần viết thêm mã [11]. Khi kết nối lại, trình duyệt gửi kèm header `Last-Event-ID` chứa mã của sự kiện cuối cùng đã nhận [11], [12]. Server có thể dựa vào đó để gửi bù những sự kiện bị lỡ. Nếu server không muốn client kết nối lại nữa thì trả mã 204 No Content [11].

### 1.3.4. So sánh với các cách khác

| Cách làm | Chiều dữ liệu | Ưu điểm | Nhược điểm |
|---|---|---|---|
| Polling (hỏi định kỳ) | Client hỏi, server trả | Dễ làm, chỉ cần HTTP | Nhiều yêu cầu thừa, tin đến chậm |
| Server-Sent Events | Server → client | Dùng HTTP bình thường, trình duyệt tự kết nối lại | Chỉ một chiều, chỉ gửi văn bản |
| WebSocket | Hai chiều | Hợp với ứng dụng cần gửi liên tục cả hai chiều như game, gọi video | Là giao thức riêng, phải tự lo kết nối lại |

Nhóm em chọn SSE vì ở diễn đàn, chiều cần "đẩy" chỉ là từ server xuống: tin nhắn mới, thông báo mới, kết quả kiểm duyệt bài. Còn chiều từ học sinh lên (gửi tin nhắn, đăng bài) đã có API HTTP sẵn. Dùng WebSocket thì phải làm thêm một giao thức nữa cho những việc HTTP đã làm được.

SSE cũng có hạn chế nhóm phải lưu ý. Khi chạy trên HTTP/1.1, trình duyệt chỉ mở tối đa 6 kết nối cùng lúc tới một tên miền. Nếu học sinh mở nhiều tab thì mỗi tab giữ một kết nối SSE và có thể chiếm hết số kết nối này [12]. Trên HTTP/2 thì số luồng đồng thời được thỏa thuận giữa hai bên, mặc định là 100 [12].

### 1.3.5. SSE trong Spring

Spring MVC có lớp `SseEmitter` để tạo luồng SSE. Controller chỉ cần trả về một `SseEmitter`, sau đó các phần khác của ứng dụng gọi `send()` để gửi sự kiện xuống client [13]. Spring dựa trên cơ chế xử lý bất đồng bộ của Servlet, nên luồng xử lý yêu cầu được giải phóng trong khi kết nối vẫn mở [13].

Trong diễn đàn, mỗi tab trình duyệt mở một luồng tới `GET /api/v1/stream`. Server giữ danh sách các luồng đang mở theo từng người dùng. Khi có tin nhắn hay thông báo mới, server tìm các luồng của người nhận và gửi sự kiện xuống.

Có hai điểm nhóm em làm khác cách dùng SSE cơ bản. Thứ nhất, luồng SSE cũng phải gửi kèm token trong header `Authorization`, mà `EventSource` không cho đặt header. Vì vậy giao diện đọc luồng bằng `fetch` và tự lo việc kết nối lại. Thứ hai, nhóm không dùng `Last-Event-ID` để gửi bù sự kiện bị lỡ. Khi kết nối lại, giao diện tải lại dữ liệu đang xem từ API, vì dữ liệu chuẩn luôn nằm trong cơ sở dữ liệu.

Vì danh sách này nằm trong bộ nhớ của server, cách làm hiện tại chỉ chạy đúng khi hệ thống có một server. Nếu sau này chạy nhiều server, người gửi và người nhận có thể nằm trên hai server khác nhau, khi đó phải thêm một kênh trung gian để chuyển sự kiện giữa các server. Với quy mô của đồ án, nhóm em chấp nhận giới hạn này.

## 1.4. Kiến trúc Modular Monolith

### 1.4.1. Monolith và Microservices

Khi xây dựng phần server, có hai hướng hay được nhắc tới:

- **Monolith** (khối nguyên): toàn bộ chức năng nằm trong một ứng dụng, chạy như một tiến trình và triển khai một lần.
- **Microservices** (vi dịch vụ): mỗi nhóm chức năng là một dịch vụ riêng, chạy riêng, có cơ sở dữ liệu riêng và gọi nhau qua mạng.

Microservices cho phép mở rộng và triển khai từng phần riêng. Đổi lại, phải lo thêm rất nhiều việc: giám sát nhiều dịch vụ, dữ liệu giữa các dịch vụ không cập nhật cùng lúc, triển khai tự động… Fowler gọi phần chi phí thêm này là "microservice premium" và cho rằng nó dễ đẩy các dự án vào khó khăn nếu hệ thống chưa đủ phức tạp để cần [15]. Ông khuyên nên bắt đầu bằng một monolith, khi ranh giới giữa các phần đã rõ rồi mới tách ra nếu cần [14].

Nhưng monolith cũng có vấn đề của nó. Nếu không có quy tắc, mã của các chức năng gọi lẫn nhau tùy ý. Lâu dần sửa một chỗ thì hỏng chỗ khác, và không ai còn biết phần nào phụ thuộc phần nào.

### 1.4.2. Modular Monolith là gì

Modular Monolith là cách đứng giữa hai hướng trên. Hệ thống vẫn là một ứng dụng, triển khai một lần, nhưng bên trong được chia thành các module có ranh giới rõ ràng. Mỗi module chỉ cho module khác dùng một số lớp nó công bố ra ngoài, phần còn lại giữ kín bên trong [16], [17].

Shopify là một ví dụ thực tế. Thay vì tách ứng dụng Rails rất lớn của họ thành microservices, họ giữ toàn bộ mã trong một codebase nhưng chia thành các component và bắt buộc các component tôn trọng ranh giới của nhau [16]. Họ còn dùng công cụ phân tích để phát hiện chỗ nào một component gọi sai vào bên trong component khác [16].

Theo Grzybek, khác biệt chính giữa Modular Monolith và Microservices nằm ở cách triển khai và cách các module giao tiếp. Các module trong monolith gọi nhau trực tiếp trong bộ nhớ, không cần qua mạng hay hàng đợi tin nhắn [18].

### 1.4.3. Các nguyên tắc chính

Từ các tài liệu trên, nhóm em rút ra mấy nguyên tắc khi chia module:

1. **Chia theo nghiệp vụ, không chia theo lớp kỹ thuật.** Thay vì một thư mục chứa toàn bộ controller, một thư mục chứa toàn bộ repository, mỗi module (tài khoản, bài viết, bình luận…) chứa đủ controller, service, repository và entity của riêng nó. Shopify cũng phải sắp xếp lại mã từ cách chia theo controller, model sang cách chia theo nghiệp vụ [16].
2. **Mỗi module có phần công khai và phần nội bộ.** Module khác chỉ được gọi qua phần công khai, ví dụ một interface service. Spring Modulith gọi đây là API của module [17].
3. **Không có vòng phụ thuộc giữa các module.** Nếu A dùng B thì B không được dùng lại A. Spring Modulith kiểm tra điều này khi chạy test [17].
4. **Quy tắc phải được kiểm tra tự động.** Chỉ ghi quy tắc vào tài liệu thì sớm muộn sẽ có người vi phạm. Cần có test để bản build thất bại khi có module gọi sai.

### 1.4.4. Áp dụng trong đồ án

Server của diễn đàn được chia thành 11 module nghiệp vụ, mỗi module ứng với một nhóm chức năng. Vài ví dụ: `user` lo tài khoản, đăng nhập và hồ sơ; `post` lo bài viết, bình luận, bình chọn và tệp đính kèm; `chat` lo tin nhắn; `discovery` lo bảng tin và tìm kiếm; `administration` lo báo cáo vi phạm, cảnh cáo, khóa tài khoản và khiếu nại. Ngoài ra có phần `common` chứa những thứ dùng chung như xử lý lỗi, phân trang, SSE, và gói `workflow` cho những thao tác phải đi qua nhiều module.

Ví dụ: khi người kiểm duyệt khóa một tài khoản vi phạm, thao tác này động tới module `administration` (ghi biện pháp xử lý) và module `user` (đổi trạng thái tài khoản), sau đó gửi thông báo cho người bị khóa. Gói `workflow` gọi lần lượt từng module qua service công khai của chúng. Không module nào được đọc hay sửa thẳng dữ liệu bên trong module khác.

Nhóm em dùng ArchUnit [19] để viết test kiểm tra các quy tắc này. Chẳng hạn, repository của module nào chỉ được truy vấn bảng của module đó. Nếu một thành viên trong nhóm vô tình cho module `chat` đọc thẳng bảng tài khoản của module `user` thì test sẽ báo lỗi ngay khi build.

Nhóm chọn Modular Monolith vì mấy lý do:

- Nhóm ít người, thời gian làm đồ án có hạn. Lo thêm việc triển khai và giám sát nhiều dịch vụ là không cần thiết.
- Các nghiệp vụ như khóa tài khoản cần cập nhật dữ liệu ở nhiều module cùng lúc. Trong một ứng dụng với một cơ sở dữ liệu thì làm được trong một giao dịch, không phải xử lý trường hợp một dịch vụ thành công còn dịch vụ kia thất bại.
- Ranh giới module đã rõ. Nếu sau này cần tách một phần ra thành dịch vụ riêng, chẳng hạn phần tìm kiếm, thì việc tách sẽ dễ hơn so với một monolith không chia module.

## 1.5. Tính năng chính

Từ khảo sát ở mục 1.1 và yêu cầu nhóm thu thập được, diễn đàn có các nhóm chức năng sau.

### 1.5.1. Tài khoản và hồ sơ người dùng

Người dùng đăng ký, đăng nhập bằng email hoặc tài khoản Google. Hệ thống có xác thực email, đổi mật khẩu, khôi phục mật khẩu và đăng xuất. Người dùng có thể tự vô hiệu hóa tài khoản và kích hoạt lại trong thời hạn quy định.

Mỗi người có một trang hồ sơ, sửa được tên hiển thị, tên định danh, ảnh đại diện, phần giới thiệu và lớp/khối đang học. Trang hồ sơ hiện các bài đã đăng, điểm đóng góp, huy hiệu và số người theo dõi. Người dùng cũng xem lại được danh sách bài đã lưu và bài mình đã xóa.

### 1.5.2. Đăng và quản lý bài viết

Đây là chức năng chính của diễn đàn. Học sinh soạn bài có định dạng văn bản, công thức toán, đoạn mã, bảng và liên kết. Bài có thể đính kèm ảnh, tài liệu hoặc tạo bình chọn. Khi đăng, học sinh chọn chủ đề, gắn thẻ và ghi lớp/khối nếu có.

Bài có thể lưu nháp, sửa, xem lịch sử sửa, ẩn hoặc xóa. Bài đã xóa khôi phục được trong thời hạn quy định. Trước khi hiện công khai, bài được kiểm tra để chặn nội dung không phù hợp. Bài nào có dấu hiệu vi phạm thì chuyển cho người kiểm duyệt xem.

### 1.5.3. Bình luận và thảo luận

Học sinh bình luận dưới bài hoặc trả lời bình luận của người khác. Thảo luận có hai cấp: bình luận và trả lời bình luận. Bình luận hỗ trợ định dạng cơ bản, công thức toán, đoạn mã, liên kết và trích dẫn. Người dùng nhắc tên được thành viên khác và bình chọn cho bình luận hữu ích.

Người viết sửa hoặc xóa được bình luận của mình. Bình luận sắp xếp theo số lượt tương tác hoặc theo thời gian. Bình luận xấu có thể bị báo cáo và được người kiểm duyệt xử lý.

### 1.5.4. Chủ đề và thẻ

Chủ đề là các lĩnh vực kiến thức do quản trị viên tạo sẵn, ví dụ Toán, Vật lý, Định hướng nghề nghiệp. Thẻ là từ khóa mô tả chi tiết hơn nội dung bài, ví dụ "đạo hàm" hay "ôn thi khối A". Khi đăng bài, học sinh có thể nhờ AI gợi ý chủ đề.

Quản trị viên quản lý danh sách chủ đề và có thể tắt các thẻ không phù hợp. Chủ đề và thẻ được xếp theo mức độ phổ biến để học sinh biết đang có những gì được quan tâm.

### 1.5.5. Tìm kiếm

Học sinh tìm được bài viết, chủ đề, thẻ, thành viên và nhóm. Với bài viết có hai cách tìm. Tìm theo ngữ nghĩa dùng AI để tìm bài có ý giống câu hỏi dù cách viết khác. Tìm toàn văn theo từ khóa thì gõ không dấu vẫn ra kết quả có dấu. Cách thứ hai dùng khi người dùng chưa đăng nhập hoặc khi dịch vụ AI không chạy.

Kết quả lọc được theo chủ đề, thẻ, khoảng thời gian và sắp xếp theo độ liên quan hoặc lượt tương tác. Khi gõ từ khóa, hệ thống gợi ý luôn. Kết quả chỉ gồm những gì người dùng được phép xem.

### 1.5.6. Bảng tin

Bảng tin có bốn mục: thịnh hành, đang theo dõi, bài trong nhóm và mới nhất. Bài thịnh hành được tính từ lượt bình chọn, bình luận, lượt lưu và thời gian đăng. Mục đang theo dõi hiện bài của những người và chủ đề mà học sinh theo dõi.

Bảng tin tải thêm bài khi cuộn xuống. Ở một số mục, giao diện định kỳ hỏi server xem có bài mới chưa. Nếu có thì hiện dòng báo để học sinh bấm tải lại. Bài nào học sinh không có quyền xem thì không hiện.

### 1.5.7. Kiểm duyệt

Người dùng báo cáo được bài viết, bình luận, tài khoản hoặc nhóm có dấu hiệu vi phạm, kèm lý do và bằng chứng. Báo cáo được đưa vào hàng chờ để người kiểm duyệt xem. AI hỗ trợ phát hiện nội dung xấu trước, giúp người kiểm duyệt bớt phải đọc thủ công.

Người kiểm duyệt có thể ẩn nội dung, cảnh cáo hoặc khóa tài khoản tùy mức độ. Khóa tài khoản do người có thẩm quyền quyết định, không để AI tự làm. Mọi thao tác kiểm duyệt đều được ghi lại để tra cứu và để giải quyết khiếu nại.

### 1.5.8. Nhắn tin

Người dùng đã đăng nhập nhắn tin riêng với một người hoặc tạo nhóm trò chuyện nhiều người. Hệ thống có danh sách cuộc trò chuyện, lịch sử tin nhắn, thu hồi tin trong thời gian cho phép và trạng thái đã xem. Trong nhóm trò chuyện, người tạo mời thêm thành viên và quản lý nhóm theo quyền của mình. Tin nhắn mới hiện ngay nhờ SSE như đã nói ở mục 1.3.

### 1.5.9. Nhóm học tập

Học sinh tạo, tìm và tham gia nhóm theo môn học, chủ đề hoặc sở thích. Nhóm có thể công khai hoặc riêng tư. Thành viên đăng bài, hỏi và chia sẻ tài liệu trong nhóm. Người quản lý nhóm sửa thông tin nhóm, duyệt yêu cầu tham gia, phân quyền thành viên và kiểm duyệt bài trong nhóm.

## 1.6. Tính năng nổi bật

Ngoài các chức năng diễn đàn thông thường, nhóm em dùng AI ở ba chỗ.

**Gợi ý chủ đề và tóm tắt bài.** Khi soạn bài, học sinh bấm nút để AI đọc nội dung và gợi ý tối đa ba chủ đề trong danh sách có sẵn. Học sinh vẫn là người chọn cuối cùng. Với bài dài từ 300 từ trở lên, người dùng đã đăng nhập có thể nhờ AI tóm tắt để biết bài nói gì trước khi đọc kỹ.

**Tìm kiếm theo ngữ nghĩa.** Học sinh thường không biết từ khóa chính xác. Chẳng hạn một bạn gõ "cách nhớ công thức lượng giác cho nhanh" trong khi bài hay nhất lại có tiêu đề "Mẹo ghi nhớ bảng giá trị sin cos". Tìm theo từ khóa sẽ khó ra bài này. Hệ thống chuyển cả câu hỏi và bài viết thành vector, rồi so độ gần nhau về ý nghĩa để tìm. Kết quả còn được xếp theo lượt tương tác. Khi AI không chạy hoặc người dùng chưa đăng nhập thì vẫn tìm theo từ khóa được.

**Kiểm duyệt có AI hỗ trợ.** AI chấm điểm nguy cơ vi phạm của bài viết trước khi công khai và của bình luận trong những trường hợp cần kiểm tra. Theo điểm số và quy tắc, nội dung được đăng, bị từ chối hoặc chuyển cho người kiểm duyệt. Học sinh vẫn báo cáo được những gì AI bỏ sót. Các quyết định nặng như khóa tài khoản luôn do người quyết định. Mọi quyết định đều được ghi nhật ký và người bị xử lý có thể khiếu nại. Nếu khiếu nại được chấp nhận, hệ thống khôi phục nội dung, trạng thái tài khoản hoặc điểm đóng góp.

Nhóm em không để AI quyết định một mình ở chỗ nào. AI chỉ gợi ý hoặc sàng lọc trước, việc chọn chủ đề vẫn do người viết bài và việc xử lý vi phạm nặng vẫn do người kiểm duyệt.

## 1.7. Kết chương

Chương 1 đã trình bày khảo sát bốn nền tảng hỏi đáp và những điểm nhóm em tham khảo từ mỗi nền tảng. Chương cũng giới thiệu ba nội dung lý thuyết làm nền cho thiết kế: mô hình Client – Server với giao thức HTTP, Server-Sent Events để server gửi tin mới xuống trình duyệt, và Modular Monolith để chia phần server thành các module có ranh giới rõ. Cuối chương là các nhóm chức năng chính và ba tính năng có dùng AI. Chương 2 sẽ trình bày các công nghệ cụ thể nhóm em dùng để làm hệ thống.

---

# CHƯƠNG 2: NỀN TẢNG KỸ THUẬT – CÔNG NGHỆ

## 2.1. Spring Boot [20]

### 2.1.1. Giới thiệu chung

Spring Boot là framework mã nguồn mở viết bằng Java, thuộc hệ sinh thái Spring. Spring Boot dựa trên Spring Framework và thêm các phần giúp khởi tạo ứng dụng nhanh hơn: tự cấu hình, gom sẵn thư viện, có máy chủ web nhúng [20]. Với Spring Framework thuần, lập trình viên phải tự khai báo nhiều cấu hình. Với Spring Boot, chỉ cần thêm thư viện là phần lớn cấu hình đã có giá trị mặc định hợp lý.

Nhóm em dùng Spring Boot để làm phần server của diễn đàn. Toàn bộ nghiệp vụ như tài khoản, bài viết, bình luận, tìm kiếm, kiểm duyệt đều nằm ở đây. Server kết nối với PostgreSQL, gọi tới Cloudinary và OpenAI, và cung cấp API cho giao diện React.

### 2.1.2. Các tính năng sử dụng trong đồ án

**Tự cấu hình và các starter.** Spring Boot đọc các thư viện có trong dự án rồi tự tạo những thành phần cần thiết [20]. Ví dụ, khi thêm `spring-boot-starter-data-jpa` và khai báo địa chỉ cơ sở dữ liệu, Spring Boot tự tạo kết nối và quản lý giao dịch. Mỗi starter gom sẵn một nhóm thư viện thường đi cùng nhau: làm web, truy cập dữ liệu, gửi email.

**Xây dựng REST API.** Spring MVC cho phép viết API bằng các annotation như `@RestController`, `@GetMapping`, `@PostMapping` [20]. Mỗi phương thức trong controller ứng với một đường dẫn. Dữ liệu trả về được chuyển sang JSON. Ví dụ, phương thức gắn `@GetMapping("/api/v1/posts/{id}")` sẽ xử lý yêu cầu xem chi tiết một bài viết.

**IoC và DI.** Spring quản lý việc tạo đối tượng và đưa các đối tượng cần thiết vào cho nhau (tiêm phụ thuộc) [20]. Một service chỉ cần khai báo nó cần repository nào, Spring sẽ tự đưa vào. Nhờ vậy mỗi lớp chỉ phụ thuộc vào interface. Khi viết test có thể thay bằng đối tượng giả, và các module chỉ gọi nhau qua interface công khai như đã nói ở mục 1.4.

**Giao dịch.** Annotation `@Transactional` hoặc `TransactionTemplate` cho phép gom nhiều thao tác ghi vào một giao dịch. Ví dụ khi người kiểm duyệt cảnh cáo một tài khoản, hệ thống ghi biện pháp xử lý, cập nhật số lần cảnh cáo và ghi nhật ký. Nếu một bước lỗi thì cả ba bước đều được hoàn tác, không có chuyện ghi được nửa chừng.

**Server-Sent Events.** Như mục 1.3.5, Spring MVC có `SseEmitter` để mở luồng SSE [13]. Nhóm dùng nó cho đường dẫn `/api/v1/stream`.

**Gửi email.** Spring Boot có starter cho Spring Mail để gửi email qua SMTP. Hệ thống dùng nó để gửi email xác thực tài khoản, khôi phục mật khẩu và các thông báo bảo mật.

**Cấu hình theo môi trường.** Cấu hình đặt trong tệp `application.yml` hoặc biến môi trường, không viết cứng trong mã [20]. Các khóa bí mật như API key của OpenAI, Cloudinary chỉ nằm trong biến môi trường trên máy chạy. Ứng dụng có máy chủ web nhúng nên chạy được bằng một lệnh, không cần cài máy chủ ứng dụng riêng.

## 2.2. ReactJS [21]

### 2.2.1. Giới thiệu chung

React là thư viện JavaScript mã nguồn mở do Meta (trước là Facebook) phát triển, dùng để làm giao diện người dùng [21]. Giao diện trong React được chia thành các component. Mỗi component là một hàm nhận dữ liệu vào và trả về phần giao diện tương ứng [21].

React làm giao diện theo hướng khai báo. Lập trình viên không trực tiếp sửa từng phần tử HTML khi dữ liệu đổi. Thay vào đó, chỉ cần mô tả giao diện trông thế nào ứng với từng trạng thái, còn React tự tính toán phần nào cần cập nhật [21]. Mã giao diện được viết bằng JSX, một cú pháp gần giống HTML nhưng đặt được trong JavaScript.

Nhóm em dùng React cùng Vite [22] để làm giao diện dạng Single Page Application (SPA). Trình duyệt tải ứng dụng một lần. Sau đó khi chuyển trang hay gửi bình luận, chỉ phần dữ liệu thay đổi được tải về, không phải tải lại cả trang.

### 2.2.2. Các tính năng sử dụng trong đồ án

**Component tái sử dụng.** Một thẻ bài viết (tiêu đề, tác giả, số bình luận, số bình chọn) xuất hiện ở bảng tin, kết quả tìm kiếm, trang hồ sơ và trang nhóm. Nhóm em viết nó một lần thành component và dùng lại ở cả bốn chỗ. Component nhận dữ liệu qua props [21]. Khi cần sửa cách hiện bài viết thì chỉ sửa một chỗ.

**Trạng thái và Hooks.** `useState` lưu trạng thái trong component, ví dụ nội dung ô nhập bình luận hay hộp thoại đang mở hay đóng. `useEffect` dùng để đồng bộ component với bên ngoài [21], ví dụ mở kết nối SSE khi vào trang tin nhắn và đóng khi rời trang. Khi trạng thái đổi, React tự vẽ lại phần giao diện liên quan.

**Gọi API.** Giao diện gửi yêu cầu HTTP tới API của Spring Boot để lấy và gửi dữ liệu. Nhóm em dùng thêm thư viện TanStack Query [23] để lưu tạm dữ liệu đã tải, tự tải lại khi cần và quản lý trạng thái đang tải hoặc bị lỗi. Ví dụ khi học sinh quay lại bảng tin, danh sách bài đã tải trước đó hiện ngay, đồng thời thư viện tải bản mới ở phía sau.

**Nhận sự kiện từ server.** Giao diện mở một luồng tới `/api/v1/stream` để nhận tin nhắn mới và thông báo mới. Luồng được đọc bằng `fetch` để gửi kèm token (mục 2.6.2). Khi có sự kiện, giao diện cập nhật danh sách tin nhắn hoặc số thông báo chưa đọc mà người dùng không phải tải lại trang.

**Vite.** Vite là công cụ build và máy chủ phát triển. Khi sửa mã, Vite chỉ cập nhật phần vừa sửa trên trình duyệt (Hot Module Replacement), không phải tải lại toàn trang [22]. Khi build bản chạy thật, Vite gom mã thành các tệp tĩnh để đặt lên máy chủ web.

## 2.3. PostgreSQL [24]

### 2.3.1. Giới thiệu chung

PostgreSQL là hệ quản trị cơ sở dữ liệu quan hệ mã nguồn mở [24]. Dữ liệu lưu trong các bảng, các bảng liên kết với nhau bằng khóa chính và khóa ngoại, truy vấn bằng SQL. PostgreSQL hỗ trợ giao dịch ACID và có nhiều kiểu dữ liệu ngoài các kiểu cơ bản, như JSONB, mảng, UUID [24].

PostgreSQL cho phép cài thêm phần mở rộng (extension). Đây là lý do chính nhóm em chọn nó. Với các phần mở rộng pgvector, pg_trgm và unaccent, cả tìm kiếm theo ngữ nghĩa lẫn tìm kiếm tiếng Việt không dấu đều làm được ngay trong PostgreSQL. Nhóm không phải dùng thêm một hệ thống tìm kiếm hay một cơ sở dữ liệu vector riêng.

### 2.3.2. Các tính năng sử dụng trong đồ án

**Bảng, khóa và ràng buộc.** Các ràng buộc `PRIMARY KEY`, `FOREIGN KEY`, `UNIQUE`, `NOT NULL`, `CHECK` giúp chặn dữ liệu sai ngay ở cơ sở dữ liệu [24]. Ví dụ, ràng buộc `UNIQUE` trên cặp (người dùng, bài viết) ở bảng bình chọn đảm bảo mỗi người chỉ bình chọn một bài một lần, kể cả khi người dùng bấm hai lần liên tiếp.

**Giao dịch và MVCC.** PostgreSQL dùng MVCC (Multi-Version Concurrency Control). Mỗi giao dịch thấy một ảnh chụp dữ liệu riêng, nên việc đọc không chặn việc ghi và ngược lại [25]. Khi cần chặn hai người sửa cùng một dòng, có thể khóa dòng bằng `SELECT … FOR UPDATE` [25]. Ví dụ: hai người kiểm duyệt cùng mở một vụ báo cáo và cùng bấm xử lý. Hệ thống khóa dòng của vụ đó nên chỉ một người xử lý được, người kia nhận thông báo vụ đã có người xử lý.

**Chỉ mục.** PostgreSQL có nhiều loại chỉ mục như B-tree, GIN, GiST [24]. B-tree dùng cho các cột hay lọc và sắp xếp như thời gian đăng bài. GIN dùng cho tìm kiếm toàn văn và tìm gần đúng.

**Tìm kiếm toàn văn.** Văn bản được chuyển thành kiểu `tsvector`, từ khóa tìm kiếm được chuyển thành `tsquery`, rồi so khớp hai thứ này [26]. Phần mở rộng `unaccent` bỏ dấu tiếng Việt trước khi so [27]. Nhờ vậy học sinh gõ "dao ham" vẫn tìm ra bài có chữ "đạo hàm".

**Tìm gần đúng.** Phần mở rộng `pg_trgm` so độ giống nhau giữa hai chuỗi bằng cách chia chuỗi thành các cụm ba ký tự [28]. Nhóm dùng nó để tìm tên người dùng, tên chủ đề, thẻ và nhóm khi người dùng gõ sai chính tả một chút.

**Lưu và tìm vector với pgvector.** pgvector thêm kiểu dữ liệu `vector` và các phép đo khoảng cách như khoảng cách cosine [29]. pgvector có chỉ mục HNSW để tìm nhanh những vector gần nhau mà không phải so với toàn bộ bảng [29]. Mỗi bài viết được lưu kèm một vector 1536 chiều do OpenAI tạo ra (mục 2.5). Khi tìm kiếm, câu hỏi của học sinh cũng được chuyển thành vector, rồi PostgreSQL trả về các bài có vector gần nhất.

## 2.4. Cloudinary [30]

### 2.4.1. Giới thiệu chung

Cloudinary là dịch vụ đám mây để lưu, xử lý và phân phối ảnh, video và các loại tệp khác [30]. Cloudinary có API và thư viện cho nhiều ngôn ngữ, trong đó có Java [30].

Diễn đàn có ảnh đại diện, ảnh trong bài và tài liệu đính kèm (PDF, DOCX, XLSX, PPTX). Nếu tự lưu các tệp này trên server thì nhóm phải tự lo dung lượng đĩa, sao lưu và việc tải ảnh nhanh cho nhiều người cùng lúc. Vì vậy nhóm em dùng Cloudinary, còn cơ sở dữ liệu của diễn đàn chỉ lưu đường dẫn và thông tin của tệp.

### 2.4.2. Các tính năng sử dụng trong đồ án

**Tải tệp lên.** Server gọi Upload API của Cloudinary để tải tệp lên [31]. Cloudinary trả về mã định danh (`public_id`) và đường dẫn của tệp. Server lưu các thông tin này vào bảng tệp đính kèm. Học sinh chỉ thấy tệp sau khi server đã kiểm tra định dạng và dung lượng.

**Biến đổi ảnh qua đường dẫn.** Cloudinary cho phép đổi kích thước, cắt và đổi định dạng ảnh bằng cách thêm tham số vào đường dẫn [32]. Ví dụ, cùng một ảnh đại diện, ở bình luận chỉ cần bản nhỏ 40×40 điểm ảnh, ở trang hồ sơ thì cần bản lớn hơn. Hai tham số `f_auto` và `q_auto` để Cloudinary tự chọn định dạng và mức nén hợp với từng trình duyệt [32]. Nhờ vậy ảnh nhẹ hơn mà nhìn không khác.

**Phân phối qua CDN.** Ảnh được phát qua mạng CDN của Cloudinary [30]. Trình duyệt tải ảnh thẳng từ CDN, không đi qua server Spring Boot. Khi một bài có nhiều ảnh được nhiều học sinh mở cùng lúc, server của diễn đàn không phải gánh phần tải ảnh này.

**Xóa tệp.** Khi người dùng đổi ảnh đại diện hoặc xóa tệp đính kèm khỏi bài, server gọi API của Cloudinary để xóa tệp cũ theo `public_id` [31], tránh để lại tệp rác.

## 2.5. OpenAI API [33]

### 2.5.1. Giới thiệu chung

OpenAI API cho phép ứng dụng dùng các mô hình AI của OpenAI qua yêu cầu HTTP [33]. Ứng dụng gửi dữ liệu vào, chọn mô hình và nhận kết quả, không phải tự huấn luyện mô hình. Nhóm em dùng ba loại mô hình: mô hình ngôn ngữ để gợi ý chủ đề và tóm tắt, mô hình embedding để tạo vector cho tìm kiếm, và mô hình kiểm duyệt để chấm nội dung.

Mọi lời gọi tới OpenAI đều đi từ server, không gọi từ trình duyệt. Như vậy API key không bị lộ ra phía người dùng, và server kiểm soát được khi nào gọi, gửi đi những gì, xử lý thế nào khi dịch vụ lỗi.

### 2.5.2. Các tính năng sử dụng trong đồ án

**Gợi ý chủ đề bằng mô hình ngôn ngữ.** Nhóm dùng mô hình GPT-4o-mini [34]. Khi học sinh bấm gợi ý, server gửi tiêu đề và nội dung chữ của bài cùng danh sách chủ đề có sẵn, yêu cầu mô hình chọn tối đa ba chủ đề. Kết quả được đối chiếu lại với danh sách chủ đề hợp lệ. Chủ đề nào không có trong danh sách thì bỏ đi, rồi mới hiện cho học sinh chọn.

**Tóm tắt bài.** Cũng dùng mô hình trên. Chỉ bài từ 300 từ trở lên mới được tóm tắt, và chỉ gửi tiêu đề cùng nội dung chữ, không gửi tệp đính kèm hay bình chọn. Bản tóm tắt được lưu tạm 24 giờ. Người khác bấm tóm tắt cùng bài trong khoảng thời gian đó thì dùng lại, không gọi OpenAI thêm lần nữa.

**Tạo vector bằng mô hình embedding.** Mô hình `text-embedding-3-small` chuyển một đoạn văn thành vector, mặc định 1536 chiều [35]. Hai đoạn văn có ý gần nhau thì vector của chúng cũng gần nhau. OpenAI hướng dẫn dùng độ tương đồng cosine để so các vector này [35]. Server tạo vector cho mỗi bài khi bài được đăng hoặc sửa, rồi lưu vào PostgreSQL qua pgvector (mục 2.3.2).

**Kiểm duyệt bằng Moderation API.** Moderation API trả về các nhóm vi phạm và điểm số của từng nhóm [36]. Nhóm em dùng bốn nhóm: quấy rối (harassment), thù ghét (hate), nội dung người lớn (sexual) và bạo lực (violence). Dựa vào điểm và các ngưỡng đã đặt, nội dung được cho đăng, chuyển cho người kiểm duyệt, hoặc bị chặn tự động nếu điểm rất cao. Khóa tài khoản thì không bao giờ tự động, luôn do người kiểm duyệt hoặc quản trị viên quyết định.

**Xử lý khi OpenAI lỗi.** Dịch vụ bên ngoài có lúc chậm hoặc không trả lời được. Mỗi lời gọi có giới hạn thời gian chờ và được thử lại khi lỗi. Nếu vẫn không được thì mỗi chức năng có cách làm thay. Gợi ý chủ đề lỗi thì học sinh tự chọn chủ đề. Tìm kiếm theo ngữ nghĩa lỗi thì chuyển sang tìm theo từ khóa. Các kết quả chấm kiểm duyệt, tạo vector và gợi ý chủ đề đều được ghi vào nhật ký xử lý AI để đối chiếu khi cần.

## 2.6. Kiến trúc hệ thống

Các mục trên trình bày từng công nghệ riêng lẻ. Mục này ghép chúng lại để thấy hệ thống được tổ chức thế nào: thành phần nào chạy ở đâu, nói chuyện với nhau qua kênh gì, và bên trong phần server được chia ra sao.

### 2.6.1. Tổng quan

Hệ thống theo mô hình Client – Server ba tầng như đã trình bày ở mục 1.2:

- **Tầng giao diện** là ứng dụng React chạy trong trình duyệt. Tầng này chỉ hiển thị và gửi yêu cầu, không chứa quy tắc nghiệp vụ.
- **Tầng ứng dụng** là một ứng dụng Spring Boot theo kiến trúc Modular Monolith (mục 1.4). Mọi nghiệp vụ, phân quyền và việc gọi dịch vụ bên ngoài đều nằm ở đây. Hệ thống chạy **một** tiến trình server.
- **Tầng dữ liệu** là PostgreSQL, nơi duy nhất lưu dữ liệu nghiệp vụ.

Bên cạnh đó có bốn dịch vụ bên ngoài: OpenAI, Cloudinary, máy chủ email (SMTP) và Google (đăng nhập bằng tài khoản Google). Chỉ server được gọi tới các dịch vụ này. Riêng ảnh và tài liệu thì trình duyệt tải thẳng từ CDN của Cloudinary.

![Hình 2.1. Sơ đồ kiến trúc hệ thống](../../../../.agents/.claude/system_analysis/output/architecture/diagrams/bao-cao-kien-truc-he-thong.svg)

*Hình 2.1. Sơ đồ kiến trúc hệ thống*

| Thành phần | Làm gì | Ghi chú |
|---|---|---|
| Giao diện (React SPA) | Toàn bộ màn hình, gọi API của server | Chỉ làm bản cho máy tính |
| Server (Spring Boot) | Nghiệp vụ, phân quyền, lưu dữ liệu, gọi dịch vụ ngoài | 11 module nghiệp vụ và phần `common`, chạy một tiến trình |
| PostgreSQL | Lưu toàn bộ dữ liệu nghiệp vụ | Có pgvector, pg_trgm, unaccent |
| OpenAI | Chấm điểm kiểm duyệt, tạo vector, gợi ý chủ đề, tóm tắt | API key chỉ nằm ở server. Quản trị viên tắt được AI, khi đó các chức năng chuyển sang cách làm thay |
| Cloudinary | Lưu ảnh, tài liệu và phát qua CDN | Server tải lên, giao diện chỉ hiện đường dẫn |
| SMTP | Gửi email đăng nhập, khôi phục mật khẩu, thông báo | Khi phát triển dùng Mailpit thay máy chủ thật |
| Google | Đăng nhập bằng tài khoản Google | Server lo toàn bộ phần OAuth, giao diện chỉ nhận token |

### 2.6.2. Các kênh giao tiếp giữa giao diện và server

Giao diện và server dùng bốn kênh. Mỗi kênh dùng cho một loại việc.

| Kênh | Chiều | Dùng cho |
|---|---|---|
| REST API (`/api/v1/...`) | Giao diện hỏi, server trả | Mọi thao tác đọc và ghi, kể cả gửi tin nhắn. Dữ liệu dạng JSON |
| SSE (`/api/v1/stream`) | Server đẩy xuống giao diện | Thông báo mới, số thông báo chưa đọc, tin nhắn mới, trạng thái đã đọc, kết quả kiểm duyệt bài, banner toàn trang, đăng xuất khi phiên bị thu hồi |
| Polling (hỏi định kỳ) | Giao diện hỏi lại sau mỗi khoảng thời gian | Dòng "có bài mới" ở bảng tin |
| Upload (`multipart/form-data`) | Giao diện gửi tệp lên | Ảnh đại diện, tệp đính kèm, ảnh bằng chứng khi báo cáo. Mỗi yêu cầu một tệp |

Mỗi yêu cầu REST mang theo access token dạng JWT trong header `Authorization: Bearer …`. Token hết hạn sau 1 giờ. Khi đó giao diện dùng refresh token (hạn 30 ngày) để xin token mới mà người dùng không phải đăng nhập lại. Server không chỉ tin vào token mà còn kiểm trong cơ sở dữ liệu xem phiên còn hiệu lực không và vai trò hiện tại là gì. Vì vậy khi một tài khoản bị khóa hoặc bị hạ vai trò, thay đổi có hiệu lực ngay ở yêu cầu kế tiếp.

Với SSE, mỗi tab trình duyệt mở **một** luồng duy nhất cho mọi loại sự kiện. Nhóm em không mở mỗi cuộc trò chuyện một luồng vì trình duyệt chỉ cho khoảng 6 kết nối HTTP/1.1 tới một máy chủ (mục 1.3.4). Mở nhiều luồng sẽ làm các yêu cầu bình thường bị chờ. Do luồng SSE cũng phải gửi kèm header `Authorization`, giao diện đọc luồng bằng `fetch` thay vì dùng `EventSource` gốc, vì `EventSource` không cho đặt header này.

SSE ở đây chỉ dùng để báo "có thay đổi", còn dữ liệu chuẩn vẫn nằm trong cơ sở dữ liệu. Server chỉ gửi sự kiện sau khi dữ liệu đã lưu xong. Nếu mất kết nối, giao diện tự nối lại, chờ 1 giây, rồi 2, 4… tối đa 30 giây, sau đó tải lại dữ liệu đang xem. Nhóm em không dùng `Last-Event-ID` để gửi bù sự kiện, vì tải lại dữ liệu từ API đơn giản hơn mà vẫn đúng.

### 2.6.3. Tổ chức bên trong server

**Các module và phân tầng.** Server gồm 11 module nghiệp vụ và phần `common`. Module được xếp thành 7 tầng. Module ở tầng trên được gọi module ở tầng dưới, không có chiều ngược lại.

| Tầng | Module | Phụ trách |
|---|---|---|
| 1 | `common` | Phần nền dùng chung: bảo mật, cấu hình và công tắc tính năng, SSE, xử lý lỗi, phân trang, nhật ký thao tác |
| 2 | `user` | Tài khoản, đăng nhập, phiên, hồ sơ, trạng thái cảnh cáo |
| 2 | `ai` | Gọi OpenAI: chấm kiểm duyệt, tạo vector, gợi ý chủ đề, tóm tắt |
| 3 | `topic` | Chủ đề, thẻ, phân loại bài |
| 4 | `post` | Bài viết, bình luận, bình chọn, tệp đính kèm |
| 5 | `group` | Nhóm học tập, thành viên, duyệt bài nhóm |
| 5 | `interaction` | Theo dõi, lưu bài, nhắc tên |
| 5 | `chat` | Cuộc trò chuyện, tin nhắn, nhóm chat |
| 6 | `administration` | Báo cáo vi phạm, cảnh cáo và khóa tài khoản, khiếu nại, phân quyền |
| 7 | `discovery` | Bảng tin, tìm kiếm, thịnh hành |
| 7 | `statistics` | Điểm, huy hiệu, bảng xếp hạng, thống kê |
| 7 | `notification` | Thông báo trong ứng dụng và hàng đợi email |

Ví dụ, `post` ở tầng 4 được gọi `topic` để kiểm tra chủ đề của bài, nhưng `topic` không được gọi ngược lại `post`. Có hai chỗ ngoại lệ là `GroupPostPolicy` và `AccountGate`. Ở đó module tầng dưới khai báo một interface nhỏ, module tầng trên viết phần cài đặt. Nhờ vậy tầng dưới hỏi được thông tin của tầng trên mà không phải phụ thuộc vào nó.

![Hình 2.2. Sơ đồ gói backend](../../../../.agents/.claude/system_analysis/output/architecture/diagrams/bao-cao-goi-backend.svg)

*Hình 2.2. Sơ đồ gói backend và phụ thuộc giữa các module*

**Các lớp bên trong một module.** Mỗi module chia thành bốn lớp:

- `controller` nhận yêu cầu HTTP, kiểm dữ liệu đầu vào rồi gọi service.
- `service` chứa quy tắc nghiệp vụ và mở giao dịch. Mỗi service có một interface (trong `service.interfaces`) và một lớp cài đặt (trong `service.impl`). Module khác chỉ được gọi qua interface.
- `repository` truy vấn cơ sở dữ liệu bằng Spring Data JPA. Repository của module nào chỉ truy vấn bảng của module đó.
- `entity` là các lớp ánh xạ với bảng.

Ngoài ra còn các gói hỗ trợ như `dto` (dữ liệu gửi nhận qua HTTP), `exception` (mã lỗi), `config`. Controller không được đụng tới repository hay entity, và dữ liệu trả ra ngoài không bao giờ là entity mà luôn là DTO.

![Hình 2.3. Sơ đồ gói bên trong một module](../../../../.agents/.claude/system_analysis/output/architecture/diagrams/bao-cao-goi-ben-trong-module.svg)

*Hình 2.3. Sơ đồ gói bên trong một module*

**Gói `workflow` cho các luồng đi qua nhiều module.** Có những thao tác phải động tới nhiều module cùng lúc. Ví dụ khi học sinh gửi tin nhắn, module `chat` lưu tin, sau đó cần đẩy tin xuống người nhận qua SSE và có thể cần tạo thông báo ở module `notification`. Những thao tác như vậy đi qua gói `workflow`. Gói này gọi lần lượt service của từng module theo đúng thứ tự, trong cùng một giao dịch. `workflow` không sở hữu bảng nào, và không module nào được gọi ngược vào `workflow`. Hiện có tám luồng: tài khoản, chủ đề, nội dung, nhóm, tương tác, tin nhắn, kiểm duyệt và phần thưởng.

**Việc chạy lâu được tách khỏi yêu cầu.** Gọi OpenAI có thể mất vài giây, nên server không gọi AI ngay trong yêu cầu của người dùng. Ví dụ khi học sinh gửi bài, server chỉ lưu bài ở trạng thái "đang kiểm duyệt" rồi trả kết quả ngay. Một job chạy nền sẽ lấy bài ra, gọi OpenAI chấm điểm, cập nhật trạng thái bài, rồi báo cho tác giả qua sự kiện SSE `post.scan-completed`. Một số job định kỳ khác:

| Job | Chu kỳ | Việc |
|---|---|---|
| `PostScanJob`, `CommentScanJob` | chạy nền | Gửi bài, bình luận cho AI chấm điểm và áp kết quả |
| `EmbeddingRetryJob` | 10 phút | Tạo lại vector cho bài còn thiếu |
| `TrendingJob` | 15 phút | Tính lại bài, chủ đề, thẻ thịnh hành |
| `SanctionExpiryJob` | 1 giờ | Hết hạn khóa tạm thời và hết thời gian thử thách sau cảnh cáo |
| `PollCloseJob` | 1 phút | Đóng các cuộc bình chọn đã hết hạn |
| `EmailQueueJob` | 1 phút | Gửi các email đang chờ |
| `AccountLifecycleJob` | 02:00 hằng ngày | Xóa tài khoản đã vô hiệu hóa quá 14 ngày, gửi email cảnh báo trước khi xóa |

**Kiểm tra quy tắc bằng test.** Các quy tắc phân tầng ở trên được viết thành test ArchUnit (mục 1.4.4) và chạy mỗi lần build. Chẳng hạn, nếu controller gọi thẳng repository, hay module `chat` truy vấn bảng của module `user`, thì bản build sẽ thất bại.

### 2.6.4. Tổ chức bên trong giao diện

Mã giao diện chia thành ba thư mục, đọc từ trên xuống:

- `app/` là khung ứng dụng: định tuyến, bố cục trang, chặn trang cần đăng nhập, các màn hình chung như bảo trì hay tài khoản bị khóa.
- `features/` chứa nghiệp vụ. Mỗi module ở server có một thư mục cùng tên (`user`, `post`, `chat`…), tổng cộng 10 thư mục. Module `ai` không có thư mục riêng vì nó không có API riêng. Chức năng tóm tắt nằm trong `post`.
- `shared/` chứa những thứ dùng chung không có nghiệp vụ: hàm gọi API, quản lý phiên đăng nhập, luồng SSE, các component giao diện cơ bản.

Trong mỗi thư mục feature chỉ có năm loại tệp, khá giống các lớp ở server:

| Tệp | Tương ứng ở server | Chứa gì |
|---|---|---|
| `pages/` | controller | Mỗi tệp là một màn hình có đường dẫn riêng |
| `components/` | — | Hộp thoại và các khối giao diện dùng trong trang |
| `api.ts` | service | Hàm gọi API và hook TanStack Query. Đây là nơi duy nhất trong feature được gọi API |
| `types.ts` | DTO | Kiểu dữ liệu gửi và nhận |
| `routes.tsx` | — | Khai báo đường dẫn của feature |

Giao diện cũng có ba luật import. Một, `shared/` không được import `features/` hay `app/`. Hai, chỉ `shared/api.ts` và các tệp `api.ts` được gọi `fetch`. Ba, feature này được dùng component của feature khác nhưng không được dùng trang của nó. Ví dụ trang hồ sơ trong `user` dùng nút "Theo dõi" của `interaction`.

![Hình 2.4. Sơ đồ gói frontend](../../../../.agents/.claude/system_analysis/output/architecture/diagrams/bao-cao-goi-frontend.svg)

*Hình 2.4. Sơ đồ gói frontend*

### 2.6.5. Đường đi của một yêu cầu

Lấy ví dụ học sinh bấm "Đăng bài":

1. Trang soạn bài trong feature `post` gọi hàm ở `api.ts`. Hàm này gọi `apiFetch` trong `shared/`, `apiFetch` gắn access token vào header rồi gửi `POST /api/v1/posts`.
2. Ở server, Spring Security kiểm chữ ký và hạn của token. Tiếp đó bộ lọc `RequestGateFilter` kiểm hệ thống có đang bảo trì không, phiên còn hiệu lực không, tài khoản có bị khóa không.
3. `PostController` kiểm dữ liệu đầu vào như tiêu đề, độ dài nội dung, số tệp đính kèm, rồi gọi service.
4. Service mở giao dịch, kiểm chủ đề qua service của module `topic`, kiểm người dùng qua service của module `user`, rồi lưu bài với trạng thái "đang kiểm duyệt". Giao dịch kết thúc và server trả kết quả về.
5. Giao diện hiện bài với nhãn "Đang kiểm duyệt".
6. Job `PostScanJob` lấy bài ra và gọi OpenAI chấm điểm. Sau đó, trong một giao dịch, job cập nhật trạng thái bài và tạo thông báo nếu cần. Lưu xong, server đẩy sự kiện `post.scan-completed` xuống tab của tác giả.
7. Giao diện nhận sự kiện, tải lại bài và hiện kết quả: bài đã đăng, hoặc đang chờ người kiểm duyệt xem.

### 2.6.6. Triển khai

Hệ thống chạy trên các nút sau:

| Nút | Chạy gì | Ghi chú |
|---|---|---|
| Máy tính người dùng | Trình duyệt chạy giao diện | Mỗi tab mở một luồng SSE |
| Máy chủ web (đề xuất) | Nginx phục vụ tệp tĩnh do Vite build ra và chuyển tiếp `/api` tới server | Lo phần HTTPS. Khi phát triển thì dùng máy chủ của Vite ở `localhost:5173` |
| Máy chủ ứng dụng | Tệp `ishare-backend.jar` chạy trên JVM, cổng 8080 | Chỉ một tiến trình, vì danh sách luồng SSE, bộ nhớ đệm, bộ đếm giới hạn tần suất và các job đều nằm trong bộ nhớ |
| Máy chủ cơ sở dữ liệu | PostgreSQL 17 cùng pgvector, pg_trgm, unaccent, cổng 5432 | Phải cài các phần mở rộng trước khi tạo bảng |
| Dịch vụ đám mây | OpenAI, Cloudinary, SMTP, Google | Chỉ server gọi, trừ việc tải ảnh từ CDN |

Khi phát triển, nhóm em chạy PostgreSQL (bản có sẵn pgvector) và Mailpit bằng Docker Compose. Server chạy bằng Gradle, giao diện chạy bằng máy chủ phát triển của Vite. Việc chọn tên miền, chứng chỉ HTTPS và cấu hình Nginx khi đưa lên môi trường thật sẽ được trình bày ở Chương 5.

![Hình 2.5. Sơ đồ triển khai](../../../../.agents/.claude/system_analysis/output/architecture/diagrams/bao-cao-trien-khai.svg)

*Hình 2.5. Sơ đồ triển khai*

## 2.7. Kết chương

Chương 2 đã trình bày năm công nghệ nhóm em dùng:

- **Spring Boot** cho phần server, chia theo kiến trúc Modular Monolith.
- **React và Vite** cho phần giao diện dạng SPA, nhận tin mới qua SSE.
- **PostgreSQL** cùng pgvector, pg_trgm, unaccent cho lưu trữ và cả hai cách tìm kiếm.
- **Cloudinary** để lưu và phát ảnh, tài liệu.
- **OpenAI API** cho gợi ý chủ đề, tóm tắt, tìm kiếm theo ngữ nghĩa và hỗ trợ kiểm duyệt.

Với mỗi công nghệ, nhóm em đều ghi rõ dùng ở chức năng nào và xử lý ra sao khi dịch vụ bên ngoài lỗi. Mục 2.6 ghép các công nghệ này thành kiến trúc chung: ba tầng giao diện – server – cơ sở dữ liệu, bốn kênh giao tiếp, server chia 11 module theo 7 tầng, giao diện chia theo feature, và cách triển khai với một tiến trình server. Chương 3 sẽ đi vào phân tích hệ thống.

---

# DANH MỤC TÀI LIỆU THAM KHẢO

> Định dạng theo kiểu IEEE. Các trang web ghi kèm ngày truy cập.

[1] Hoc24, "Hỏi đáp," *hoc24.vn*. [Trực tuyến]. Địa chỉ: https://hoc24.vn/hoi-dap. [Truy cập: 12/12/2026].

[2] Stack Overflow, "What are tags, and how should I use them?," *Stack Overflow Help Center*. [Trực tuyến]. Địa chỉ: https://stackoverflow.com/help/tagging. [Truy cập: 12/12/2026].

[3] Stack Overflow, "What does it mean when an answer is 'accepted'?," *Stack Overflow Help Center*. [Trực tuyến]. Địa chỉ: https://stackoverflow.com/help/accepted-answer. [Truy cập: 12/12/2026].

[4] Stack Overflow, "What is reputation? How do I earn (and lose) it?," *Stack Overflow Help Center*. [Trực tuyến]. Địa chỉ: https://stackoverflow.com/help/whats-reputation. [Truy cập: 12/12/2026].

[5] Quora, *Quora Help Center*. [Trực tuyến]. Địa chỉ: https://help.quora.com/. [Truy cập: 12/12/2026].

[6] Brainly, "Question guidelines," *Brainly Help Center*. [Trực tuyến]. Địa chỉ: https://brainly.freshdesk.com/support/solutions/articles/10000000063. [Truy cập: 12/12/2026].

[7] Brainly, "Community Guidelines," *Brainly Help Center*. [Trực tuyến]. Địa chỉ: https://brainly.freshdesk.com/support/solutions/articles/10000000125-community-guidelines. [Truy cập: 12/12/2026].

[8] R. T. Fielding, "Chapter 5: Representational State Transfer (REST)," trong *Architectural Styles and the Design of Network-based Software Architectures*, Luận án Tiến sĩ, University of California, Irvine, 2000. [Trực tuyến]. Địa chỉ: https://ics.uci.edu/~fielding/pubs/dissertation/rest_arch_style.htm. [Truy cập: 12/12/2026].

[9] R. Fielding, M. Nottingham và J. Reschke, "HTTP Semantics," IETF, RFC 9110 (STD 97), 06/2022. [Trực tuyến]. Địa chỉ: https://www.rfc-editor.org/rfc/rfc9110.html. [Truy cập: 12/12/2026].

[10] MDN Web Docs, "An overview of HTTP," Mozilla. [Trực tuyến]. Địa chỉ: https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Overview. [Truy cập: 12/12/2026].

[11] WHATWG, "9.2 Server-sent events," trong *HTML Living Standard*. [Trực tuyến]. Địa chỉ: https://html.spec.whatwg.org/multipage/server-sent-events.html. [Truy cập: 12/12/2026].

[12] MDN Web Docs, "Using server-sent events," Mozilla. [Trực tuyến]. Địa chỉ: https://developer.mozilla.org/en-US/docs/Web/API/Server-sent_events/Using_server-sent_events. [Truy cập: 12/12/2026].

[13] Spring, "Asynchronous Requests," trong *Spring Framework Reference Documentation*. [Trực tuyến]. Địa chỉ: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html. [Truy cập: 12/12/2026].

[14] M. Fowler, "MonolithFirst," *martinfowler.com*, 06/2015. [Trực tuyến]. Địa chỉ: https://martinfowler.com/bliki/MonolithFirst.html. [Truy cập: 12/12/2026].

[15] M. Fowler, "Microservice Premium," *martinfowler.com*, 05/2015. [Trực tuyến]. Địa chỉ: https://martinfowler.com/bliki/MicroservicePremium.html. [Truy cập: 12/12/2026].

[16] K. Westeinde, "Deconstructing the Monolith: Designing Software that Maximizes Developer Productivity," *Shopify Engineering*, 02/2019. [Trực tuyến]. Địa chỉ: https://shopify.engineering/deconstructing-monolith-designing-software-maximizes-developer-productivity. [Truy cập: 12/12/2026].

[17] Spring, "Fundamentals," trong *Spring Modulith Reference Documentation*. [Trực tuyến]. Địa chỉ: https://docs.spring.io/spring-modulith/reference/fundamentals.html. [Truy cập: 12/12/2026].

[18] InfoQ, "Designing a Modular Monolith with DDD – Q&A with Kamil Grzybek," *InfoQ*, 09/2019. [Trực tuyến]. Địa chỉ: https://www.infoq.com/news/2019/09/design-ddd-modular-monolith. [Truy cập: 12/12/2026].

[19] ArchUnit, *ArchUnit User Guide*. [Trực tuyến]. Địa chỉ: https://www.archunit.org/userguide/html/000_Index.html. [Truy cập: 12/12/2026].

[20] Spring, *Spring Boot Reference Documentation*. [Trực tuyến]. Địa chỉ: https://docs.spring.io/spring-boot/index.html. [Truy cập: 12/12/2026].

[21] Meta Open Source, *React Documentation – Learn React*. [Trực tuyến]. Địa chỉ: https://react.dev/learn. [Truy cập: 12/12/2026].

[22] Vite, *Vite Guide*. [Trực tuyến]. Địa chỉ: https://vite.dev/guide/. [Truy cập: 12/12/2026].

[23] TanStack, "Overview," trong *TanStack Query Documentation (React)*. [Trực tuyến]. Địa chỉ: https://tanstack.com/query/latest/docs/framework/react/overview. [Truy cập: 12/12/2026].

[24] The PostgreSQL Global Development Group, *PostgreSQL Documentation*. [Trực tuyến]. Địa chỉ: https://www.postgresql.org/docs/current/. [Truy cập: 12/12/2026].

[25] The PostgreSQL Global Development Group, "Chapter 13. Concurrency Control," trong *PostgreSQL Documentation*. [Trực tuyến]. Địa chỉ: https://www.postgresql.org/docs/current/mvcc.html. [Truy cập: 12/12/2026].

[26] The PostgreSQL Global Development Group, "Chapter 12. Full Text Search," trong *PostgreSQL Documentation*. [Trực tuyến]. Địa chỉ: https://www.postgresql.org/docs/current/textsearch.html. [Truy cập: 12/12/2026].

[27] The PostgreSQL Global Development Group, "unaccent — a text search dictionary which removes diacritics," trong *PostgreSQL Documentation*. [Trực tuyến]. Địa chỉ: https://www.postgresql.org/docs/current/unaccent.html. [Truy cập: 12/12/2026].

[28] The PostgreSQL Global Development Group, "pg_trgm — support for similarity of text using trigram matching," trong *PostgreSQL Documentation*. [Trực tuyến]. Địa chỉ: https://www.postgresql.org/docs/current/pgtrgm.html. [Truy cập: 12/12/2026].

[29] pgvector, "pgvector: Open-source vector similarity search for Postgres," *GitHub*. [Trực tuyến]. Địa chỉ: https://github.com/pgvector/pgvector. [Truy cập: 12/12/2026].

[30] Cloudinary, *Cloudinary Documentation*. [Trực tuyến]. Địa chỉ: https://cloudinary.com/documentation. [Truy cập: 12/12/2026].

[31] Cloudinary, "Upload API reference," trong *Cloudinary Documentation*. [Trực tuyến]. Địa chỉ: https://cloudinary.com/documentation/image_upload_api_reference. [Truy cập: 12/12/2026].

[32] Cloudinary, "Image transformations," trong *Cloudinary Documentation*. [Trực tuyến]. Địa chỉ: https://cloudinary.com/documentation/image_transformations. [Truy cập: 12/12/2026].

[33] OpenAI, *OpenAI API Documentation*. [Trực tuyến]. Địa chỉ: https://developers.openai.com/api/docs. [Truy cập: 12/12/2026].

[34] OpenAI, "GPT-4o mini," trong *OpenAI API Documentation – Models*. [Trực tuyến]. Địa chỉ: https://platform.openai.com/docs/models/gpt-4o-mini. [Truy cập: 12/12/2026].

[35] OpenAI, "Vector embeddings," trong *OpenAI API Documentation*. [Trực tuyến]. Địa chỉ: https://developers.openai.com/api/docs/guides/embeddings. [Truy cập: 12/12/2026].

[36] OpenAI, "Moderation," trong *OpenAI API Documentation*. [Trực tuyến]. Địa chỉ: https://developers.openai.com/api/docs/guides/moderation. [Truy cập: 12/12/2026].
