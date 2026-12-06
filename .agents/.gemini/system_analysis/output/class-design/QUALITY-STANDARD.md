<!-- [Vietnamese Doc] Tiêu chuẩn chất lượng hợp nhất (Best-of-Both) cho đợt chạy 7 feature trong .agents/.gemini/system_analysis/output/class-design/. -->

# Tiêu chuẩn chất lượng thiết kế lớp & tuần tự (Best-of-Both)

Áp dụng song song với `.agent-instructions/skills/designing-class-diagrams/SKILL.md` và `.agent-instructions/COMMON-RULES.md`.

## 1. Phạm vi đọc và cô lập thí nghiệm

- **Được phép đọc:**
  - `docs/specs/fr/FR-Mxx.md`, `docs/specs/us/US-Mxx.md` (khi cần kiểm lại UC/actor), `docs/specs/scenarios/Mxx/SC-Mxx.md`
  - `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` (v0.5) và `review-v0.5/downstream-changes.md`
  - `.agents/.claude/system_analysis/output/data-model/cd/CD-Mxx.md`, `db/DB-Mxx.md` (và các module liên quan)
  - `.agents/.claude/system_analysis/output/class-design-parallel-8/03-rerun-brief.md` (chỉ đọc quyết định ARCH v0.5 §1–3; **không** đọc các thư mục `Mxx-*` trong `class-design/` hoặc `class-design-parallel-8/`)
  - `docs/specs/design/screen-inventory.md`, `handoff/routes.md`, `handoff/UI-KIT.md`, `DESIGN.md`, `docs/resources/design/canvas/giao-dien/project/SCR-Mxx-*.dc.html`
  - `source/frontend/src/shared/api.ts`, `auth.ts`, `sse.ts`, `features/<feature>/routes.tsx`
- **Ghi output duy nhất tại:** `.agents/.gemini/system_analysis/output/class-design/<Mxx-feature-name>/`. Không sửa file nào ngoài thư mục tính năng được giao. Không commit.

## 2. Chắt lọc ưu điểm từ cả hai phía

### Giữ chặt các điểm mạnh về kỷ luật SKILL & ARCH v0.5
1. **Không bao giờ vi phạm ranh giới tầng `ARCH-001` §5.2 & §5.6:**
   - Module tầng thấp không import entity của module tầng cao; SQL chỉ đọc xuyên module chỉ nằm ở 3 repo được duyệt tại §5.6 (`discovery.repository`, `statistics.repository.reward`, `statistics.repository.dashboard`).
   - Khi tầng thấp cần dữ liệu/quyết định từ tầng cao, dùng interface đảo chiều (cùng mẫu `GroupPostPolicy`, `AccountGate`) hoặc luồng `workflow` (§5.19), và ghi rõ là đề xuất bổ sung ARCH nếu §5.1 chưa liệt kê.
   - Không dùng `ApplicationEventPublisher`, `@Async`, hay message broker (`ARCH-001` §5.5). Việc chạy lâu dùng job đọc DB (`PostScanJob`, `CommentScanJob`, `EmbeddingJob`, v.v.); SSE/email sau commit gọi từ phương thức ngoài `@Transactional` hoặc sau `TransactionTemplate.execute(...)`.
2. **Tuân thủ đầy đủ cấu trúc 3 template của SKILL:**
   - `analysis-design.md`: mục `1.1` (bước màn hình & lớp biên), `1.2` (bảng `in`/`out`/`sub`), `1.3` (bảng thao tác `A01..Ann` & lý do sở hữu theo bài mẫu `analysis.md`), `1.4` (biểu đồ lớp phân tích đầy đủ thực thể kể cả `User` và mã quan hệ `R-Mxx-nn`, không pha framework/loại triển khai); mục `2.1` (bảng trạng thái màn hình phân biệt rõ **đã bàn giao** vs **đề xuất suy ra**), `2.2` (**hai bảng riêng**: thuộc tính/control hiển thị + thuộc tính/trạng thái ẩn có kiểu, khởi tạo, reset, nơi dùng), `2.3` (danh mục lớp theo layer + ánh xạ thao tác sang controller/service/DAO/entity), `2.4` (ánh xạ CD/DB, giả định theo SC GAP/NOTE ID và phụ thuộc chờ cập nhật DB/CD).
   - `detail.md`: truy vết nhánh sang yêu cầu & thao tác; biểu đồ lớp client (ghi rõ visible controls & hidden state trong từng lớp UML) và biểu đồ lớp server hợp nhất; ví dụ payload JSON & lỗi RFC 9457 `application/problem+json`; **bảng thực thi theo thứ tự lời gọi** gồm ít nhất 1 ca lỗi cụ thể ngay sau mutation (nêu rõ DB rollback hay commit non-2xx, HTTP, UI còn thấy); sơ đồ tuần tự chi tiết kèm `<!-- sequence-steps -->`; ma trận kiểm chứng đủ mọi SC + bảng riêng cho ca mức triển khai (`IMP-xx`).
   - Với tính năng nhiều biến thể: tạo `<Mxx>_common/detail.md` (theo `module-common-detail-template.md`) + `diagrams/` chứa các giai đoạn/sơ đồ dùng chung, rồi từng biến thể `<Mxx>_<variant>/` có `analysis-design.md`, `detail.md`, `report.md`, `diagrams/` nhúng SVG chung bằng đường dẫn tương đối `../<Mxx>_common/diagrams/...`.
3. **Khớp sát UI-KIT & mã nguồn FE hiện hành:** dùng đúng tên component của `UI-KIT.md` (ví dụ `SearchField`, `DataTable`, `StatusLabel`, `InlineAlert`, `EmptyState`, `Pagination`, `Dialog`, `Drawer`, `Toast`) và đúng tên/kiểu của `source/frontend/src/shared/api.ts` (`apiFetch`, `PagedResult<T>`, `CursorPage<T>`, `ApiError`, `onGlobalError`, `refreshOnce()`).
4. **Bao phủ cổng bảo mật & auth khi liên quan:** thể hiện `RequestGateFilter` / `AccountGate` (`sid`, vai trò DB hiện hành, `MAINTENANCE`, `BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`) và `401 TOKEN_EXPIRED` retry.

### Tiếp thu các điểm mạnh về FR/SC, artboard & báo cáo
5. **Sơ đồ lớp và tuần tự trong `report.md` cô đọng theo đúng báo cáo mẫu (`report-5.1.2-5.1.3.pdf`):**
   - **Giữ đầy đủ chi tiết kỹ thuật trong `detail.md`:** mọi lớp hạ tầng (`RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, `RequireAuth`, `ConsoleLayout`, `SharedAuth`, `AppGate`, `ToastManager`, DTO request/response, enum) và toàn bộ nhánh ngoại lệ (`400`/`401`/`403`/`404`/`409`/`500`, rollback, retry, idempotent, cancel) nằm ở `detail.md`.
   - **Biểu đồ lớp trong `report.md` (`5.x.2`) chỉ vẽ các lớp cốt lõi theo tầng** (`diagrams/*-report-client-classes.svg`, `diagrams/*-report-server-classes.svg`, dùng `namespace` Mermaid):
     - **Client (3 tầng):** `View` (chỉ các Page/Dialog chính của tính năng — bỏ layout, guard, toast, error helper), `API` (feature API + `SharedApi`), `Entities` (chỉ các model dữ liệu chính — bỏ `PagedResult`, `ApiError`, kiểu lỗi cục bộ).
     - **Server (4 tầng):** `Controller`, `Service` (interface + impl nghiệp vụ cốt lõi và cổng truy vấn/audit liên quan trực tiếp), `Repository`, `Entities` (chỉ các thực thể miền và quan hệ). Bỏ filter bảo mật chung, `@RestControllerAdvice`, `CurrentUser`, lớp request/response DTO đơn giản và hộp enum rời (chỉ nêu kiểu trực tiếp trong chữ ký hàm).
     - Mô tả cấu trúc theo từng tầng và các hàm chính ngay phía trên mỗi biểu đồ giống mục 5.1.2 báo cáo mẫu.
   - **Biểu đồ tuần tự trong `report.md` (`5.x.3`) chỉ vẽ luồng chuẩn (happy path — không có nhánh exception)** (`diagrams/*-report-*-sequence.svg`), thực thi tuyến tính từ đầu tới cuối trong điều kiện thuận lợi, **dùng đúng các thành phần cốt lõi xuất hiện trong biểu đồ lớp của `report.md`** (bỏ `RequestGateFilter`/`AccountGateImpl`/`break`/`alt` lỗi, dẫn liên kết về `detail.md` cho toàn bộ nhánh ngoại lệ). Giữ đủ các bước gọi, dựng DTO/view/entity, lưu trữ và kết quả trả về.
6. **Không bịa ràng buộc ngoài FR / DB / UI:** không tự đặt giới hạn độ dài chuỗi, bộ lọc hay nút bấm không có trong FR/DB/artboard; mọi đề xuất kỹ thuật bắt buộc đánh dấu rõ `(đề xuất thiết kế)`.
7. **Soi kỹ artboard thực tế và ghi nhận mọi lệch nguồn:** đối chiếu chính xác artboard `.dc.html` với `screen-inventory.md`, `routes.md`, `SC-Mxx` và `ARCH-001`; ghi rõ từng sai lệch cụ thể và quyết định xử lý. Nếu SC lệch ARCH v0.5, theo SC và báo lại để tổng hợp vào `arch-conflicts.md`.
8. **Chính xác theo cơ chế Spring MVC / JPA:**
   - **Không** vẽ `Controller -> ApiExceptionHandler` như lời gọi trực tiếp; thể hiện ngoại lệ thoát khỏi service/controller và được `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ thành `ProblemDetail`.
   - Ghi chính xác ORM hydration ngầm (entity managed từ repository), dirty-checking flush tại proxy commit, và ranh giới rollback vs committed non-2xx.
   - Ghi nhận rõ trường hợp mất kết nối sau commit (client không tự suy ra rollback).

## 3. Quy tắc Mermaid và kiểm tra bắt buộc của subagent

- Không dùng dấu `;` trong `Note` của `sequenceDiagram` (thay bằng `,` hoặc `<br/>`).
- Không dùng từ khóa dành riêng `Actor` làm alias participant trong `sequenceDiagram` (dùng `U` hoặc `UserActor`, ví dụ `actor U as ...`).
- Trong `classDiagram`, mỗi thành viên lớp và dấu `}` nằm trên dòng riêng (không viết inline `class A { ... }`). Dùng `~T~` cho generic (`Optional~Post~`, `List~String~`). Kiểu trả về của phương thức viết cách bằng dấu cách **không** có dấu `:` (`+save(x: Foo) Foo`, không viết `+save(x: Foo): Foo` để tránh Mermaid render `: :`). Không dùng thêm dấu `:` trong nhãn quan hệ (ví dụ tránh `: mounts in /p/:id`, viết `: mounts in post detail`). Khi dùng `namespace`, đặt toàn bộ quan hệ ngoài khối `namespace { ... }`.
- Ngay dưới **mỗi** khối ```` ```mermaid ```` phải có dòng ảnh trỏ vào `diagrams/<ten>.svg` trong **chính thư mục** chứa file `.md` đó; mỗi tệp SVG chỉ định nghĩa nguồn Mermaid **đúng một lần** trong toàn thư mục feature.
- Ngay dưới **mỗi** hình sơ đồ tuần tự (trong cả `detail.md` và `report.md`), **bắt buộc** tự viết thuyết minh tiếng Việt theo số bước `1..N` trong cặp thẻ `<!-- sequence-steps:authored:start --> ... <!-- sequence-steps:authored:end -->`: mỗi bước phải giải thích rõ **bước này làm gì, vì sao gọi và các đối tượng/DTO/khóa/nhánh được tạo dùng để làm gì** (không để khối tự sinh cơ học `A → B — method(...)`).
- Sau khi viết xong toàn bộ file `.md`:
  1. Chạy `python .agent-instructions\skills\designing-class-diagrams\tools\sync_sequence_steps.py <feature-dir> --check --require-authored` và xác nhận exit code `0` (khớp đủ `1..N` cho mọi sơ đồ tuần tự trong cả `detail.md` và `report.md`).
  2. Chạy kiểm tra cú pháp Mermaid lint và liên kết nội bộ bằng Python (không chạy `mmdc` trong subagent — điều phối viên sẽ chạy `render_mermaid.py` tập trung để tránh xung đột Chrome/Puppeteer).
