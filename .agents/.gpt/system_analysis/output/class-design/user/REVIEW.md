# Review một lượt — module user

[Vietnamese Doc] — cập nhật07/12/2026. Module code `user` có12/12luồng đã có thiết kế. Các bản là tài liệu phục vụ gen code, chưa triển khai hoặc nghiệm thu runtime. Trạng thái user review và quyết định nguồn được theo dõi riêng.


Cập nhật riêng ngày07/12/2026: [đổi mật khẩu khi đã đăng nhập](change-password/design.md) đã được rà lại theo skill (revision2), bổ sung read settings, typed owners/constructors, data.errors theo source và transaction/error trace. Số luồng/sơ đồ của module không đổi; bản này chưa được user review và chưa triển khai code.

Cập nhật riêng ngày07/12/2026: [quên và đặt lại mật khẩu](reset-password/design.md) revision2 đã cụ thể hóa projection/query, typed DTO, constructor và transaction, proof guard sớm, auth epoch và failure path. Giữ2class+3sequence; User đã review07/12/2026; DR-TIME/DR-AUTH-MAIL còn mở, chưa code/runtime.

Cập nhật riêng ngày07/12/2026: [vô hiệu hóa tài khoản](deactivate-account/design.md) revision2 đã rà theo skill: self-only transport, typed owner/query, Group succession và notice cùng transaction, oldSids close sau commit, lifecycle read contract;2class+2sequence,4E/5terminal,18ca acceptance dự kiến. DR-GROUP edge case mở; bản này chờ user review và chưa code/runtime.

## Đợt chi tiết 7 luồng còn lại — chờ bạn review

Đã thực hiện lần lượt và nghỉ30giây giữa các luồng theo yêu cầu. Mỗi luồng giữ một design.md cuối cùng với Mermaid editable và SVG; bổ sung caller/owner/method, DTO, query, constructor/entity mutation, HTTP/result mapping, commit/rollback, race và acceptance dự kiến. Các nhánh từ chối không được vẽ như bước bắt buộc sau hành trình thành công.

| Mở tài liệu | Class | Sequence | Message/sequence | Acceptance dự kiến | Quyết định còn mở |
|---|---:|---:|---|---:|---|
| [Kích hoạt lại tài khoản bằng mã email](reactivate-account/design.md) | 2 | 3 | 11, 14, 33 | 13 | DR-OTP, DR-TIME, DR-AUTH-MAIL |
| [Xem hồ sơ theo quyền người xem](view-profile/design.md) | 2 | 2 | 16, 21 | 13 | Không có quyết định riêng; các handoff giữ dependency đã nêu |
| [Sửa thông tin hồ sơ](edit-profile/design.md) | 2 | 2 | 18, 28 | 12 | DR-BIO-COUNTER |
| [Đổi avatar](change-avatar/design.md) | 2 | 2 | 13, 25 | 12 | DR-ASSET-METADATA, DR-ASSET-FAILURE |
| [Đọc chính sách công khai](read-public-policy/design.md) | 2 | 2 | 16, 10 | 11 | DR-POLICY-CONTENT |
| [Đồng ý lại phiên bản chính sách mới](accept-policy-update/design.md) | 2 | 2 | 21, 16 | 12 | Không có quyết định riêng; các handoff giữ dependency đã nêu |
| [Cảnh báo và xử lý tài khoản hết hạn vô hiệu hóa](account-lifecycle-job/design.md) | 1 | 2 | 18, 41 | 17 | DR-GROUP, DR-PURGE-ASSET, DR-SCHEDULER, DR-FEEDBACK-LINK |

Riêng đợt này: **28SVG = 13class + 15sequence**, 48nhánhE và45terminal rows được giữ truy vết, AUT-M01-002/003 và AUT-M02-001 theo phạm vi đã có. Có90ca IMP/R2 nghiệm thu dự kiến, chưa chạy runtime. Toàn module vẫn54SVG/31sequence, kiểm render/walkthrough đã pass; không dùng số sơ đồ để suy ra endpoint/source đã triển khai.

**Điểm mới cần review kỹ:** [job vòng đời — §4/§11](account-lifecycle-job/design.md) phát hiện TopicSuggestion.author nullable nhưng post FK bắt buộc vẫn có thể nối tới tác giả. DR-FEEDBACK-LINK ghi phương án nullable post cho bản retained-anonymous hoặc anonymous snapshot độc lập; chưa sửa schema/FR và chưa gọi anonymization hoàn chỉnh. Warning cycle marker/email metadata và durable asset cleanup plan cũng là schema đề xuất cần triển khai.

**Thứ tự review gợi ý:** reactivate → view/edit profile → avatar → public policy/accept → lifecycle job. Sau đó xem các hợp đồng chung với login/logout/deactivate: auth epoch, User lock, session-aware SSE closure, Group succession và owner transaction. Các flow có source decision mở vẫn chưa tích hoàn tất; đã soạn/tự review được ghi ngay tại checklist, user review của7bản này đang pending.

## 1. Danh mục tài liệu

| Luồng / mở thiết kế | Nguồn chính | Class | Sequence | Trạng thái |
|---|---|---:|---:|---|
| [Đăng nhập và hoàn tất điều kiện truy cập](login-and-access/design.md) | SC-M01-007 | 2 | 7 | Đã soạn/review kỹ thuật; còn quyết định nguồn |
| [Đăng xuất thiết bị hiện tại](logout/design.md) | SC-M01-014 | 2 | 2 | Đủ tài liệu, tự review kỹ thuật |
| [Đổi mật khẩu khi đã đăng nhập](change-password/design.md) | SC-M01-017 | 2 | 2 | Đủ tài liệu, tự review kỹ thuật |
| [Quên và đặt lại mật khẩu](reset-password/design.md) | SC-M01-018 | 2 | 3 | Đã soạn/review kỹ thuật; còn quyết định nguồn |
| [Vô hiệu hóa tài khoản](deactivate-account/design.md) | SC-M01-022 | 2 | 2 | Đã soạn/review kỹ thuật; còn quyết định nguồn |
| [Kích hoạt lại tài khoản bằng mã email](reactivate-account/design.md) | SC-M01-023 | 2 | 3 | Đã soạn/review kỹ thuật; còn quyết định nguồn |
| [Xem hồ sơ theo quyền người xem](view-profile/design.md) | SC-M02-001 | 2 | 2 | Đủ tài liệu, tự review kỹ thuật |
| [Sửa thông tin hồ sơ](edit-profile/design.md) | SC-M02-003 | 2 | 2 | Đã soạn/review kỹ thuật; còn quyết định nguồn |
| [Đổi avatar](change-avatar/design.md) | SC-M02-004, AUT-M02-001 | 2 | 2 | Đã soạn/review kỹ thuật; còn quyết định nguồn |
| [Đọc chính sách công khai](read-public-policy/design.md) | SC-M01-037 | 2 | 2 | Đã soạn/review kỹ thuật; còn quyết định nguồn |
| [Đồng ý lại phiên bản chính sách mới](accept-policy-update/design.md) | SC-M01-039 | 2 | 2 | Đủ tài liệu, tự review kỹ thuật |
| [Cảnh báo và xử lý tài khoản hết hạn vô hiệu hóa](account-lifecycle-job/design.md) | AUT-M01-002, AUT-M01-003 | 1 | 2 | Đã soạn/review kỹ thuật; còn quyết định nguồn |

Tổng **54 SVG = 23 class diagram + 31 sequence**. 11 luồng có UI có client/server; job nền có một server class và hai server sequence (warning/purge), client N/A. Không tạo UI giả cho scheduler. Có **190 nhánh E và 192 terminal rows SC được truy vết** trong 11 luồng UI, cùng AUT-M01-002/003 của job và AUT-M02-001 trong thay avatar. Riêng lượt mới thêm79E/79 terminal rows; nhánh sửa lỗi quay về main được nối về terminal thực tế.

Đây là phạm vi module code mới theo PLAN-002. Follow/Bookmark thuộc interaction, nội dung thuộc post, badge/danh hiệu thuộc statistics, chat thuộc chat: user chỉ giữ owner API/handoff cần để hoàn tất hành trình. SC-M01-025/034 thuộc các thiết kế post/discovery liên quan theo phân công, không chuyển ownership về user chỉ vì tên nguồn M01.

## 2. Thứ tự đọc gợi ý

Đọc login/logout để nắm phiên và gate; tiếp theo change/reset password; deactivate/reactivate và lifecycle job; sau đó view/edit profile, avatar; cuối cùng public policy/consent. Mỗi bản có nguồn, control→operation→owner, class tĩnh, API/DTO, transaction, sequence authored, toàn bộ E/postconditions, các ca nghiệm thu và QA.

Các ca IMP là tiêu chí cho agent khi code; chưa được thực thi runtime. Chữ ký/migration mới đều là đề xuất triển khai. Không dùng một dòng checklist đã tích để kết luận đã có JWT, owner port, schema hoặc endpoint trong source.

## 3. Các nhóm cần review cùng nhau

| Nhóm | Căn cứ / phạm vi ảnh hưởng | Phương án đã mô tả và phần còn mở |
|---|---|---|
| Login D01–D08 | [Mục12 login](login-and-access/design.md#12-quyết-định-và-phụ-thuộc-cần-review) | Giữ xác nhận bạn đã review; chưa coi đó là câu trả lời cho từng GAP Google/linking/ban/session/API |
| DR-TIME | GAP-SC-M01-004, reset/reactivate và verify trong login | Đề xuất now<sentAt+TTL; đúng15m/1h còn cần chốt; mốc14×24h đã rõ và dùng now>=deadline là hết cửa sổ |
| DR-AUTH-MAIL | GAP-SC-M01-008, email link/OTP | Đề xuất provider call sau transaction tạo proof, delivery result rõ; chưa tự áp queue/retry M07 cho auth mail. PASSWORD_CHANGED và DELETION_WARNING đã thuộc event queue M07 |
| DR-OTP | GAP-SC-M01-005 và request privacy | Mã cũ sau resend/cách gắn fail count chưa chốt. Sai mã phải commit count dù HTTP400. Request code đề xuất generic acknowledgement cùng shape/countdown cho eligible/noneligible, không lộ account bằng null/429 khác biệt |
| DR-BIO-COUNTER | GAP-SC-M02-001 | Save trim/count đã rõ; live counter có trim khoảng trắng tức thời hay không còn mở. Partial PATCH theo ARCH: field vắng giữ, grade null bỏ chọn |
| DR-ASSET-METADATA / FAILURE | Avatar, storage core và lifecycle purge | Source Profile chỉ URL; cần fullStoredFile metadata để delete đúng asset. Đề xuất pending cleanup bền và typed partial outcome khi provider lỗi, không rollback giả sau DB commit |
| DR-PURGE-ASSET | User lifecycle job | Plan tối thiểu bền trước khi xóa Profile metadata; cần review retention/repair khi asset provider chưa xóa xong. Không claim full physical erasure khi còn STORAGE_PENDING |
| DR-GROUP (edge case) | FR-M11-11.01–07/BR26 đã đối chiếu | Normal: Mod thâm niên bổ nhiệm gần nhất → Member tham gia sớm → nhóm một người soft-delete; Owner cũ Member, kể cả Group off/locked; thông báo Owner mới cùng tx. Chỉ còn candidate không đủ điều kiện/thâm niên bằng nhau chưa nói rõ; không hỏi lại toàn bộ luật |
| DR-FEEDBACK-LINK | TopicSuggestion.author nullable nhưng post FK bắt buộc nối tới tác giả | Chưa đủ nếu chỉ null author; đề xuất nullable post cho retained-anonymous hoặc anonymous snapshot riêng. Cần chốt mapping trước nghiệm thu xóa danh tính feedback; giữ feedback graph, không lẫn audit có yêu cầu giữ username |
| DR-SCHEDULER | FR14ngày/24h và ARCH job mỗi phút | Runtime polling/downtime có thể chậm cập nhật DB status; mọi reactivate phải kiểm deadline trực tiếp. Không hứa email tới đúng giây hoặc gửi warning “còn24h” sau khi đã quá hạn |
| DR-POLICY-CONTENT | FR policy, OPEN/TBD nội dung/liên hệ | Endpoint/schema/render đủ thiết kế, nhưng không tự viết câu chữ pháp lý hay email liên hệ thành nội dung đã duyệt |

Các field/schema đề xuất như warning cycle marker, asset metadata/pending plan, unique lower(username), unique consent là việc implementation/migration được nêu cụ thể; không phải cột đã có. User.id/tombstone/username/role giữ khi DELETED, email được giải phóng; upvote giver được anonymize nhưng điểm người nhận giữ. Các service owner phải được triển khai thật, không trả success giả cho downstream chưa có.

## 4. Hợp đồng đã đối chiếu xuyên luồng

- ApiResponse numeric code/status, data luôn có; không string businessCode/ProblemDetail hoặc so message.
- AuthRecord có epoch; cấp phiên mới dùng applyNewAuthIfGeneration, merge profile/access dùng mergeIfEpoch, logout/deactivate dùng clearIfEpoch. Wrapper apply cũ của login phải giữ cùng generation guard, không tồn tại hai engine lưu phiên.
- Endpoint consent canonical là POST /api/v1/me/policy-consent theo ARCH, đã đồng bộ path ở bản login; không giữ song song singular/plural.
- Change password giữ P01/L01; reset revoke tất cả và phát sid mới; deactivate revoke tất cả; logout chỉ một sid. SSE không fan-out logout theo user khi chỉ muốn kết thúc một thiết bị.
- Lifecycle deadline derived từ User.deactivatedAt, không query cột deactivation_ends_at cũ chưa có mapping. OTP không tự thêm expiresAt/isUsed vào ReactivationCode hiện có.
- Policy/AccessDecision không inject lẫn nhau tạo cycle. Consent có kiểm version stale; table publication lock ngắn trong write tx tránh phantom INSERT version mới.
- User/profile queries whitelist fields và gọi owner services; không đọc foreign JPA collections vì entity có relationship. Profile target BANNED khác với viewer BANNED.

## 5. Bộ báo cáo đăng ký đã có

Hai biến thể đăng ký tiếp tục tham chiếu [email registration](../../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_email-registration/detail.md), [Google registration](../../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_google-registration/detail.md) và [common](../../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_common/detail.md), theo yêu cầu không sinh lại đầu ra của các luồng báo cáo.

Đã xác minh Google cũ còn GoogleIdTokenVerifier/POST auth/google, common cũ còn code TOKEN_EXPIRED chuỗi. Khi gen code dùng ADR003 + hợp đồng user hiện tại (backend popup/token localStorage/envelope số), không copy transport cũ. Bộ báo cáo gốc giữ nguyên; rà tương thích toàn bộ legacy baseline là mục checklist riêng, chưa được tuyên bố hoàn tất trong lượt này.

## 6. Bằng chứng và checklist

`Verified 54 Mermaid sources and 54 referenced SVGs.`; `Checked 31 sequences. Updated 0 Markdown files.` Render bằng Mermaid CLI12.2.0, SVG nền trắng, đã preview các contact sheet trên nền tối và kiểm đường dẫn file. Sơ đồ rộng cần mở SVG gốc để zoom; các bảng typed contract đi kèm là một phần thiết kế.

Trong12 luồng user: **4 đủ điều kiện tích hoàn tất tài liệu**, **8 đã có đủ bản để review nhưng còn quyết định nguồn**. Tất cả12 đã soạn và tự review; không có luồng user chỉ còn placeholder hoặc chỉ thư mục rỗng. [Checklist toàn TV1](../CHECKLIST.md) và [manifest](../flow-manifest.json) đã cập nhật, giữ37 luồng module khác chưa soạn.

Không thay FR/US/SC/ADR nguồn, không sửa bộ báo cáo cũ hoặc production code. Các quyết định khi bạn review sẽ cập nhật đúng tài liệu/nhóm nguồn liên quan; không cần đọc lại từng file để tìm cùng một GAP.
