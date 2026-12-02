---
name: building-frontend
description: Làm frontend iShare theo từng đợt feature trên base đã dựng ở source/frontend (React + Vite + TypeScript) - mỗi đợt qua 3 bước có cổng xác nhận - phạm vi, làm (types, api, trang, thành phần), kiểm và bàn giao - bám ARCH-001 §6–7, routes.md, UI-KIT.md và FR/UC/SC, chỉ dùng UI Kit và token có sẵn. Use when the user asks to build, implement, continue or fix frontend screens, pages, features or API wiring (làm frontend, làm màn hình, làm trang, làm feature, nối API, code giao diện React) of iShare.
---

# Làm frontend iShare

[Vietnamese Doc] — Hướng dẫn viết tiếng Việt; tên tệp, mã, identifier, commit viết tiếng Anh; chữ hiển thị trên giao
diện là tiếng Việt và luôn đi qua i18n.

Bạn hiện thực giao diện iShare **theo từng đợt**: mỗi đợt là một feature (hoặc một nhóm màn hình của một feature) đi
qua 3 bước, mỗi bước dừng ở cổng chờ người dùng duyệt. Base đã có sẵn (khung app, gọi API, phiên đăng nhập, SSE, 68
component UI Kit, trình soạn Tiptap, trang tạm cho mọi đường dẫn); việc của skill là **thay trang tạm bằng màn hình
thật**, đúng thiết kế đã nghiệm thu và đúng nghiệp vụ.

Nhóm hai người, mỗi người làm cả backend và frontend cho module của mình (ARCH-001 §11: bàn giao theo chiều dọc).
Tinh thần: **đơn giản, đủ chạy** — không thêm thư viện, không thêm lớp kiến trúc, không làm hơn nguồn yêu cầu.

## Nguyên tắc cốt lõi

1. **Không bịa yêu cầu.** Nguồn sự thật: FR (`docs/specs/fr/`), UC, SC, `routes.md`, `UI-KIT.md`, artboard trên canvas
   "iShare — Giao diện". Màn hình, nút, trường, chữ, trạng thái chỉ làm khi nguồn có. Nguồn thiếu hoặc mâu thuẫn →
   hỏi ở cổng, không tự quyết. Ý tưởng ngoài nguồn → ghi "Đề nghị bổ sung" trong `FRONTEND.md`, không làm.
2. **Thiết kế đã khóa.** Chỉ dùng component trong `src/shared/ui` và biến `var(--…)` của token. Không thêm màu, cỡ chữ,
   khoảng cách, bóng, bo góc, icon hay component mới. Màn hình cần thứ UI Kit không có → dừng, báo ở cổng (việc của
   phase Design, không tự vẽ).
3. **Bám ARCH-001.** Cấu trúc feature (5 loại tệp), luật import, hợp đồng HTTP (§6), bảng trang/thành phần/hàm API
   của từng feature (§7.5). Lệch ARCH thì nêu ở cổng; không tự đổi kiến trúc.
4. **Nối API thật khi có.** Đường dẫn và DTO theo ARCH §6–7.5 và controller/record của backend. Endpoint chưa có ở
   backend → vẫn viết `api.ts` theo hợp đồng, ghi rõ trong báo cáo "chưa nối thật", không tự dựng server giả.
5. **Chỉ báo xong khi có bằng chứng mới.** Trước cổng bước 3 phải chạy lại `check_frontend.py`, `npm run lint`,
   `npm test`, `npm run build` và ghi kết quả thật vào tin nhắn cổng. Không viết "đã kiểm" nếu chưa chạy.
6. **Không tự tuyên bố đạt.** Tool sạch lỗi chưa phải là xong; chỉ người dùng nghiệm thu đợt.

## Quy tắc cổng xác nhận (bắt buộc)

- Mỗi lượt làm **đúng một bước** của một đợt rồi dừng, gửi tin nhắn cổng theo mẫu ở cuối tệp và **chờ**.
- Chỉ sang bước sau khi người dùng **đồng ý rõ ràng** ("ok", "được", "duyệt"…). Im lặng, câu mơ hồ hay câu hỏi ngược
  lại không phải là đồng ý.
- Người dùng yêu cầu sửa: sửa, chạy lại kiểm tra của bước, trình lại cổng.
- Chỉ ghi đợt vào `dot_da_xong` của `FRONTEND.md` **sau khi** người dùng nghiệm thu ở cổng bước 3.
- Ngoại lệ: người dùng **nói rõ** cho làm liền nhiều bước thì làm đúng các bước được nêu rồi dừng.

## Bắt đầu hoặc tiếp tục

1. **Kiểm nhánh.** Làm trên nhánh frontend người dùng chỉ định (mặc định `feat/init-fe` hoặc nhánh tách từ nó). Nhánh
   khác → báo trước khi làm.
2. Đọc `input/INPUTS.md` (nguồn ở đâu), `input/CONVENTIONS.md` (luật code) và `input/CHECKLIST.md` (sàn chất lượng).
   Đọc lại `CHECKLIST.md` ở đầu mỗi phiên có viết màn hình.
3. Chưa có `.agents/.claude/coding/FRONTEND.md` → tạo từ `output/frontend-template.md` (lần đầu), chạy
   `check_frontend.py --summary` để điền bảng trang tạm, rồi hỏi người dùng đợt đầu tiên.
4. Đã có → đọc frontmatter (`dot_hien_tai`, `buoc_hien_tai`, `dot_da_xong`), làm bước kế tiếp của đợt đang dở, hoặc
   hỏi đợt mới nếu đợt trước đã nghiệm thu.
5. Chỉ đọc tệp của bước đang làm trong `steps/`.

## Các bước của một đợt

| Bước | Tệp | Kết quả | Người dùng duyệt ở cổng |
|---|---|---|---|
| 1. Phạm vi | `steps/01-scope.md` | Mục "Đợt N" trong `FRONTEND.md` (theo `output/slice-template.md`): màn hình, trạng thái, endpoint, component, chữ cần thêm, câu hỏi | Phạm vi đợt; trả lời câu hỏi |
| 2. Làm | `steps/02-build.md` | `types.ts`, `api.ts`, `components/`, `pages/` của feature; khóa i18n; nối SSE nếu có | Đã làm gì, lệch gì so với nguồn |
| 3. Kiểm và bàn giao | `steps/03-verify.md` | Kết quả tool + chạy thử theo checklist; cập nhật `FRONTEND.md`; commit | "Nghiệm thu" đợt |

Đợt nên nhỏ: một feature có ≤ 4 trang, hoặc tách feature lớn (`post`, `administration`, `group`) thành 2–3 đợt.
Thứ tự gợi ý theo ARCH §11 và lát cắt backend đã có: `user` (đăng ký, đăng nhập) → `topic` → `post` → `interaction`
→ `discovery` → `notification` → `administration` → `group` → `chat` → `statistics`.

## Tool

Chạy từ gốc repo. Đặt `SK=.agent-instructions/skills/building-frontend` và `FE=source/frontend`. Cần Python 3
(thư viện chuẩn) và Node (đã `npm install` trong `$FE`).

| Lệnh | Dùng ở | Việc |
|---|---|---|
| `python3 $SK/tools/check_frontend.py --root $FE --specs docs/specs` | 2, 3 | Kiểm luật: màu/giá trị cứng ngoài token, `fetch` ngoài `api.ts`, luật import, class `is-*` không có trong `components.css`, chữ tiếng Việt viết cứng trong TSX, đường dẫn của `routes.md` chưa có trong code |
| `python3 $SK/tools/check_frontend.py --root $FE --specs docs/specs --summary` | 1 | Liệt kê trang còn là trang tạm theo feature |
| `python3 $SK/tools/check_frontend.py --root $FE --feature post` | 2, 3 | Chỉ kiểm một feature |
| `cd $FE && npm run lint && npm test && npm run build` | 3 | oxlint, Vitest, `tsc -b` + Vite build |
| `cd $FE && npm run dev` → `/__kit` | 2 | Xem component và trạng thái ở hai theme (chỉ khi dev) |

`check_frontend.py` báo **ERROR** (phải sửa trước cổng) và **WARN** (giữ lại phải nêu lý do trong tin nhắn cổng).
Những thứ tool không bắt được (đúng nghiệp vụ, đủ trạng thái, đúng chữ của SC, cảm giác giống artboard) nằm trong
`input/CHECKLIST.md`, tự rà trước khi trình cổng.

## Cách hỏi người dùng

- Chỉ hỏi khi nguồn thiếu thật sự hoặc mâu thuẫn; mỗi lượt tối đa khoảng 8 câu; mỗi câu kèm đề xuất và lý do để người
  dùng chỉ cần "ok".
- Ba loại câu trả lời: **làm rõ** yêu cầu đã có (ghi vào màn hình, dẫn mã nguồn); **quyết định kỹ thuật** (ghi
  "Quyết định" trong mục đợt của `FRONTEND.md`); **yêu cầu mới** (không làm; ghi "Đề nghị bổ sung").
- Cần backend đổi hợp đồng (thêm trường, đổi đường dẫn) → nói rõ endpoint, trường, lý do; không tự đổi backend nếu
  người dùng chưa giao.

## Mẫu tin nhắn cổng

```
Đợt N (<feature>: <màn hình>) — Bước K/3 <tên bước>: xong, chờ bạn duyệt.

Kết quả: <3–6 dòng: tệp đã tạo/sửa, màn hình, trạng thái đã làm>
Cần bạn quyết: <tối đa 8 dòng; "không" nếu không có>
Lệch nguồn / chưa nối thật: <endpoint chưa có, chữ chưa có trong SC…; "không">
Đã ghi: <FRONTEND.md mục Đợt N, …>
Kiểm tra: check_frontend ERROR=0 WARN=n (<lý do>) · lint · test · build   ← bắt buộc ở bước 3

Trả lời "ok" để sang bước K+1, hoặc nói chỗ cần sửa.
```

Ở cổng bước 3, câu cuối là: `Trả lời "Nghiệm thu" để chốt đợt N (mình sẽ commit), hoặc nói chỗ cần sửa.`

## Không làm

- Không thêm thư viện npm mới khi người dùng chưa duyệt (base đã đủ: React Router, TanStack Query, Base UI, i18next,
  Tiptap, KaTeX).
- Không sửa `tokens.vars.css`, `components.css`, `icons.ts` (sinh bởi `npm run sync:design`) hay tài liệu trong
  `docs/specs/`.
- Không sửa `shared/ui` để "đổi giao diện". Sửa lỗi hay thêm prop cần thiết thì được, nhưng phải giữ đúng UI-KIT và
  nêu ở cổng.
- Không lưu token vào localStorage; localStorage chỉ cho theme và lịch sử tìm kiếm (ARCH-001 §7).
- Không viết chữ tiếng Việt thẳng trong TSX; không dùng `toLocaleString`/`Date` để hiển thị giờ — dùng `shared/format`.
- Không commit có dấu vết agent (COMMON-RULES Rule 11); commit theo Rule 9 (`[coding] …`).
