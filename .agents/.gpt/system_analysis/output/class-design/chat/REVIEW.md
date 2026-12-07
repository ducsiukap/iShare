# Review thiết kế module Chat — phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Đã soạn, render và tự review **14/14 luồng mới/completion trong check list**. Bổ sung một design.md rà ADR cho hai luồng gửi/thu hồi có report cũ. Chưa gen application code, chưa chạy nghiệp vụ runtime; tất cả chờ user review.

## 1. Đầu ra và cách đếm

| Tài liệu | Class / sequence / SVG | E / terminal | IMP dự kiến | Điểm mở |
|---|---|---|---|---|
| [Thêm hoặc đề nghị thêm thành viên](add-propose-chat-members/design.md) | 2 / 2 / 4 | 12 / 13 | 9 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-005 |
| [Bật hoặc tắt duyệt thành viên mới](change-chat-approval-policy/design.md) | 2 / 3 / 5 | 10 / 11 | 10 | GAP-SC-M16-001, GAP-SC-M16-004 |
| [Tạo nhóm chat](create-chat-group/design.md) | 2 / 2 / 4 | 9 / 10 | 9 | GAP-SC-M16-001 |
| [Lấy link mời nhóm chat](get-chat-invite-link/design.md) | 2 / 2 / 4 | 6 / 7 | 9 | Đạt tự review tài liệu |
| [Xin gia nhập qua link mời](join-chat-by-invite/design.md) | 2 / 3 / 5 | 11 / 12 | 10 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-005, GAP-SC-M16-006 |
| [Rời nhóm chat](leave-chat-group/design.md) | 2 / 2 / 4 | 8 / 9 | 9 | GAP-SC-M16-001, GAP-SC-M16-003, GAP-SC-M16-005, GAP-SC-M16-006 |
| [Bắt đầu hoặc mở lại cuộc trò chuyện 1-1](open-direct-conversation/design.md) | 2 / 2 / 4 | 7 / 8 | 9 | GAP-SC-M16-001, GAP-SC-M16-005 |
| [Xem cuộc trò chuyện, lịch sử và cập nhật mốc đọc](read-conversation-history/design.md) | 2 / 4 / 6 | 18 / 19 | 11 | GAP-SC-M16-001, GAP-SC-M16-003, GAP-SC-M16-005 |
| [Xử lý Admin nhóm chat không thể khôi phục](recover-unavailable-chat-admin/design.md) | 1 / 1 / 2 | 0 / 0 | 7 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-006 |
| [Xóa Member khỏi nhóm chat](remove-chat-member/design.md) | 2 / 2 / 4 | 6 / 7 | 10 | GAP-SC-M16-001, GAP-SC-M16-003 |
| [Đổi tên nhóm chat](rename-chat-group/design.md) | 2 / 2 / 4 | 8 / 9 | 9 | Đạt tự review tài liệu |
| [Duyệt người chờ vào nhóm chat](review-chat-join-requests/design.md) | 2 / 3 / 5 | 11 / 12 | 10 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-005 |
| [Chuyển quyền Admin nhóm chat](transfer-chat-admin/design.md) | 2 / 2 / 4 | 7 / 8 | 9 | GAP-SC-M16-001, GAP-SC-M16-006 |
| [Xem hộp thư Chat](view-inbox/design.md) | 2 / 2 / 4 | 7 / 8 | 10 | GAP-SC-M16-001, GAP-SC-M16-002, GAP-SC-M16-003 |

[Bổ sung gửi/thu hồi theo ADR](messaging-contract-alignment/design.md) có 2 class+4 sequence/6SVG,27E/29 terminal và 12IMP. Bộ Gemini analysis/detail/report được giữ nguyên; khi gen code đọc bản bổ sung này cùng [CONTRACTS](CONTRACTS.md), không copy Problem Detail/constructor từ report cũ.

Tổng **15 design.md chính + CONTRACTS dùng chung**, **29 class +36 sequence =65 SVG**. Phần 14 luồng mới có 27 class+32 sequence=59SVG,120E/133 terminal,131IMP. Cộng rà hai SC đại diện thành **15 SC/147E/162 terminal**, bao đủ 3AUT của Chat. 143IMP là ca nghiệm thu dự kiến theo từng tài liệu, có các ca nền dùng lại; không phải 143 runtime tests đã pass.

Các luồng UI có class và sequence client/server; lifecycle recovery không có client vì entry thực là owner lifecycle/job. Shared admission/FIFO sequence nằm trong change-chat-approval-policy và được các caller dẫn lại, không phát minh thêm một journey thứ 73.

## 2. Những điều đã xác minh và invariant cần giữ

- FR-M16 v 1.0 đã chốt; US Chờ duyệt, SC v 1.5 Đang soạn. Source có 5 entity cùng enum/helpers; FE ba page còn Placeholder Page. DTO/method/schema/owner ports mới trong thiết kế là đề xuất cần implement, không source đã chạy.
- Chat group độc lập Group M11. Không follow/message-request prerequisite cho 1-1. Mỗi cặp có đúng một cuộc, User locks hai đầu theo ID tăng dần +own pair lookup để serialize creation. New target phải ACTIVE; existing pair vẫn đọc được khi peer BANNED/DEACTIVATED/DELETED. Send existing 1-1 chỉ chặn peer DELETED.
- System ADMIN chỉ bypass Chat flag, không bypass private membership, current Chat Admin, message ownership, cap/rate hoặc BANNED account gate. Chat Admin của nhóm không được dùng Chat khi cờ tắt nếu không là system ADMIN. Giữ icon/count/profile button khi flag OFF.
- Current membership status ACTIVE khác User account ACTIVE. Cap 100 tính mọi current membership còn đó kể cả User BANNED/DEACTIVATED/DELETED; pending không chiếm slot. Tạo nhóm 3–100 distinct gồm creator, nhưng sau leave/kick còn 1/2 vẫn hoạt động,0 không ai gửi được. Không auto-promote như Group Owner.
- Former giữ membership row với LEFT hoặc REMOVED và left At. **Mọi history/snippet/time/inbox-order/unread cho former chỉ lấy sent At < left At**; không chỉ cấm composer rồi vẫn trả futureheader/receipt/code qua API/SSE. Rejoin được toàn lịch sử; không tự reset read-all hoặc xóa marker cũ.
- History/inbox 20 mỗi lần, tải tới đầu/EOF không tổng cap. Direct chưa tin không vào inbox. Group chưa tin và tie-order còn GAP002, không tự dùng created At/greeting để thay nguồn.
- Mốc đọc một người/một cuộc, không lùi; candidate phải thuộc cuộc và có quyền. GET read-only; current mở/render hoặc visible+at End mới POST/read. Hidden/scroll up không đọc thay; send ghi own marker cùng transaction. SEEN dựa bất kỳ người khác sender đã đọc, avatar lại loại sender/viewer: SEEN có thể avatars[]. Chỉ latest có receipt, recalled latest vẫn latest.
- Tin text/emoji≤1000 words;30 tin/60 s cho(sender,cid), strict sent At>now−60 s, đúng 60 giây ra window. Recalled vẫn tính send rate. Recall own sender≤300 s inclusive, quáhạn 403, already recalled 409. DB giữ gốc nhưng HTTP/SSE/snippet/ARIA không lộ, kể cả staff. Không AI/attachments/edit/Block/report/email.
- Admission chung dưới Conversation lock, User locks preplan trước. Member add khi approval ON tạo Proposal; Chat Admin add vào ngay; link join khi ON tạo Join Request. Manualaccept đầy 100 trả 409 giữ pending; **bulk OFF đầy 100 chuyển dư REJECTED**. Hai loại queue UNION theo thời điểm chờ, không separatequota hoặc cap 100 pending.
- Leave/kick required Mute Service.clear For Departure cùng transaction, chỉ per-conversation mute, không global hoặc read marker. Transfer là command riêng: old MEMBER/new ADMIN atomically, chưa leave. Không tự áp ACTIVE-only lên Member nhận quyền.
- Recovery không tự chọn successor. Ownereligibility đúng DELETED/permanent ban hết 90×24 h không appeal/appeal ban rejected; còn khôi phục giữ Admin. Nếuirrecoverable, bỏ Chat Admin và OFF+release khi đang ON. ARCH có Chat Admin Recovery Job, job scan own members rồi hỏi owner, không SQL quét User/ban/appeal.
- Required writes cùng transaction; SSE/popup sau commit. Batch safe identity qua User owner; Notification owns popup/mute/badge. Realtime rechecks current recipient scope, per-viewer re ce ip ts, không broadcast một payload riêng tư cho mọi người. Giữ một shared SSE/tab, không gửi lại writes sau reconnect.

## 3. Sai khác kỹ thuật với đầu ra cũ/ARCH và phương án đã nêu

| Điểm | Thiết kế hiện tại / ảnh hưởng gen code |
|---|---|
| Legacy RFC9457 | Dùng numeric Api Response theo ADR003Q10, HTTP status khớp code; codes nội bộ không thay code số wire. |
| Constructor Message cũ | Source thực Message(content,sent At,is Recalled,conversation,sender),5 args; Conversation 4, Member 6, Join Request 4, Proposal 5. Domain scalar mutators còn phải bổ sung. |
| Lấy link / former header | Đề xuất protected GET `/conversations/{id}/invite-link` bổ sung so với ARCH, cùng Conversation Controller. Former vẫn được header/history tối thiểu nhưng không code; route lấy link riêng reject former. Không tạo/rotate link mới. |
| User picker | Đề xuất User-owner `/users/lookup` +lookup Chat Candidates, page 20/safe mini identity. Chưa có endpoint hiện thực trong checkout. Create/add recheck target; transfer dùng current members, không lookup ACTIVE-only. |
| Hai loại pending | GET join-requests đề xuất projection kind/id cho cả hai loại; commands dùng đúng join-requests hoặc member-proposals path. Chat Pending Repository làown adapter, không JPA entity/table mới. |
| PATCH trùng path | Một handler dispatch Rename Input hoặc Approval Input, không hai Spring mappings trùng verb/path, không entitymassassignment. |
| Delivery source | Chat Realtime Service+common Sse Service và Notification Chat Dispatcher TV1; query recipient fresh sau commit. Không dùng mute để mất tin hoặc trừ badge. |

## 4. GAP nguồn giữ mở

| GAP | Phạm vi chưa chốt / giới hạn phương án |
|---|---|
| GAP-SC-M16-001 | Lỗi ghi/giao, retry/reconnect/replay, tie timestamp, đa thiết bị, quyền/cờ khi stream mở, atomic create. Khóa/transaction/keyset/fresh recipient checks là proposal kỹ thuật, không khẳng định exactly-once hoặc đã giải quyết mọi in-flight revoke. |
| GAP-SC-M16-002 | Group chưa tin, ordering/snippet/time/empty UI và tie. Đề xuất null preview/đặt sau populated +tie key chỉ để review; không coi business đã chốt, không tạo greeting/created At giả. |
| GAP-SC-M16-003 | Marker/receipt cho former, người xem sau rời. Former không được update tới latest toàn cuộc hoặc leak receipt/avatar sau cutoff; không tự đổi định nghĩa latest. |
| GAP-SC-M16-004 | Pending trùng hai loại, direct add khi còn pending, target đổi account lúcchờ, FIFO tie và proposal ởcap 100. Không auto-skip/reject/reset theo một chính sách chưa được duyệt. Manual full và bulk full đã rõ, thiết kế riêng đúng nguồn. |
| GAP-SC-M16-005 | Read-avatar identity và mốc khi rejoin. Dùng User masking, không phục hồi PII/tự reset read-all; giữmốc cũ là proposal bảo toàn dữliệu, không claim nguồn đãchốt hết. |
| GAP-SC-M16-006 | Transfer cho Member irrecoverable, zero-member group/link, race recovery. Không ACTIVE-only restriction/auto-delete/auto-successor tự suy ra. |

Hai luồng **lấy link mời và đổi tên** đạt tự review tài liệu.12 luồng mới còn điểm mở giữ chưa tích; đã soạn đủ đường chính và guard rõ để review/gen phần không phụ thuộc GAP. Bản rà hai luồng cũ cũng giữGAP, không đổi baseline report thànhproduction-ready hoặc tự đóng source.

## 5. Trade-off và thứ tự gen code

1. Conversation lock chung dễ giữcap/role/marker/cutoff nhưng serialize writers trong một cuộc. Lock riêng sender/rate cóthroughput tốt hơn nhưng cần protocol admission/lifecycle/order độc lập. Baseline chọn chung, phải đo SQL/lock thật.
2. Direct pair protocol bằng sorted User locks không thêm pair columns, nhưng cần mọi creator tham gia và own-table pair query. Unique pair key schema hardening mạnh hơn khi có writer mới nhưng là schema delta cần review, không giả source đãcó.
3. Direct required workflow giữ atomic membership+mute/policy+release, đổi lại pending queue lớn có transaction dài. Async release/outbox đòi trạng thái/retry/window mới ngoài ADR, chưa chọn. Batch/loop EOF không được silentlycap tổng.
4. Explicit POST read sau visible/render tránh GET prefetch hoặc SSE delivery đọc thay actor nhưng cần FEvisibility/scroll lifecycle đúng. Serverdeliver=read dễ hơn mà sai FR, không dùng.

Đọc CONTRACTS trước, gen DTO/schema/owner ports và query scopes, rồi direct/create, inbox/history/read, shared admission+queue, membership/admin/lifecycle, messaging/realtime/Notificationintegration. Gen component controls/typed API sau HTTP contract; chạy IMP với Postgre SQL/browser khi cócode. Không chạy module sau bằng scriptkhởi tạo TV2 làm reset tiếnđộ.

## 6. QA và bàn giao

- Render/check 65 SVG: đạt; opaque white, đã xem preview của 15 tài liệu và ảnh cuối realtime/class.
- 36 sequence có auto number+authored walkthrough 1..N: đạt; đã kiểm method declarations/calls.
- Audit 920 links trongdesigns, SHA256 snapshot: không hỏng/khôngdrift.15 SC toàn main/E/terminal đã trace; nguồn FR/US/SC và legacy reports không sửa.
- Chưa application compile, chưa Postgre SQL/browsernghiệpvụ runtime. Các ca IMP là specs; dependency User lookup/eligibility, Notificationintegration và schema cần implement/test thật.
- [Check list](../CHECKLIST.md#tv2--chat), [Manifest](../flow-manifest-tv2.json), [Coverage](../coverage-register-tv2.md). TV2 hiện 27/72 luồng mới đãsoạn,45 chưa;5 luồng đạt tài liệu,22 còn điểm mở. Hai alignment Tag/Chat không tăng 72; TV1 vẫn 49 luồng/manifest riêng.

## 7. Rà dependency cuối

Recovery được điều phối bởi ChatAdminRecoveryWorkflow ở tầng workflow: hỏi UserStateQueryService và SanctionEligibilityService của Administration owner, rồi truyền RecoveryContext nội bộ cho ChatAdminRecoveryService. Chat domain không import Administration tầng cao, User không chứa facade có dependency ngược lên Administration.

ChatQueryService.inbox trả InboxSnapshot của dữ liệu Chat; workflow đọc MuteService của Notification và map thành wire InboxPage. Leave/kick clear mute tại workflow cùng required transaction. ChatRealtimeService/NotificationChatDispatcher cũng được gọi từ workflow sau commit; MessageService không phụ thuộc trực tiếp các dispatcher để tự gửi side effects.

Các thay đổi này đã được đối chiếu lại class/sequence và snapshot nguồn; không sửa tài liệu hoặc source code của User/Notification/Administration trong lượt thiết kế Chat.
