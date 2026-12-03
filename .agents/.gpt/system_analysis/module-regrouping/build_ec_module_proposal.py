"""Build a separate EC ownership proposal from the frozen EC/CD/DB records.

This is a documentation projection. It never rewrites the source model.
Only Python's standard library and the repository Markdown reader are used.
"""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(ROOT / '.agent-instructions/skills/analyzing-entity-classes/tools'))
import mdtab

BASE = ROOT / '.agents/.claude/system_analysis/output/data-model'
OUT = BASE / 'ec/EC-CODE-MODULES.md'
ADR = ROOT / '.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md'
MANIFEST = Path(__file__).with_name('verification.json')

GROUPS = {
    'common': ['AdminLog', 'ModerationLog', 'ConfigSwitch'],
    'user': ['User', 'Profile', 'LoginSession', 'MagicLink', 'ReactivationCode',
             'PolicyVersion', 'PolicyConsent', 'UserWarningStatus'],
    'topic': ['Topic', 'Tag', 'PostTopic', 'PostTag', 'TopicSuggestion',
              'TopicSuggestionFeedback', 'SuggestedTopic', 'ChosenTopic'],
    'post': ['Post', 'Comment', 'PostAttachment', 'PostRevision', 'Poll',
             'PollOption', 'PollSelection', 'Upvote', 'Mention'],
    'interaction': ['Bookmark', 'Follow'],
    'group': ['Group', 'GroupMember', 'GroupJoinRequest', 'GroupJoinBlock'],
    'discovery': ['PostSearchStat', 'PostTrendingStat', 'TopicTrendingStat', 'TagTrendingStat'],
    'notification': ['Notification', 'NotificationEmail', 'NotificationSetting',
                     'CountedUpvoter', 'MutedPost', 'MutedConversation'],
    'chat': ['Conversation', 'ConversationMember', 'Message', 'ChatMemberProposal', 'ChatJoinRequest'],
    'ai': ['AiDecisionLog', 'PostSummary'],
    'administration': ['Report', 'ReportCase', 'ReportEvidence', 'Warning', 'Ban',
                       'Appeal', 'AppealEvidence', 'Banner', 'BannerDismissal', 'Proposal'],
    'statistics': ['Badge', 'EarnedBadge', 'EarnedTitle', 'Leaderboard', 'LeaderboardEntry',
                   'UserStat', 'PostStat', 'CommentStat', 'ReportStat', 'WarningStat',
                   'BanStat', 'AppealStat', 'TopicSuggestionStat'],
}
OWNER = {c: m for m, names in GROUPS.items() for c in names}
NAMES = {
    'common': 'Nền kỹ thuật dùng chung', 'user': 'Tài khoản và hồ sơ',
    'topic': 'Chủ đề, Tag và gán phân loại', 'post': 'Bài viết, bình luận và upvote',
    'interaction': 'Lưu bài và theo dõi', 'group': 'Nhóm cộng đồng',
    'discovery': 'Tìm kiếm, Feed và Trending', 'notification': 'Thông báo',
    'chat': 'Nhắn tin', 'ai': 'Tích hợp và kết quả AI',
    'administration': 'Quản trị và kiểm duyệt', 'statistics': 'Khen thưởng và thống kê',
}
RATIONALE = {
    'common': 'Sở hữu AdminLog, ModerationLog, ConfigSwitch theo ADR-003; cung cấp upload/SSE/SMTP/rate limit/claim. Quyền chỉnh cấu hình và xem log thuộc administration; không tạo thực thể mới cho tiện ích.',
    'user': 'Gộp M01 với hồ sơ M02; chuyển UserWarningStatus từ M08 sang nơi lưu trạng thái tài khoản. User.status vẫn là thuộc tính cũ; lịch sử Warning/Ban thuộc administration. Các module ghi trạng thái qua API của user.',
    'topic': 'Giữ danh mục, liên kết phân loại bài và dữ liệu vòng đời gợi ý Topic của M05. Chỉ chuyển hai lớp Trending sang discovery. AI trả kết quả gợi ý, còn topic quản lý việc gán và phản hồi.',
    'post': 'Gộp bài và bình luận; nhận Upvote từ M12 vì quy tắc vote phụ thuộc nội dung. Nhận Mention từ M01 vì lớp này lưu một lần nhắc trong Post/Comment; discovery chỉ cung cấp tìm người được gợi ý.',
    'interaction': 'Sở hữu Bookmark của M02 và Follow của M07. Không sở hữu Upvote, Mention, MutedPost hay MutedConversation vì chúng có vòng đời và quy tắc khác.',
    'group': 'Giữ bốn lớp của M11. Các trạng thái pre-moderation đã nằm trên Post vẫn ở Post, không tạo một lớp hàng chờ mới. Nhóm cộng đồng độc lập với nhóm chat.',
    'discovery': 'Gộp số liệu tìm kiếm M06, Trending Post M14, Trending Topic/Tag M05. Feed và gợi ý @mention là chức năng truy vấn, không tự sinh thêm thực thể.',
    'notification': 'Giữ thông báo, gộp upvote và cấu hình mute của M07; chuyển Follow ra interaction. NotificationEmail vẫn là bản ghi thông báo có quy tắc nghiệp vụ, dù bộ gửi SMTP/cron được cung cấp bởi common.',
    'chat': 'Giữ năm lớp M16, gồm Conversation cho DM và nhóm chat. Không thêm liên kết Group–Conversation; quy tắc M16 đã tách hai loại nhóm.',
    'ai': 'Giữ AiDecisionLog và PostSummary từ M13. Post.embedding, needsEmbedding và scanScore vẫn thuộc Post; không chuyển từng thuộc tính sang ai. Đề xuất chuyển lớp đo chất lượng TopicSuggestionStat sang statistics.dashboard.',
    'administration': 'Gộp M08, M09, M10 thành bốn sub-package của ADR. Chuyển riêng UserWarningStatus sang user. Chuyển AdminLog, ModerationLog và ConfigSwitch sang common theo ADR-003; administration vẫn kiểm quyền chỉnh cấu hình/xem log.',
    'statistics': 'reward giữ các lớp huy hiệu, danh hiệu và bảng xếp hạng M12; dashboard giữ bảy lớp M15 và nhận TopicSuggestionStat từ M13. Các thuộc tính điểm sẵn có của User/Post/Comment không di chuyển theo chức năng tính điểm.',
}


def package(c):
    m = OWNER[c]
    if m == 'administration':
        part = ('report' if c in {'Report', 'ReportCase', 'ReportEvidence'} else
                'sanction' if c in {'Warning', 'Ban'} else
                'appeal' if c in {'Appeal', 'AppealEvidence'} else 'system')
        return m + '.' + part
    if m == 'statistics':
        return m + ('.reward' if c in {'Badge', 'EarnedBadge', 'EarnedTitle', 'Leaderboard', 'LeaderboardEntry'} else '.dashboard')
    return m


def read(p):
    return p.read_text(encoding='utf-8').replace('\r\n', '\n')


def link(p):
    return os.path.relpath(p, OUT.parent).replace('\\', '/')


def table(headers, rows):
    def cell(value):
        return str(value).replace('|', r'\|').replace('\n', '<br>')
    return ('| ' + ' | '.join(headers) + ' |\n| ' + ' | '.join('---' for _ in headers)
            + ' |\n' + ''.join('| ' + ' | '.join(cell(r.get(h, '—')) for h in headers) + ' |\n' for r in rows) + '\n')


def source_hashes():
    paths = [p for kind in ('ec', 'cd', 'db') for p in (BASE / kind).glob('*.md')
             if re.fullmatch(r'(EC|CD|DB)-(M\d{2}|SYS)\.md', p.name)]
    paths += [BASE / 'conventions.md', ADR]
    return {str(p.relative_to(ROOT)) if p.is_relative_to(ROOT) else str(p):
            hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(paths)}


def inputs():
    e, c, d = [read(BASE / kind / (stem + '-SYS.md'))
               for kind, stem in [('ec', 'EC'), ('cd', 'CD'), ('db', 'DB')]]
    return e, c, d


def build():
    before = source_hashes()
    ec, cd, db = inputs()
    ch, classes = mdtab.table(ec, '2.2')
    ah, attrs = mdtab.table(ec, '2.3')
    rh, rels = mdtab.table(ec, '3.4')
    lh, links = mdtab.table(ec, '3.3')
    assert set(OWNER) == {r['Lớp'] for r in classes}
    assert sum(map(len, GROUPS.values())) == len(OWNER) == 74
    by_class = {r['Lớp']: r for r in classes}
    meanings = {r['ID']: r['Ý nghĩa'] for r in mdtab.table(ec, '7.3')[1]}
    attr_meanings = {(r['Lớp'], r['Thuộc tính'].lstrip('/')): r['Ý nghĩa'] for r in mdtab.table(ec, '7.2')[1]}
    table_by_class = {r['Từ lớp']: r['Bảng'] for r in mdtab.table(db, '1')[1]}
    final = {r['Bảng'] for r in mdtab.table(db, '6.1')[1]}
    removed = {r['Bảng']: r['Lý do'] for r in mdtab.table(db, '5.2')[1]}
    cross = [r for r in rels if OWNER[r['Lớp A']] != OWNER[r['Lớp B']]]
    parts = ['''---
ma_tai_lieu: EC-CODE-MODULES
phien_ban: 0.2
trang_thai: Ownership đã chốt theo ADR-003; góc nhìn phân tích, chưa phải code
ngay: 2026-12-03
nguon: ADR-001 và ADR-003 (Q&A, 2026-12-03); EC-SYS v1.0; CD-SYS v1.0; DB-SYS v1.0
pham_vi: Phân nhóm EC theo module code; đối chiếu CD và DB; không sửa mô hình gốc
---
# Phân chia lớp thực thể theo module code của iShare

<!-- [Vietnamese Doc] Tài liệu theo yêu cầu của người dùng; các bảng dữ liệu được lấy từ mô hình đã chốt. -->

## 1. Mục đích, phạm vi và nguồn đối chiếu

Tài liệu này tạo một góc nhìn EC theo module code của modular monolith, để dùng khi tổ chức package và trình bày báo cáo. Chỉ thay cách nhóm và nhãn sở hữu code. Tên lớp, nhóm lớp, thuộc tính, thuộc tính dẫn xuất, ràng buộc, các đầu quan hệ, bội số, loại quan hệ và mã truy vết đều lấy nguyên từ EC đã chốt. Không trích danh từ lại, không gộp hoặc tách thực thể và không thêm lớp kỹ thuật.

Góc nhìn CODE-MODULES đồng bộ ownership với CD/DB và ADR-003. Giữ nguyên dữ liệu phân tích EC/CD/DB-SYS và Mxx; chỉ đổi nhãn owner code.

''']
    parts.append(table(['Nguồn', 'Vai trò'], [
        {'Nguồn': f'[ADR-001]({link(ADR)})', 'Vai trò': 'Đầu vào kiến trúc đã chốt, cập nhật ADR-003; không là bằng chứng code đã thực thi'},
        {'Nguồn': '[EC-SYS v1.0](EC-SYS.md)', 'Vai trò': 'Nguồn chính của 74 lớp, 280 thuộc tính, 16 lớp liên kết và 146 quan hệ sau hợp nhất'},
        {'Nguồn': '[CD-SYS v1.0](../cd/CD-SYS.md)', 'Vai trò': '74 lớp; 342 dòng thuộc tính có kiểu, 54 enum, 134 thuộc tính đối tượng; 134 quan hệ thành phần–toàn thể và 12 quan hệ giữ nguyên'},
        {'Nguồn': '[DB-SYS v1.0](../db/DB-SYS.md)', 'Vai trò': '74 bảng ứng viên; loại 9, còn 65 bảng và 405 dòng cột trong lược đồ cuối'},
        {'Nguồn': '[Quy ước đã chốt](../conventions.md)', 'Vai trò': 'Giữ quy ước EC → CD → DB, đặc biệt QU-12 về dẫn xuất'},
        {'Nguồn': f'[Module registry]({link(BASE.parent / "registers/module-registry.md")})', 'Vai trò': '16 module BA M01–M16 vẫn dùng để truy vết nguồn yêu cầu'},
    ]))
    parts.append('''Các bảng EC-M01…EC-M16 v1.1 đã được hợp nhất ở EC-SYS. Chọn bản hệ thống làm tập dữ liệu chuẩn để không đưa trở lại các lớp/quan hệ trùng trước hợp nhất. Các mã `FR-Mxx`, `BR-Mxx`, `R-Mxx-nn` vẫn mang mã BA; không đổi chúng sang tên package code.

**Giới hạn xác minh code:** đây là góc nhìn phân tích và ownership; scaffold đã có nhưng chưa chứng minh các module tuân thủ thiết kế này. Không dùng số file nguồn của lần khảo sát cũ làm trạng thái workspace hiện tại.

## 2. Nhận xét kiến trúc và các phương án

### 2.1 Quyết định Q&A cập nhật 2026-12-03

11 module nghiệp vụ + common, workflow kỹ thuật. Common sở hữu ba lớp AdminLog/ModerationLog/ConfigSwitch; không đổi thuộc tính/quan hệ gốc. Entity được tham chiếu xuyên module để Hibernate update tạo FK, chỉ hai chiều khi cần; cascade hạn chế trong module, không xuyên module. Đồ thị entity khác đồ thị gọi service, service vẫn chỉ truy cập dữ liệu owner khác qua service. Không event/outbox/broker và không SQL xuyên module. Xem [ADR-003](../../adr/ADR-003-backend-implementation-decisions.md).

### 2.2 Phương án đã cân nhắc

Owner audit/config ở administration giúp tập trung quản trị nhưng cần cổng đảo chiều; Q&A chọn common để giữ truy cập tầng dưới trực tiếp. Đổi owner không chứng minh hiệu năng tăng. Giữ nguyên mô hình BA SYS/Mxx, chỉ cập nhật góc nhìn CODE-MODULES; không gộp User/Profile hay tái tạo bảng dẫn xuất đã loại.

## 3. Danh sách module code và truy vết BA

Các số quan hệ ngoài dưới đây đếm số quan hệ chạm module, vì vậy cộng cột đó sẽ đếm mỗi quan hệ ngoài hai lần. “Bảng DB cuối” chỉ tính bảng còn tồn tại ở DB-SYS §6.1.

''')
    summary = []
    for m, names in GROUPS.items():
        local = [r for r in rels if OWNER[r['Lớp A']] == m == OWNER[r['Lớp B']]]
        touches = [r for r in cross if m in (OWNER[r['Lớp A']], OWNER[r['Lớp B']])]
        summary.append({'Module': f'[{m}](#ec-code-{m})', 'Tên': NAMES[m],
                        'Lớp': len(names), 'Thuộc tính EC': sum(r['Lớp'] in names for r in attrs),
                        'Quan hệ nội bộ': len(local), 'Quan hệ ngoài': len(touches),
                        'Bảng DB cuối': sum(table_by_class[c] in final for c in names),
                        'Các lớp sở hữu': ', '.join(names) if names else 'Không có lớp nghiệp vụ'})
    parts.append(table(['Module', 'Tên', 'Lớp', 'Thuộc tính EC', 'Quan hệ nội bộ', 'Quan hệ ngoài', 'Bảng DB cuối', 'Các lớp sở hữu'], summary))
    parts.append('**Tổng:** 74 lớp, 280 thuộc tính EC; 47 quan hệ nội bộ + 99 quan hệ xuyên module = 146 quan hệ; 65 bảng DB cuối. Phân nhóm lại không nhằm làm số lớp của mọi module bằng nhau: số lớp không đo được đầy đủ khối lượng code, kiểm thử hoặc độ khó nghiệp vụ.\n\n')
    mapping = []
    for n in range(1, 17):
        old = f'M{n:02d}'
        own = [r for r in classes if r['Sở hữu'] == old]
        destinations = sorted({OWNER[r['Lớp']] for r in own})
        mapping.append({'Module BA': f'[{old}](EC-{old}.md)', 'Lớp sở hữu cũ': len(own),
                        'Đích theo lớp': '; '.join(m + ': ' + ', '.join(r['Lớp'] for r in own if OWNER[r['Lớp']] == m) for m in destinations)})
    parts.append(table(['Module BA', 'Lớp sở hữu cũ', 'Đích theo lớp'], mapping))
    parts.append('''## 4. Các quyết định phân nhóm cần đọc trước

Ownership áp dụng quyết định Q&A/ADR-003, không ghi đè dữ liệu nghiệp vụ MD/DD.

''')
    decisions = [
        ('P-01', 'UserWarningStatus → user; Warning và Ban → administration.sanction', 'Giữ R-M08-16 User 1–1 UserWarningStatus và toàn bộ thuộc tính. Không chép warningCount/level/probationEndsAt sang User; User.status vốn đã chứa trạng thái tài khoản. Administration đề nghị cập nhật qua user.'),
        ('P-02', 'Upvote → post; điểm và huy hiệu → statistics.reward', 'Giữ upvotedAt, R-M12-01/02/03 và ràng buộc một Upvote gắn đúng Post hoặc Comment. User.totalPoints, Post.deductedPoints và mọi thuộc tính tính điểm khác vẫn ở đúng lớp cũ.'),
        ('P-03', 'Bookmark và Follow → interaction', 'Follow đã chốt chỉ có hai đích User hoặc Topic (R-M07-16/17). ADR nói follow post nhưng EC không có quan hệ đó. Không thêm Post vào Follow. MutedPost là tắt thông báo, không tự diễn giải thành Follow Post; muốn thay hành vi phải xử lý yêu cầu riêng.'),
        ('P-04', 'Mention → post; gợi ý @mention → discovery', 'Giữ Mention.notifiedAt và R-M01-06/07/08: người được nhắc và vị trí trong bài/bình luận. Không tạo lớp MentionSuggestion, không xóa quan hệ tới User.'),
        ('P-05', 'TopicSuggestion/Feedback/SuggestedTopic/ChosenTopic → topic', 'AI cung cấp kết quả; dữ liệu gợi ý đã được dùng, trạng thái stale và phản hồi lựa chọn gắn với phân loại. Không chuyển các liên kết này sang ai chỉ vì có AI tham gia.'),
        ('P-06', 'TopicTrendingStat/TagTrendingStat/PostTrendingStat/PostSearchStat → discovery', 'Giữ kế thừa R-M05-15/16, R-M14-01, R-M06-01 và thuộc tính dẫn xuất. PostSearchStat vẫn có ở EC/CD nhưng bảng đã bị loại ở DB.'),
        ('P-07', 'AdminLog/ModerationLog → common theo ADR-003', 'Q&A đã chốt common là owner; administration giữ quyền đọc log và nghiệp vụ quản trị. Giữ riêng hai lớp, mọi quan hệ đích và quyền xem theo FR; không gộp thành AuditLog mới.'),
        ('P-08', 'ConfigSwitch → common; Banner/BannerDismissal/Proposal → administration.system', 'common sở hữu config và cung cấp service; administration kiểm quyền chỉnh. Lời mời vai trò và lượt đóng banner vẫn ở administration. User và các module tầng dưới không gọi trực tiếp administration để đọc config.'),
        ('P-09', 'NotificationEmail và NotificationSetting → notification', 'SMTP/cron ở common là cơ chế gửi, không đổi owner của bản ghi hàng đợi hay cài đặt. Không thêm EmailQueue thay NotificationEmail, không chuyển mute sang interaction/chat.'),
        ('P-10', 'TopicSuggestionStat → statistics.dashboard', 'Lớp tổng hợp đo tỷ lệ được giữ lại phục vụ thống kê; quan hệ phụ thuộc R-M13-04 tới TopicSuggestionFeedback giữ nguyên. Đây là lựa chọn bổ sung chi tiết cho ADR; không phải đổi cách tính hoặc sinh bảng mới.'),
        ('P-11', 'PostSummary/AiDecisionLog → ai; embedding vẫn ở Post', 'Giữ R-M13-01/02/03. Liên kết dữ liệu ai–post không có nghĩa ai service phải gọi trực tiếp post tầng trên. Cần port/adapter hoặc thiết kế mapping khi hiện thực; không đổi mô hình ở bản này.'),
        ('P-12', 'Giữ mọi cặp lớp 1–1 và mọi lớp liên kết', 'User–Profile, User–UserWarningStatus, Post–PostSummary, Appeal–Warning/Ban/ReportCase vẫn là các lớp riêng. Không gộp vì nay cùng module. Group và Conversation không phát sinh quan hệ mới.'),
    ]
    parts.append(table(['Mã đề xuất', 'Phân nhóm', 'Căn cứ, giới hạn và cách bảo toàn'], [
        {'Mã đề xuất': code, 'Phân nhóm': choice, 'Căn cứ, giới hạn và cách bảo toàn': reason}
        for code, choice, reason in decisions]))
    parts.append('''Các nhãn sub-package dưới đây chỉ là nơi đặt lớp: administration.report/sanction/appeal/system và statistics.reward/dashboard. Chúng không làm tăng số module cấp cao nhất. Những module còn lại chưa áp đặt thêm sub-package mà ADR chưa chốt.

## 5. Chi tiết lớp, thuộc tính và quan hệ theo từng module

Ở bảng lớp, cột **Sở hữu** và **Module tham chiếu** giữ nguyên mã BA từ EC-SYS để truy vết. Cột **Sở hữu code** và **Package đề xuất** mới thể hiện cách nhóm của tài liệu này. Các dòng thuộc tính bên dưới giữ nguyên tính chất, căn cứ, ràng buộc, nguồn và ghi chú; thêm cột ý nghĩa từ EC-SYS §7.2. Dấu `/` trong danh sách lớp là thuộc tính dẫn xuất, không phải cú pháp tên thuộc tính mới.

Mỗi thuộc tính được định nghĩa đầy đủ đúng một lần tại module sở hữu code. Lớp ngoài được liệt kê đủ danh sách thuộc tính và trỏ về phần định nghĩa của chủ sở hữu; không tạo bản sao thực thể. Lớp liên kết có “—” ở thuộc tính riêng vẫn được giữ; EC không tự thêm id hay FK cho chúng.

''')
    for i, (m, names) in enumerate(GROUPS.items(), 1):
        local = [r for r in rels if OWNER[r['Lớp A']] == m == OWNER[r['Lớp B']]]
        touches = [r for r in cross if m in (OWNER[r['Lớp A']], OWNER[r['Lớp B']])]
        external = sorted({r[k] for r in touches for k in ('Lớp A', 'Lớp B') if OWNER[r[k]] != m})
        parts.append(f'<a id="ec-code-{m}"></a>\n\n### 5.{i} `{m}` — {NAMES[m]}\n\n{RATIONALE[m]}\n\n')
        parts.append(f'#### 5.{i}.1 Lớp sở hữu\n\n')
        if not names:
            parts.append('Không có lớp thuộc tập EC đã chốt được gán cho module này. Không tạo thêm Upload, SseHub, RateLimit, ClaimQueue hay AuditLog như thực thể. Các tiện ích/cổng kỹ thuật là thành phần code, không phải lớp EC được phát hiện mới.\n\n')
        else:
            parts.append(table(ch + ['Sở hữu code', 'Package đề xuất'], [
                {**by_class[c], 'Sở hữu code': m, 'Package đề xuất': package(c)} for c in names]))
        parts.append(f'#### 5.{i}.2 Thuộc tính của các lớp sở hữu\n\n')
        selected = [r for c in names for r in attrs if r['Lớp'] == c]
        if selected:
            parts.append(table(ah + ['Ý nghĩa'], [{**r, 'Ý nghĩa': attr_meanings[(r['Lớp'], r['Thuộc tính'])]} for r in selected]))
        else:
            parts.append('Không có thuộc tính EC.\n\n')
        parts.append(f'#### 5.{i}.3 Quan hệ nội bộ\n\n')
        if local:
            parts.append(table(rh + ['Ý nghĩa'], [{**r, 'Ý nghĩa': meanings[r['ID']]} for r in local]))
        else:
            parts.append('Không có quan hệ giữa hai lớp cùng thuộc module này trong EC-SYS. Không thêm quan hệ cho đủ sơ đồ.\n\n')
        parts.append(f'#### 5.{i}.4 Lớp ngoài được tham chiếu và quan hệ ngoài\n\n')
        if external:
            parts.append(table(['Lớp ngoài', 'Sở hữu code', 'Toàn bộ thuộc tính EC', 'Định nghĩa đầy đủ'], [
                {'Lớp ngoài': c, 'Sở hữu code': OWNER[c], 'Toàn bộ thuộc tính EC': by_class[c]['Thuộc tính'],
                 'Định nghĩa đầy đủ': f'[{OWNER[c]}](#ec-code-{OWNER[c]})'} for c in external]))
            parts.append(table(['Mã tra', 'Đầu A', 'Đầu B', 'Module ngoài', 'Ý nghĩa'], [
                {'Mã tra': r['ID'], 'Đầu A': f"{r['Lớp A']} ({r['Bội số A']})", 'Đầu B': f"{r['Lớp B']} ({r['Bội số B']})",
                 'Module ngoài': OWNER[r['Lớp B']] if OWNER[r['Lớp A']] == m else OWNER[r['Lớp A']],
                 'Ý nghĩa': meanings[r['ID']]} for r in touches]))
            parts.append('Loại, bên chính, căn cứ và nguồn đầy đủ của các mã này nằm ở [mục 6](#cross-module-relations); không tạo thêm quan hệ khi liệt kê lại ở đây.\n\n')
        else:
            parts.append('Không có quan hệ EC chạm một lớp thuộc module khác. Điều này không kết luận common không có phụ thuộc kỹ thuật từ các module khác.\n\n')
    parts.append('<a id="cross-module-relations"></a>\n\n## 6. Quan hệ xuyên module — danh mục đầy đủ\n\n')
    parts.append('99 quan hệ dưới đây cộng với 47 quan hệ nội bộ ở §5 tạo đúng tập 146 quan hệ của EC-SYS. Mỗi ID xuất hiện một lần trong hai tập chuẩn này; bảng “Mã tra” chỉ là chỉ mục. Cột Module A/B được suy ra từ chủ sở hữu lớp; toàn bộ cột quan hệ gốc được giữ nguyên. Với Kế thừa/Phụ thuộc, dấu “—” ở bội số vẫn được giữ, không đổi thành 1–n. Các quan hệ cùng một cặp lớp nhưng khác vai trò không bị khử trùng.\n\n')
    parts.append(table(rh + ['Module A', 'Module B', 'Ý nghĩa'], [
        {**r, 'Module A': OWNER[r['Lớp A']], 'Module B': OWNER[r['Lớp B']], 'Ý nghĩa': meanings[r['ID']]} for r in cross]))
    pairs = Counter(tuple(sorted([OWNER[r['Lớp A']], OWNER[r['Lớp B']]])) for r in cross)
    parts.append('### 6.1 Số quan hệ theo cặp module\n\nĐây là số cạnh dữ liệu, không phải số lời gọi service hoặc số phụ thuộc import.\n\n')
    parts.append(table(['Module thứ nhất', 'Module thứ hai', 'Số quan hệ EC'], [
        {'Module thứ nhất': a, 'Module thứ hai': b, 'Số quan hệ EC': n} for (a, b), n in sorted(pairs.items())]))
    parts.append('## 7. Bảo toàn 16 lớp liên kết\n\nGiữ nguyên cách tách các quan hệ n–n đã chốt. Không coi cặp liên kết là một thuộc tính FK mới ở EC.\n\n')
    parts.append(table(lh + ['Sở hữu code'], [{**r, 'Sở hữu code': OWNER[r['Lớp liên kết']]} for r in links]))
    parts.append('''## 8. Đối chiếu tiếp sang CD và DB

### 8.1 Phạm vi giữ nguyên qua ba phần

''')
    parts.append(table(['Phần', 'Giữ nguyên', 'Chỉ thay ở góc nhìn module mới'], [
        {'Phần': 'EC', 'Giữ nguyên': '74 lớp, 280 thuộc tính, 16 lớp liên kết, 146 quan hệ; mô tả, nguồn và ràng buộc', 'Chỉ thay ở góc nhìn module mới': 'Nhóm lớp và nhãn owner code; phân loại 47 nội bộ/99 ngoài'},
        {'Phần': 'CD', 'Giữ nguyên': '74 lớp, id, kiểu và null/bắt buộc, 342 dòng thuộc tính, 54 enum, 134 thuộc tính đối tượng, loại/chiều của 146 quan hệ CD', 'Chỉ thay ở góc nhìn module mới': 'Áp cùng owner theo lớp; không dùng lại loại Liên kết ở EC để ghi đè quan hệ đã chuyển ở CD'},
        {'Phần': 'DB', 'Giữ nguyên': '65 bảng cuối, 405 dòng cột, PK/FK, kiểu, null, duy nhất và quyết định loại/giữ dẫn xuất', 'Chỉ thay ở góc nhìn module mới': 'Owner của bảng theo lớp sinh ra; giữ FK xuyên owner, không đổi tên bảng hay chuyển cột giữa bảng'},
    ]))
    parts.append('''Bảng đối chiếu dưới đây chỉ là kiểm kê để triển khai tiếp, không phải tài liệu DB được sửa trong lượt này. Không suy ra 74 lớp EC phải thành 74 bảng lưu trữ. Chín bảng đã bị loại ở DB không được phục hồi chỉ vì đổi chủ sở hữu.

### 8.2 Ánh xạ toàn bộ 74 lớp tới CD và bảng DB

''')
    projection = []
    for m, names in GROUPS.items():
        for name in names:
            old = by_class[name]['Sở hữu']
            t = table_by_class[name]
            projection.append({'Lớp EC/CD': name, 'BA gốc': old, 'Module code': m, 'Package đề xuất': package(name),
                               'CD gốc': f'[{old}](../cd/CD-{old}.md)',
                               'DB ứng viên': t, 'Trạng thái DB cuối': 'Giữ bảng' if t in final else 'Đã loại — không tạo lại'})
    parts.append(table(['Lớp EC/CD', 'BA gốc', 'Module code', 'Package đề xuất', 'CD gốc', 'DB ứng viên', 'Trạng thái DB cuối'], projection))
    parts.append('### 8.3 Chín bảng đã bị loại ở DB\n\nLý do được giữ nguyên từ DB-SYS §5.2. Lớp và thuộc tính phân tích vẫn tồn tại ở EC.\n\n')
    parts.append(table(['Bảng', 'Lý do'], mdtab.table(db, '5.2')[1]))
    parts.append('''### 8.4 Các điểm phải giữ khi trình bày lại báo cáo

- `User` và `Profile` cùng thuộc user nhưng vẫn là hai lớp, hai bảng. Không xóa R-M02-01. `UserWarningStatus` cũng giữ riêng cùng quan hệ R-M08-16.
- `PostSummary` và `AiDecisionLog` vẫn thuộc ai; `Post.embedding`, `Post.needsEmbedding`, `Post.scanScore` vẫn thuộc post. AiDecisionLog.scanScore có ở EC nhưng việc DB đã loại cột tương ứng không phải lý do xóa thuộc tính EC.
- `TopicSuggestionStat` ở statistics.dashboard, `PostSearchStat` ở discovery, các lớp thống kê M15 ở statistics.dashboard vẫn được vẽ trong EC/CD; bảng của chúng đã bị loại tại DB. statistics.dashboard không có bảng lưu mới, dù reward có năm bảng.
- Ba lớp Trending thuộc discovery và ba bảng `topic_trending_stats`, `tag_trending_stats`, `post_trending_stats` vẫn được lưu theo quyết định dẫn xuất đã chốt. Giữ quan hệ kế thừa ở EC/CD và ánh xạ bảng con ở DB.
- `PostTopic`/`PostTag` thuộc topic; FK `post_id` của chúng vẫn trỏ `posts`. post không được đọc trực tiếp repository của topic để gán nhãn; chiều phối hợp API/port cần thiết kế riêng.
- Bảng `posts` giữ cả `group_id` và `group_holder_id`; cột thứ hai được hợp nhất ở DB-SYS MD-15. Không chỉ chép DB-M03 rồi làm mất phần đã bổ sung ở bản hệ thống.
- `users.total_points` vẫn thuộc bảng user và giữ theo MD-18. statistics.reward tính nghiệp vụ điểm nhưng không vì thế sở hữu cột rời khỏi bảng users.
- Không đổi `NotificationEmail` thành `email_queue` chỉ vì ADR dùng thuật ngữ hàng đợi email; tên bảng đã chốt là `notification_emails`. Tương tự không đổi tên lớp audit hoặc tạo bảng claim chung.

## 9. Cách sử dụng và những điểm ADR cần làm rõ

Khi dựng lại sơ đồ phân tích theo code, tạo package theo §3, đặt mỗi lớp đúng một owner, dùng đầy đủ thuộc tính ở §5 và nối lại quan hệ nội bộ/ngoài theo đúng ID ở §5–6. Lớp ngoài chỉ là tham chiếu để đọc sơ đồ, không là một lớp thứ hai. Các hình EC-Mxx/EC-SYS hiện có vẫn phản ánh nhóm BA cũ; bản đề xuất này chưa sinh ảnh nhóm mới. Không gắn nhãn sơ đồ CD/DB là đã cập nhật chỉ từ việc có tài liệu này.

Ví dụ: `Upvote` chuyển nhãn owner M12 → post, giữ `upvotedAt` và ba quan hệ R-M12-01/02/03. Hai quan hệ tới Post/Comment trở thành nội bộ post; quan hệ tới User vẫn xuyên module. Đến DB, bảng vẫn là `upvotes` với các cột/khóa hiện có; không tạo bảng điểm thay cho lượt vote.

Các quyết định kiến trúc tại ADR-003 đã thay thế phần còn mở cũ: common sở hữu ba lớp audit/config, Follow chỉ User/Topic, Mention ở post, TopicSuggestionStat ở statistics.dashboard. Gọi trực tiếp/job, không event/Modulith/outbox và không SQL xuyên module. NFR, batch job và retention chưa có FR vẫn mở; không khẳng định runtime đã được triển khai.

## 10. Kiểm chứng và trạng thái bàn giao

''')
    parts.append(table(['Kiểm tra', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu'], [
        {'Kiểm tra': 'Bao phủ và sở hữu', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu': '74/74 lớp EC xuất hiện một lần ở bảng sở hữu; mỗi lớp một module code; không thiếu/thừa lớp'},
        {'Kiểm tra': 'Thuộc tính', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu': '280/280 dòng thuộc tính gốc bằng nhau theo mọi cột; toàn bộ danh sách thuộc tính của từng lớp được giữ'},
        {'Kiểm tra': 'Quan hệ', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu': '146/146 dòng quan hệ gốc bằng nhau theo mọi cột, gồm ID, hai đầu, bội số, dạng, loại, bên chính, căn cứ và nguồn'},
        {'Kiểm tra': 'Lớp liên kết', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu': '16/16 dòng lớp liên kết giữ nguyên'},
        {'Kiểm tra': 'Truy vết CD/DB', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu': 'Tập lớp CD trùng EC; 74 ánh xạ bảng ứng viên, 65 bảng cuối; 9 bảng loại không phục hồi'},
        {'Kiểm tra': 'Bảo toàn đầu vào', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu': 'SHA-256 của mô hình BA EC/CD/DB gốc và conventions không đổi; ADR được cập nhật trước khi sinh góc nhìn mới'},
        {'Kiểm tra': 'Đường dẫn', 'Kết quả mong đợi và đã đối chiếu khi sinh tài liệu': 'Các liên kết tệp cục bộ tồn tại; anchor module có đích'},
    ]))
    parts.append(f'''Tài liệu do công cụ [build_ec_module_proposal.py]({link(Path(__file__))}) sinh từ các bảng đã chốt, không phải tool check_ec.py thông thường cho một EC-Mxx. Có thể tái kiểm chứng bằng `python .agents/.gpt/system_analysis/module-regrouping/build_ec_module_proposal.py --check` từ gốc repository. Báo cáo đối chiếu và fingerprint đầu vào lưu ở [verification.json]({link(MANIFEST)}).

**Trạng thái:** ownership code 0.2 theo Q&A/ADR-003. Kiểm tra bảo toàn không phải kiểm chứng runtime. Không sửa FR, mô hình BA SYS/Mxx hoặc mã nguồn sản phẩm.
''')
    OUT.write_text(''.join(parts), encoding='utf-8', newline='\n')
    assert source_hashes() == before, 'Source model changed while generating'
    MANIFEST.write_text(json.dumps({'date': '2026-12-03', 'source_sha256': before,
        'output': str(OUT.relative_to(ROOT)), 'counts': {
            'classes': len(classes), 'attributes': len(attrs), 'relationships': len(rels),
            'internal_relationships': len(rels) - len(cross), 'cross_relationships': len(cross),
            'association_classes': len(links), 'final_tables': len(final), 'removed_tables': len(removed)}},
        ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    verify()


def verify():
    ec, cd, db = inputs()
    doc = read(OUT)
    ec_classes = mdtab.table(ec, '2.2')[1]
    class_header = mdtab.table(ec, '2.2')[0]
    attr_header, attrs = mdtab.table(ec, '2.3')
    rel_header, rels = mdtab.table(ec, '3.4')
    original_classes = {r['Lớp']: r for r in ec_classes}
    actual_classes, actual_attrs, actual_rels = [], [], []
    for i, m in enumerate(GROUPS, 1):
        rows = mdtab.table(doc, f'5.{i}.1')[1]
        actual_classes.extend(rows)
        assert [r['Lớp'] for r in rows] == GROUPS[m], ('Owner mismatch', m)
        for r in rows:
            assert {k: r[k] for k in class_header} == original_classes[r['Lớp']], ('Class changed', r['Lớp'])
            assert r['Sở hữu code'] == m and r['Package đề xuất'] == package(r['Lớp'])
        actual_attrs.extend(mdtab.table(doc, f'5.{i}.2')[1])
        internal = mdtab.table(doc, f'5.{i}.3')[1]
        assert all(OWNER[r['Lớp A']] == m == OWNER[r['Lớp B']] for r in internal)
        actual_rels.extend(internal)
    actual_rels.extend(mdtab.table(doc, '6')[1])
    assert len(actual_classes) == len(ec_classes) == 74
    assert len({r['Lớp'] for r in actual_classes}) == 74

    def signatures(rows, headers):
        return Counter(tuple(r[k] for k in headers) for r in rows)

    assert signatures(actual_attrs, attr_header) == signatures(attrs, attr_header), 'Attribute drift'
    assert signatures(actual_rels, rel_header) == signatures(rels, rel_header), 'Relationship drift'
    lh, original_links = mdtab.table(ec, '3.3')
    assert signatures(mdtab.table(doc, '7')[1], lh) == signatures(original_links, lh)
    assert {r['Lớp'] for r in mdtab.table(cd, '1')[1]} == set(OWNER)
    by_class = {r['Từ lớp']: r['Bảng'] for r in mdtab.table(db, '1')[1]}
    final = {r['Bảng'] for r in mdtab.table(db, '6.1')[1]}
    projected = mdtab.table(doc, '8.2')[1]
    assert len(projected) == 74 and len({r['Lớp EC/CD'] for r in projected}) == 74
    for r in projected:
        c = r['Lớp EC/CD']
        assert r['Module code'] == OWNER[c] and r['DB ứng viên'] == by_class[c]
        assert r['Trạng thái DB cuối'] == ('Giữ bảng' if by_class[c] in final else 'Đã loại — không tạo lại')
    assert sum(r['Trạng thái DB cuối'] == 'Giữ bảng' for r in projected) == len(final) == 65
    assert signatures(mdtab.table(doc, '8.3')[1], ['Bảng', 'Lý do']) == signatures(mdtab.table(db, '5.2')[1], ['Bảng', 'Lý do'])
    manifest = json.loads(MANIFEST.read_text(encoding='utf-8'))
    assert source_hashes() == manifest['source_sha256'], 'An input file changed'
    bad_links = []
    for dest in re.findall(r'\]\(([^)]+)\)', doc):
        if dest.startswith('#'):
            if f'id="{dest[1:]}"' not in doc:
                bad_links.append(dest)
        elif not dest.startswith(('https://', 'http://')):
            if not (OUT.parent / dest.split('#')[0]).resolve().exists():
                bad_links.append(dest)
    assert not bad_links, ('Broken links', bad_links)
    print(json.dumps({'result': 'PASS', **manifest['counts'], 'frozen_source_files': len(manifest['source_sha256']),
        'output_lines': len(doc.splitlines()), 'output_bytes': OUT.stat().st_size}, ensure_ascii=False))


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Read-only verification of the existing proposal')
    args = parser.parse_args()
    verify() if args.check else build()
