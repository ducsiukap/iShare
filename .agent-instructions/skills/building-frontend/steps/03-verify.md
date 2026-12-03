# Bước 3 — Kiểm và bàn giao

[Vietnamese Doc]

**Mục tiêu:** có bằng chứng đợt chạy đúng, ghi tiến độ, commit sau khi người dùng nghiệm thu.

## Làm

1. Chạy (từ gốc repo), ghi kết quả thật:
   ```
   python3 $SK/tools/check_frontend.py --root $FE --specs docs/specs
   cd $FE && npm run lint && npm test && npm run build
   ```
   Có ERROR hoặc lệnh nào hỏng → sửa, chạy lại. WARN còn lại phải có lý do.
2. Rà `input/CHECKLIST.md` từ A tới E trên từng màn hình của đợt. Với mục C (bàn phím), đi thật bằng Tab/Shift+Tab/
   Enter/Esc. Ghi mục chưa đạt kèm lý do.
3. Có backend chạy được → đi luồng chính của từng UC trong đợt với dữ liệu thật (đăng ký, đăng bài…). Không có →
   ghi rõ "chưa chạy với backend".
4. Cập nhật `FRONTEND.md`:
   - mục "Đợt N": kết quả kiểm (số ERROR/WARN, lint, test, build), checklist chưa đạt, còn nợ;
   - bảng tiến độ: trạng thái từng màn hình (`Xong` / `Xong, chưa nối thật` / `Dở`);
   - frontmatter `buoc_hien_tai: 3`.
5. Gửi cổng. Câu cuối: `Trả lời "Nghiệm thu" để chốt đợt N (mình sẽ commit), hoặc nói chỗ cần sửa.`

## Sau khi người dùng nói "Nghiệm thu"

1. Thêm N vào `dot_da_xong`, đặt `buoc_hien_tai: 0`.
2. Commit trên nhánh frontend (Windows: thêm `-c core.autocrlf=true`):
   ```
   git add source/frontend .agents/.claude/coding/FRONTEND.md
   git commit -m "[coding] <Feature>: <màn hình hoặc việc chính>"
   ```
   Không thêm `Co-Authored-By`, link phiên hay chữ ký agent (COMMON-RULES Rule 11).
3. Báo một dòng: đã commit gì, đợt tiếp theo đề xuất.

## Cổng

Gửi theo mẫu cổng của SKILL.md; dòng "Kiểm tra" bắt buộc, lấy từ lần chạy ở mục 1 của bước này.
