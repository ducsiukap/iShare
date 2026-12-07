# Hướng dẫn chạy thiết kế Thành viên 2

[Vietnamese Doc] — 07/12/2026. [Checklist chung](CHECKLIST.md) · [Manifest TV2](flow-manifest-tv2.json) · [Coverage SC/AUT](coverage-register-tv2.md) · [PLAN002](../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md).

Đã chuẩn bị72luồng mới/completion cho6module, cùng7biến thể báo cáo có sẵn; bao77SC/32AUT primary. Topic đã có8/8design.md mới và1bản bổ sung Tag; Interaction đã có5/5design.md mới. [Review Topic](topic/REVIEW.md) · [Review Interaction](interaction/REVIEW.md). Chat đã có14/14design.md mới và1bản rà gửi/thu hồi; [Review Chat](chat/REVIEW.md). Tổng27/72luồng mới đã soạn,45luồng TV2 còn lại chưa soạn; user review/runtime tách riêng. Folder rỗng chỉ để làm đích; manifest là inventory bền vì Git không lưu folder rỗng. Giữ nguyên49flow/trạng thái/tài liệu TV1 trong flow-manifest.json, dùng manifest riêng TV2 để không làm sai số tiến độ và các script TV1 hiện có.

## Cách yêu cầu chạy

Ví dụ: “Dùng skill designing-class-diagrams triển khai luồng topic/browse-topic-tag-catalog trong checklist Thành viên2; một design.md đủ gen code và Mermaid/SVG; sau tự review cập nhật checklist, coverage và flow-manifest-tv2.json.” Hoặc yêu cầu chạy toàn module; chỉ đọc fullsource/thiết kế khi bắt đầu từng luồng, không coi lượt inventory này đã hoàn tất phân tích nghiệp vụ.

Topic/Interaction đã có tài liệu; xem review tương ứng trước khi gen phần phụ thuộc điểm mở. Chat đã soạn toàn module; luồng tiếp theo theo thứ tự checklist là Administration. Nếu chạy toàn dự án, chốt nền provider/ownercontracts trước các caller phụ thuộc; thứ tự đề xuất AI provider/vector/moderation→Topic→Interaction→Chat→Administration→Statistics, có thể đổi theo dependency thực tế. Read-only Topic catalog không phải chờ provider AI.

## Chuẩn đầu ra và cập nhật

- Mỗi luồng mới/completion một `<module>/<slug>/design.md` cuối cùng, SVG trong `diagrams/`; không tạo analysis/detail/report3file cho các luồng ngoài báo cáo. UI có client/server class và sequence; internal/system không có client thật ghi N/A với trigger, không bịa screen hoặc public endpoint.
- Đọc FR/US/SC main+mọi E/terminal/GAP, RULE/AUT; kiến trúc/ADR/CD/DB/sourcecode và UI handoff/artboards liên quan. Giữ approvalstatus; cái tên trong UML cũ không chứng minh method hiện đã implement.
- Bao controls/state→typedoperation/owner→DTO/API→query/entity/constructor→transaction/concurrency→failure/postcommit→acceptancecases. Gọi trực tiếp owner ports; không foreignSQL/repository, eventbus/@Async/outbox. Numeric ApiResponse hiện hành; không copy ProblemDetail của bộ cũ.
- Các luồng mới đangplanned, không ghi design.md placeholder. Khi thật sự có output thì thay linkfolder trong checklist/coverage bằng file thực. Render SVG white, authored walkthrough1..N, xem previewdark, audit links/methods/sourcechanges và fullbranchtrace; chỉ[x] khi review kỹ thuật đạt và không còn điểm mở chặn hoàn tất. Userreview và runtime táchriêng.
- Các bộ cũ7variants được[x] theo baselinecũ có bằng chứngcheck, auditADR3mục riêng vẫn[ ]. Không genlại report cũ hay coi đãreadyproduction chỉ vì PROGRESS ghi100%.

## Ranh giới cần giữ

TV2 sở hữu Topic/Follow/Bookmark/Chat/Moderation/AI/Reward, không chuyển Notification/User/Post/Group/Discovery khỏiTV1. Bình luận là PostTV1 dù TV2 còn phần trình bày báo cáo. TrendingTopic/Tag là DiscoveryTV1. AI trả kết quả kỹ thuật và cache/log theo policy; quyết định kiểm duyệt ở caller/Administration. Statistics không querySQL xuyênOwner hay tự viết User.points/Post state trực tiếp. Claim/expiry/seed là systemtrigger khi nguồn quy định, không mỗiAUTmộtjob.

Report4variants giữ nguyên end-to-end queue→view→claim→measures→conclude, không tạo checklistmới tách riêng mỗiSCnội bộ. Appeal4variants (bài bị con người xử lý, bài bị AI tự từ chối, warning, ban) cần thiết kế riêng vì evidence/hệquảđảongược khác nhau. SC dùng chung nhiềuvariant chỉ đượcđếm1lần trongcoverageprimary. AI internaljourneys dùng FR và supplementarySCcaller, không tạo SCnguồn mới.

## Tiến độ sau lượt Topic — 07/12/2026

Topic8/8luồng mới đã soạn/render/tự review và1bổ sung Tag;42SVG/24sequence. Xem [Review Topic](topic/REVIEW.md) trước gen phần có DR. Tại cuối lượt Topic, inventory72luồng mới giữ nguyên với64chưa soạn; tiến độ hiện tại xem lượt Interaction bên dưới; không reset checklist hoặc chạy lại script khởi tạo để ghi đè trạng thái.

## Tiến độ sau lượt Interaction — 07/12/2026

[Review Interaction](interaction/REVIEW.md):5/5luồng đã soạn,22SVG/13sequence,31E/37terminal,52IMP dự kiến. Hai query tích kỹ thuật; ba luồng còn điểm mở giữ chưa tích. Tại cuối lượt Interaction:13/72luồng có tài liệu,59chưa; tiến độ hiện tại xem lượt Chat bên dưới. Tất cả user review/runtime tách riêng; không thay số49TV1 hoặc tự đóng DR của Topic.

## Tiến độ sau lượt Chat — 07/12/2026

[Review Chat](chat/REVIEW.md):14/14luồng mới và1bổsung gửi/thu hồi,65SVG/36sequence,147E/162terminal,143IMP theo từng tài liệu chưa chạy runtime. Lấy link/đổi tên đạt tự review tài liệu;12luồng mới còn GAP giữ chưa tích. TV2 hiện27/72luồng mới đãsoạn,45chưa;5đạt tài liệu và22còn điểm mở, cộng2alignment ngoài72. Không reset manifest hoặc tự đóngGAP nguồn khi gen phần đã rõ.


## Cập nhật Administration — 07/12/2026

Đã viết29 luồng mới/hoàn thiện và4 alignment cho report baseline: [index Administration](administration/README.md), [review](administration/REVIEW.md), [hợp đồng gen code](administration/CONTRACTS.md). Tổng123 SVG (61 class,62 sequence);8 luồng được tick sau tự kiểm tài liệu,21 luồng giữ quyết định nguồn mở. Chưa triển khai runtime, mọi tài liệu chờ người dùng review.

Tiến độ TV2 hiện tại56/72 luồng mới đã có tài liệu,16 luồng chưa viết (AI6,Statistics10);13 đủ điều kiện hoàn tất tài liệu kỹ thuật,43 có quyết định mở. Inventory79 journey/7 legacy không đổi;6 tài liệu alignment bổ sung không tăng số journey. TV1 manifest49 luồng giữ nguyên. Các con số trong phần cập nhật Topic/Interaction/Chat trước đó là snapshot tại thời điểm chạy.


## Cập nhật AI — 07/12/2026

Đã soạn6/6 luồng AI: [index](ai/README.md), [hợp đồng gen code](ai/CONTRACTS.md), [review/GAP](ai/REVIEW.md). Tổng17 SVG gồm7 class diagrams và10 sequence diagrams. Đã kiểm render, authored walkthrough, method/số tham số, link và hash nguồn. Cả6 flow còn quyết định nguồn mở nên giữ [ ] trong checklist; user review pending, runtime false.

Tiến độ TV2 hiện tại62/72 luồng mới đã có tài liệu; còn10 luồng Statistics chưa viết. Có13 luồng đủ điều kiện hoàn tất tài liệu kỹ thuật và49 luồng có quyết định mở. Inventory79 journey/7 legacy và6 tài liệu alignment bổ sung giữ nguyên. Sáu SC-M13-001..006 là supplementary trace, không đổi primary ownership; AUT log003/cache004 thuộc AI, embedding001/002 vẫn Post. Những cập nhật module trước là snapshot lịch sử, không phải tiến độ hiện tại.

## Cập nhật Statistics — 07/12/2026

Đã viết và tự review 10/10 luồng Statistics: 16 class diagrams, 21 sequences, 37 SVG. Xem [index Statistics](statistics/README.md) và [các quyết định còn mở](statistics/REVIEW.md). Mốc hiện tại TV2: 72/72 luồng new/completion đã có tài liệu, 0 luồng chưa viết; 13 luồng có trạng thái verified_documentation và 59 luồng reviewed_with_open_decisions. Inventory vẫn 79 journeys gồm 7 legacy variants; 6 tài liệu alignment không cộng thêm primary journey. Các số đếm ở mục cập nhật trước là lịch sử. Checkbox Statistics giữ mở do GAP/decision chưa chốt; tất cả chờ người dùng review, runtime false.

## Workflow TV1 và TV2 — 07/12/2026

Đã soạn và tự kiểm tĩnh 8/8 nhóm: Account/Content/Group TV1, Topic/Interaction/Chat/Moderation/Reward TV2. Xem [index](workflow/README.md), [CONTRACTS](workflow/CONTRACTS.md), [HANDOFF](workflow/HANDOFF.md), [REVIEW](workflow/REVIEW.md) và [checklist](workflow/CHECKLIST.md). Có42 SVG (15class/27sequence); source GAP và WF-01..07 còn mở, user review pending, runtime false. Đây là lớp tích hợp, không đổi số primary journeys/SC/AUT hoặc đánh hoàn tất Common C1–C6.
