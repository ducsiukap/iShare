"""Map the frozen logical database to the EC/CD code modules, without schema changes."""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[4]
TOOLS = ROOT / '.agent-instructions/skills/designing-database/tools'
sys.path.insert(0, str(TOOLS))
import mdtab
from check_db import load_db, final_schema, REF_RE
from build_schema import puml

BASE = ROOT / '.agents/.claude/system_analysis/output/data-model'
SOURCE = BASE / 'db/DB-SYS.md'
CD = BASE / 'cd/CD-CODE-MODULES.md'
EC = BASE / 'ec/EC-CODE-MODULES.md'
OUT = BASE / 'db/DB-CODE-MODULES.md'
MANIFEST = Path(__file__).with_name('verification-db.json')


def read(p):
    return p.read_text(encoding='utf-8').replace('\r\n', '\n')


def table(headers, rows):
    def cell(h, value):
        value = str(value).replace('|', r'\|').replace('\n', '<br>')
        return '`' + value + '`' if h == 'Kiểu' else value
    return ('| ' + ' | '.join(headers) + ' |\n| ' + ' | '.join('---' for _ in headers)
            + ' |\n' + ''.join('| ' + ' | '.join(cell(h, r.get(h, '—')) for h in headers) + ' |\n' for r in rows) + '\n')


def relative(p):
    return os.path.relpath(p, OUT.parent).replace('\\', '/')


def fingerprints():
    paths = [p for p in BASE.rglob('*') if p.is_file() and p.suffix in {'.md', '.png', '.puml'}
             and p != OUT and not p.name.startswith('DB-CODE-') and '.work' not in p.parts]
    return {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(paths)}


def mapping():
    ec, cd = read(EC), read(CD)
    groups, labels = {}, {}
    for r in mdtab.table(ec, '3')[1]:
        m = re.fullmatch(r'\[([a-z]+)\]\(#ec-code-[a-z]+\)', r['Module']).group(1)
        groups[m], labels[m] = [], r['Tên']
    ec_owner, ec_packages = {}, {}
    for s in mdtab.sections(ec):
        for h, rows in mdtab.tables(s['body']):
            if {'Lớp', 'Sở hữu code', 'Package đề xuất'}.issubset(h):
                for r in rows:
                    assert r['Lớp'] not in ec_owner
                    ec_owner[r['Lớp']], ec_packages[r['Lớp']] = r['Sở hữu code'], r['Package đề xuất']
    owner, packages = {}, {}
    for r in mdtab.table(cd, '1')[1]:
        c, m = r['Lớp'], r['Sở hữu code']
        assert c not in owner and ec_owner[c] == m and ec_packages[c] == r['Package đề xuất']
        owner[c], packages[c] = m, r['Package đề xuất']
        groups[m].append(c)
    assert len(owner) == 74 and owner == ec_owner
    return groups, labels, owner, packages


def flattened(schema):
    return [{'Bảng': name, **{k: (c[k] or '—') for k in ['Cột', 'Kiểu', 'Khóa', 'Null', 'Duy nhất', 'Tham chiếu']}}
            for name, cols in schema for c in cols]


def final_fks(d, schema):
    keys = {(t, c['Cột']) for t, cols in schema for c in cols if 'FK' in c['Khóa']}
    return [r for r in d['rows']['4.2'] if (r['Bảng'], r['Cột']) in keys]


def module_puml(m, table_owner, d, schema):
    own = [(t, cols) for t, cols in schema if table_owner[t] == m]
    if not own:
        return ('@startuml\ntitle DB - ' + m + '\n'
                'rectangle "common: technical ports and utilities\\n0 domain tables" as Scope\n@enduml\n')
    names = {t for t, cols in own}
    external = {REF_RE.match(c['Tham chiếu']).group(1) for t, cols in own for c in cols
                if c['Tham chiếu'] and REF_RE.match(c['Tham chiếu']).group(1) not in names}
    subset = {'rows': {'7.1': [{'Bảng ngoài': t, 'Module sở hữu': table_owner[t]} for t in sorted(external)]}}
    code = puml(subset, own)
    return code.replace('@startuml\n', '@startuml\ntitle DB - ' + m + '\n', 1) + '\n'


def build():
    frozen = fingerprints()
    groups, labels, owner, packages = mapping()
    d = load_db(str(SOURCE))
    text = d['text']
    schema = final_schema(d)
    finals = {t for t, cols in schema}
    rows = flattened(schema)
    candidates = {r['Bảng']: r for r in d['rows']['1']}
    table_owner = {t: owner[r['Từ lớp']] for t, r in candidates.items()}
    removed = {r['Bảng'] for r in d['rows']['5.2']}
    fks = final_fks(d, schema)
    cross = [r for r in fks if table_owner[r['Bảng']] != table_owner[REF_RE.match(r['Tham chiếu']).group(1)]]
    parts = ['''---
module: SYS
ma_tai_lieu: DB-CODE-MODULES
phien_ban: 0.2
trang_thai: Ownership theo Q&A/ADR-003, giữ lược đồ logic đã chốt
ngay: 2026-12-03
nguon: DB-SYS v1.0; CD-SYS v1.0; CD-CODE-MODULES v0.2; EC-CODE-MODULES v0.2
pham_vi: Phân chia chủ sở hữu bảng theo module code, giữ nguyên thiết kế CSDL logic
---
# Thiết kế cơ sở dữ liệu theo module code — iShare

<!-- [Vietnamese Doc] Góc nhìn sở hữu code từ EC/CD; không thay đổi lược đồ hoặc các quyết định DB đã chốt. -->

Tài liệu này tiếp nối [EC theo module code](../ec/EC-CODE-MODULES.md) và [CD theo module code](../cd/CD-CODE-MODULES.md). Module của mỗi bảng được xác định từ lớp sinh ra bảng; tập bảng, cột, quan hệ, khóa và quyết định loại dư thừa lấy nguyên từ [DB-SYS v1.0](DB-SYS.md). Mapping được kiểm tra khớp ở cả EC và CD, không suy chủ sở hữu từ mã R-Mxx hoặc nơi một nghiệp vụ phát sự kiện.

**Kết quả:** 74 bảng ứng viên từ 74 lớp; giữ quyết định loại 9 bảng, còn **65 bảng với 405 cột, 65 khóa chính và 137 khóa ngoại**. Trong 137 FK cuối có **47 FK nội bộ và 90 FK xuyên module**. Một bảng chỉ có một owner; mọi cột và khóa đi cùng bảng, không chuyển từng cột sang module khác.

Đây là bước mapping tiếp theo theo yêu cầu của người dùng, không thiết kế lại nghiệp vụ. Ownership được chốt qua Q&A/ADR-003; đối chiếu cấu trúc dùng CD-SYS đã chốt và kiểm riêng mapping EC/CD mới. Không suy ra mọi chi tiết runtime đã được triển khai.

**Đối chiếu phương án:** chỉ gom DB-Mxx sẽ ngắn hơn nhưng có thể mất phần hợp nhất như posts.group_holder_id (MD-15); tách thành schema PostgreSQL hoặc đổi tên bảng theo module đòi hỏi migration và chỉnh truy vấn/quyền, vượt phạm vi mapping này. Phương án dùng DB-SYS và chỉ thêm owner code được chọn: không đổi thuật toán/truy vấn nên chưa có căn cứ kết luận hiệu năng tăng; cần duy trì bảng mapping nhưng bảo toàn dữ liệu đã chốt. Owner code là trách nhiệm quản lý dữ liệu, không tự cấp quyền đọc/ghi hoặc tạo ranh giới bảo mật trong database.

## 1. Bảng ứng viên và mapping lớp → bảng → module

Giữ đủ 74 dòng ứng viên để truy vết phương pháp. Cột Sở hữu là mã BA gốc; Sở hữu code và Package lớp nguồn thể hiện module mới. Chỉ dòng “Giữ bảng” tồn tại trong lược đồ cuối. Không nhầm bảng ứng viên đã loại với một bảng cần tạo lại.

''']
    parts.append(table(d['head']['1'] + ['Sở hữu code', 'Package lớp nguồn', 'Trạng thái DB cuối'], [
        {**r, 'Sở hữu code': table_owner[r['Bảng']], 'Package lớp nguồn': packages[r['Từ lớp']],
         'Trạng thái DB cuối': 'Giữ bảng' if r['Bảng'] in finals else 'Đã loại — không tạo lại'}
        for r in d['rows']['1']]))
    parts.append('''## 2. Cột và truy vết thuộc tính

### 2.1 Cột từ thuộc tính

Giữ nguyên 342 dòng ở bước chuyển thuộc tính sang cột trước khi loại dư thừa, gồm kiểu PostgreSQL, null, duy nhất, thuộc tính nguồn và ghi chú. Đây chưa phải 405 cột cuối: còn phải thêm khóa ngoại rồi áp các quyết định ở mục 5. Tên cột, độ dài, enum cho phép và null không đổi theo module mới.

''')
    parts.append(table(d['head']['2.1'], d['rows']['2.1']))
    parts.append('''### 2.2 Thuộc tính đối tượng không chuyển trực tiếp

Giữ 134 dòng đã chốt. Không chuyển một List<X> thành cột JSON, không tự tạo thêm xxx_id cho mọi object field: vị trí và tên FK đã được xác định theo quan hệ ở mục 4.2.

''')
    parts.append(table(d['head']['2.2'], d['rows']['2.2']))
    parts.append('''## 3. Quan hệ giữa các bảng ứng viên

Giữ 138 quan hệ bước chuyển bảng: 134 quan hệ thành phần–toàn thể của CD và 4 quan hệ cha–con. 8 quan hệ Phụ thuộc của CD không sinh quan hệ bảng. Sau khi post_search_stats bị loại ở bước 5, còn 137 quan hệ FK trong lược đồ cuối. Các cột Module A/B chỉ phân loại owner mới; Dạng, Xử lý, ID và ghi chú không đổi.

''')
    parts.append(table(d['head']['3'] + ['Module A', 'Module B', 'Trạng thái sau bước 5'], [
        {**r, 'Module A': table_owner[r['Bảng A']], 'Module B': table_owner[r['Bảng B']],
         'Trạng thái sau bước 5': 'Giữ quan hệ' if r['Bảng A'] in finals and r['Bảng B'] in finals else 'Bảng đã bị loại — không sinh FK cuối'}
        for r in d['rows']['3']]))
    parts.append('## 4. Khóa\n\n### 4.1 Khóa chính của bảng ứng viên\n\nGiữ nguyên các quyết định id riêng, khóa kế thừa hoặc không có khóa của bảng ứng viên; lược đồ cuối giữ 65 PK.\n\n')
    parts.append(table(d['head']['4.1'], d['rows']['4.1']))
    parts.append('''### 4.2 Khóa ngoại trước bước loại dư thừa

138 dòng dưới đây giữ nguyên nguồn DB-SYS. Chủ sở hữu FK là module của bảng chứa cột; module của bảng được tham chiếu chỉ sở hữu dữ liệu đích. Một FK xuyên module không cho phép module nguồn truy cập repository của module đích. Danh mục 137 FK còn hiệu lực được phân về từng module ở mục 10.

''')
    parts.append(table(d['head']['4.2'] + ['Module chứa FK', 'Module đích', 'Trạng thái DB cuối'], [
        {**r, 'Module chứa FK': table_owner[r['Bảng']],
         'Module đích': table_owner[REF_RE.match(r['Tham chiếu']).group(1)],
         'Trạng thái DB cuối': 'Giữ FK' if r['Bảng'] in finals else 'Loại cùng bảng'}
        for r in d['rows']['4.2']]))
    parts.append('## 5. Giữ nguyên các quyết định loại dư thừa\n\nKhông xét loại hoặc giữ lại lần nữa chỉ vì hai bảng nay cùng hay khác module. Cách có lại giá trị, nguồn và lý do giữ dưới đây lấy nguyên từ DB-SYS; [QU-12](../conventions.md) vẫn áp dụng.\n\n')
    for num, title in [('5.1','Cột bị loại'),('5.2','Bảng bị loại'),('5.3','Dẫn xuất nhưng giữ lại'),('5.4','Đã xét nhưng không coi là dư thừa')]:
        parts.append(f'### {num} {title}\n\n')
        parts.append(table(*mdtab.table(text, num)))
    parts.append('''## 6. Lược đồ cuối

### 6.1 Bảng và cột

Mục này do build_schema.py dựng từ các bước 1–5; không sửa tay hoặc tự lựa chọn lại cột. Đây là tập 65 bảng / 405 cột dùng làm nguồn cho các bảng theo module ở mục 10. Các trường Khóa, Null, Duy nhất và Tham chiếu giữ nguyên thiết kế logic.

<!-- BEGIN:SCHEMA -->
<!-- END:SCHEMA -->

### 6.2 Sơ đồ quan hệ toàn hệ thống

Đồ thị toàn hệ thống giữ nguyên schema; sơ đồ theo module mới ở mục 10. Không coi các cạnh FK là chiều gọi service.

<!-- BEGIN:DIAGRAM -->
<!-- END:DIAGRAM -->

## 7. Liên module của bản hệ thống

Toàn hệ thống đã bao phủ mọi bảng nên hai bảng mẫu dưới đây không có dòng ngoài hệ thống. Các liên kết giữa module code được liệt kê ở mục 10–11, không tạo lại bảng đích hoặc thêm FK thứ hai.

### 7.1 Bảng của module khác được tham chiếu

''')
    parts.append(table(d['head']['7.1'], d['rows']['7.1']))
    parts.append('### 7.2 Khóa ngoại đề nghị cho bảng của module khác\n\n')
    parts.append(table(d['head']['7.2'], d['rows']['7.2']))
    parts.append('## 8. Quyết định hợp nhất đã chốt\n\nChép nguyên từ DB-SYS. Giữ cả các quyết định MD-08, MD-13…MD-19; mã module BA trong nội dung là dấu vết nguồn, không bị thay bằng tên package code.\n\n')
    parts.append(table(*mdtab.table(text, '8')))
    parts.append('## 9. Câu hỏi về thay đổi mô hình\n\nKhông phát sinh lựa chọn mới về bảng, cột, khóa hoặc loại dư thừa trong lần mapping này. Ownership CODE-MODULES được chốt theo Q&A/ADR-003; lược đồ logic BA giữ nguyên, chưa chứng minh schema runtime.\n\n')
    parts.append(table(d['head']['9'], d['rows']['9']))
    parts.append('## 10. Thiết kế cơ sở dữ liệu theo module code\n\nMỗi bảng cuối xuất hiện đúng một lần trong phần cột theo module. FK nội bộ và FK đi ra được đếm ở module chứa cột; cột FK đi vào chỉ là số tham chiếu từ module khác, không phải thêm khóa.\n\n')
    summary = []
    for m in groups:
        tables = {t for t in finals if table_owner[t] == m}
        outgoing = [r for r in fks if r['Bảng'] in tables]
        incoming = [r for r in cross if table_owner[REF_RE.match(r['Tham chiếu']).group(1)] == m]
        summary.append({'Module': f'[{m}](#db-code-{m})', 'Bảng ứng viên': sum(table_owner[t] == m for t in candidates),
                        'Bảng đã loại': sum(table_owner[t] == m for t in removed), 'Bảng cuối': len(tables),
                        'Cột cuối': sum(r['Bảng'] in tables for r in rows), 'PK': len(tables),
                        'FK ở bảng sở hữu': len(outgoing), 'FK đi vào từ module khác': len(incoming),
                        'Các bảng cuối': ', '.join(sorted(tables)) or 'Không có bảng'})
    parts.append(table(['Module','Bảng ứng viên','Bảng đã loại','Bảng cuối','Cột cuối','PK','FK ở bảng sở hữu','FK đi vào từ module khác','Các bảng cuối'], summary))
    parts.append('**Tổng:** 74 ứng viên − 9 đã loại = 65 bảng cuối; 405 cột; 65 PK; 137 FK = 47 nội bộ + 90 xuyên module. common sở hữu ba bảng audit/config; statistics.dashboard không có bảng lưu riêng, năm bảng statistics đều thuộc reward.\n\n')
    for i, m in enumerate(groups, 1):
        owned = [r for r in d['rows']['1'] if table_owner[r['Bảng']] == m]
        owned_final = {r['Bảng'] for r in owned if r['Bảng'] in finals}
        outgoing = [r for r in fks if r['Bảng'] in owned_final]
        incoming = [r for r in cross if table_owner[REF_RE.match(r['Tham chiếu']).group(1)] == m]
        parts.append(f'<a id="db-code-{m}"></a>\n\n### 10.{i} `{m}` — {labels[m]}\n\n')
        parts.append(f'#### 10.{i}.1 Bảng được gán cho module\n\n')
        if owned:
            parts.append(table(['Bảng','Từ lớp','BA gốc','Package lớp nguồn','Trạng thái'], [
                {'Bảng': r['Bảng'], 'Từ lớp': r['Từ lớp'], 'BA gốc': r['Sở hữu'],
                 'Package lớp nguồn': packages[r['Từ lớp']], 'Trạng thái': 'Giữ bảng' if r['Bảng'] in finals else 'Đã loại — không tạo lại'}
                for r in owned]))
        else:
            parts.append('Không có lớp EC/CD được giao cho common nên không thêm bảng cho tiện ích upload, SSE, claim, SMTP hay cổng audit. Audit/config/email giữ owner đã xác định ở EC/CD.\n\n')
        parts.append(f'#### 10.{i}.2 Đầy đủ cột của các bảng cuối\n\n')
        if owned_final:
            parts.append(table(d['head']['6.1'], [r for r in rows if r['Bảng'] in owned_final]))
        else:
            parts.append('Không có bảng lưu trong lược đồ cuối của module này.\n\n')
        parts.append(f'#### 10.{i}.3 FK tại các bảng module sở hữu\n\n')
        if outgoing:
            parts.append(table(d['head']['4.2'] + ['Module đích','Phạm vi'], [
                {**r, 'Module đích': table_owner[REF_RE.match(r['Tham chiếu']).group(1)],
                 'Phạm vi': 'Nội bộ' if table_owner[REF_RE.match(r['Tham chiếu']).group(1)] == m else 'Xuyên module'}
                for r in outgoing]))
        else:
            parts.append('Không có FK ở bảng sở hữu.\n\n')
        parts.append(f'#### 10.{i}.4 Tham chiếu đi vào từ module khác\n\n')
        if incoming:
            parts.append(table(['Mã tra','Module nguồn','Bảng và cột nguồn','Tham chiếu'], [
                {'Mã tra': r['Từ quan hệ'], 'Module nguồn': table_owner[r['Bảng']],
                 'Bảng và cột nguồn': r['Bảng'] + '.' + r['Cột'], 'Tham chiếu': r['Tham chiếu']}
                for r in incoming]))
        else:
            parts.append('Không có FK từ module khác trỏ vào bảng của module này trong lược đồ hiện tại.\n\n')
        parts.append(f'#### 10.{i}.5 Sơ đồ database của module\n\n')
        parts.append('Bảng sở hữu hiển thị đầy đủ cột cuối và các FK đi ra. Bảng ngoài được tham chiếu chỉ hiện khung kèm stereotype owner; định nghĩa đầy đủ nằm ở module của bảng đó. Các FK đi vào từ module khác xem bảng trên và mục 11.1. Một đường nối mang tên cột FK để phân biệt vai trò.\n\n')
        parts.append(f'![Database module {m}](diagrams/DB-CODE-{m}.png)\n\n[Mã sơ đồ {m}](diagrams/DB-CODE-{m}.puml)\n\n')
    parts.append('''## 11. Truy vết xuyên module và giới hạn của mapping

### 11.1 Toàn bộ 86 FK xuyên module còn hiệu lực

Đây là chỉ mục của các khóa đã có trong mục 4.2 và 10, không phải khóa mới. Sở hữu ở module nguồn không làm thay đổi bảng/cột đích hoặc quyền của người dùng. Các quan hệ cùng cặp bảng nhưng khác vai trò vẫn có cột và ID riêng.

''')
    parts.append(table(d['head']['4.2'] + ['Module nguồn','Module đích'], [
        {**r, 'Module nguồn': table_owner[r['Bảng']], 'Module đích': table_owner[REF_RE.match(r['Tham chiếu']).group(1)]}
        for r in cross]))
    parts.append('''### 11.2 Những điểm cần giữ khi dùng mapping

- `users`, `profiles`, `user_warning_statuses` cùng thuộc user nhưng vẫn là ba bảng riêng. Không gộp các quan hệ 1–1 đã chốt.
- `upvotes` thuộc post; `bookmarks` và `follows` thuộc interaction. Không chuyển users.total_points sang statistics hoặc tạo một bảng điểm mới. FK follows vẫn chỉ có follower, followed_user và topic theo thiết kế cũ; không thêm post_id.
- `mentions` thuộc post; chức năng gợi ý @mention của discovery không sinh thêm bảng. Nhóm cộng đồng vẫn độc lập với conversation của chat.
- `post_topics`, `post_tags` thuộc topic, FK vẫn trỏ posts của post. `posts.group_id` và `posts.group_holder_id` vẫn là cột của posts; group_holder_id là phần bổ sung hợp nhất MD-15, không được mất khi dùng DB-M03 làm tham khảo.
- `ai_decision_logs` và `post_summaries` thuộc ai, còn embedding/needs_embedding/scan_score vẫn ở posts theo thiết kế đã chốt. Không chuyển từng cột sang bảng ai.
- `admin_logs`, `moderation_logs`, `config_switches` thuộc common theo Q&A/ADR-003; administration kiểm quyền chỉnh cấu hình/xem log. Không đổi tên/cột/khóa.
- `notification_emails` thuộc notification dù SMTP/cron dùng common; giữ tên bảng, mọi cột và trạng thái gửi. Không đổi thành email_queue theo thuật ngữ tắt trong ADR.
- discovery giữ đúng ba bảng Trending đã lưu. post_search_stats vẫn bị loại; các bảng thống kê dashboard và topic_suggestion_stats vẫn bị loại. Không suy ra mọi lớp CD đều có bảng lưu ở DB cuối.

### 11.3 Phạm vi thực thi

Tên module/sub-package là nhãn ownership code, không phải yêu cầu tạo PostgreSQL schema, đổi tên bảng, tạo database riêng hoặc bỏ FK xuyên module. Lược đồ logic không đổi. Khi code dùng Hibernate update và association annotation tạo FK, cho phép entity xuyên module, chỉ hai chiều khi cần; không Flyway/script FK riêng mặc định. Không cascade xuyên module; không SQL trực tiếp bảng owner khác. Chính sách xóa theo từng dữ liệu/FR (đặc biệt Post hết 7 ngày chỉ gắn cờ, Comment giữ nội dung). Chưa tạo schema hoặc thay đổi database thực tế. Việc đo hiệu năng, triển khai API/port và kiểm tra ranh giới repository cần được xử lý ở phần code riêng.

## 12. Kiểm chứng và nguồn

Kiểm tra từng cột dữ liệu của các bảng mục 1–5 và các quyết định hợp nhất với DB-SYS; dựng lại mục 6 bằng build_schema.py; đối chiếu 74 lớp và ownership với cả EC/CD code. Lược đồ cuối phải bằng đúng tập 65 bảng và 405 cột gốc, gồm kiểu, khóa, null, duy nhất và đích tham chiếu. Mỗi bảng được gán đúng một owner; không FK nào trỏ bảng đã loại và các cột tham chiếu khớp kiểu.

Kiểm tra chỉ mục module đảm bảo 405 cột và 137 FK cuối đều về đúng chủ sở hữu, không thiếu/thừa khi ghép các module lại. Giữ nguyên 9 bảng bị loại, 74 cột bị loại, 10 dòng dẫn xuất được giữ và 22 dòng đã xét nhưng không dư thừa. Kiểm tra SHA-256 bảo toàn mọi tài liệu và sơ đồ nguồn EC/CD/DB.

''')
    parts.append(f'Công cụ: [build_db_module_view.py]({relative(Path(__file__))}), tham số `--check` để đối chiếu chỉ đọc. [Báo cáo fingerprint và số lượng]({relative(MANIFEST)}). Checker của skill chạy với DB-CODE-MODULES và CD-SYS đã chốt; mapping owner mới được kiểm riêng với CD-CODE-MODULES và EC-CODE-MODULES.\n\n')
    parts.append('Các nguồn liên quan: [DB-SYS](DB-SYS.md), [CD-SYS](../cd/CD-SYS.md), [EC-SYS](../ec/EC-SYS.md), [quy ước đã chốt](../conventions.md), [QA-DB](QA-DB.md).\n\n**Trạng thái:** mapping ownership 0.2 theo Q&A/ADR-003; không khẳng định persistence runtime đã được kiểm thử.\n')
    OUT.write_text(''.join(parts), encoding='utf-8', newline='\n')
    os.environ.pop('PLANTUML_SERVER', None)
    # Use the repository generator to create section 6 and the system ERD, rather than editing them by hand.
    subprocess.run([sys.executable, str(TOOLS/'build_schema.py'), '--db', str(OUT)], check=True)
    for m in groups:
        ok, msgs = mdtab.write_diagram(str(OUT), 'DB-CODE-'+m, module_puml(m, table_owner, d, schema), str(TOOLS))
        for msg in msgs:
            print(msg, flush=True)
        if not ok:
            raise RuntimeError('Failed to render module ' + m)
    assert fingerprints() == frozen, 'An original artifact changed'
    counts = {'candidate_tables': len(candidates), 'removed_tables': len(removed), 'final_tables': len(finals),
              'columns': len(rows), 'primary_keys': sum('PK' in c['Khóa'] for t, cs in schema for c in cs),
              'foreign_keys': len(fks), 'internal_foreign_keys': len(fks)-len(cross),
              'cross_module_foreign_keys': len(cross), 'modules': len(groups), 'diagrams': len(groups)+1}
    MANIFEST.write_text(json.dumps({'date':'2026-12-03','source_sha256':frozen,'counts':counts,
                                    'output':str(OUT.relative_to(ROOT))}, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
    verify()


def verify():
    original, current = load_db(str(SOURCE)), load_db(str(OUT))
    groups, labels, owner, packages = mapping()
    oldtext, newtext = read(SOURCE), read(OUT)
    def signatures(rows, headers):
        return Counter(tuple(r[k] for k in headers) for r in rows)
    for num in ['1','2.1','2.2','3','4.1','4.2','5.1','5.2','5.3','5.4','6.1','7.1','7.2','8','9']:
        header, oldrows = mdtab.table(oldtext, num)
        assert signatures(mdtab.table(newtext,num)[1], header) == signatures(oldrows,header), ('DB drift',num)
    for r in current['rows']['1']:
        c = r['Từ lớp']
        assert r['Sở hữu code'] == owner[c] and r['Package lớp nguồn'] == packages[c]
    assert {r['Từ lớp'] for r in current['rows']['1']} == set(owner)
    schema = final_schema(current)
    assert schema == final_schema(original)
    finals = {t for t,cs in schema}
    table_owner = {r['Bảng']: owner[r['Từ lớp']] for r in current['rows']['1']}
    schema_rows = flattened(schema)
    canonical_fks = final_fks(current,schema)
    module_columns, module_fks, module_candidates = [], [], []
    for i,m in enumerate(groups,1):
        candidates = mdtab.table(newtext,f'10.{i}.1')[1]
        module_candidates.extend(candidates)
        assert all(table_owner[r['Bảng']] == m for r in candidates)
        columns = mdtab.table(newtext,f'10.{i}.2')[1]
        module_columns.extend(columns)
        assert all(table_owner[r['Bảng']] == m for r in columns)
        fks = mdtab.table(newtext,f'10.{i}.3')[1]
        module_fks.extend(fks)
        assert all(table_owner[r['Bảng']] == m for r in fks)
    assert Counter(r['Bảng'] for r in module_candidates) == Counter(r['Bảng'] for r in current['rows']['1'])
    assert signatures(module_columns,current['head']['6.1']) == signatures(schema_rows,current['head']['6.1'])
    assert signatures(module_fks,original['head']['4.2']) == signatures(canonical_fks,original['head']['4.2'])
    final_lookup = {(r['Bảng'],r['Cột']):r for r in schema_rows}
    for r in canonical_fks:
        match = REF_RE.match(r['Tham chiếu'])
        assert match and match.group(1) in finals
        assert final_lookup[(r['Bảng'],r['Cột'])]['Kiểu'] == final_lookup[match.groups()]['Kiểu']
    cross = [r for r in canonical_fks if table_owner[r['Bảng']] != table_owner[REF_RE.match(r['Tham chiếu']).group(1)]]
    assert signatures(mdtab.table(newtext,'11.1')[1],original['head']['4.2']) == signatures(cross,original['head']['4.2'])
    manifest = json.loads(MANIFEST.read_text(encoding='utf-8'))
    assert fingerprints() == manifest['source_sha256'], 'Source fingerprint changed'
    expected = {'DB-CODE-MODULES': puml(current,schema)}
    expected.update({'DB-CODE-'+m:module_puml(m,table_owner,current,schema) for m in groups})
    dimensions = {}
    for docid,code in expected.items():
        src,png = OUT.parent/'diagrams'/(docid+'.puml'), OUT.parent/'diagrams'/(docid+'.png')
        assert read(src).strip() == code.strip(), ('Diagram drift',docid)
        data = png.read_bytes()
        assert data.startswith(b'\x89PNG\r\n\x1a\n') and png.stat().st_mtime + 1 >= src.stat().st_mtime
        assert f'](diagrams/{docid}.png)' in newtext
        dimensions[docid] = struct.unpack('>II',data[16:24])
    for dest in re.findall(r'\]\(([^)]+)\)',newtext):
        if dest.startswith('#'):
            assert f'id="{dest[1:]}"' in newtext, ('Missing anchor',dest)
        elif not dest.startswith(('http://','https://')):
            assert (OUT.parent/dest.split('#')[0]).resolve().exists(), ('Missing file',dest)
    print(json.dumps({'result':'PASS',**manifest['counts'],'frozen_artifacts':len(fingerprints()),
                      'output_lines':len(newtext.splitlines()),'image_sizes':dimensions},ensure_ascii=False),flush=True)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true')
    args = parser.parse_args()
    verify() if args.check else build()
