"""Project the audited EC ownership onto the frozen CD, with local PlantUML diagrams."""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import sys

ROOT = Path(__file__).resolve().parents[4]
TOOLS = ROOT / '.agent-instructions/skills/designing-entity-classes/tools'
sys.path.insert(0, str(TOOLS))
import mdtab
from check_cd import load_cd, type_matches, elem_type
from gen_puml import build as build_puml

BASE = ROOT / '.agents/.claude/system_analysis/output/data-model'
EC_VIEW = BASE / 'ec/EC-CODE-MODULES.md'
CD_SOURCE = BASE / 'cd/CD-SYS.md'
OUT = BASE / 'cd/CD-CODE-MODULES.md'
MANIFEST = Path(__file__).with_name('verification-cd.json')


def read(p):
    return p.read_text(encoding='utf-8').replace('\r\n', '\n')


def table(headers, rows):
    def cell(h, value):
        value = str(value).replace('|', r'\|').replace('\n', '<br>')
        return '`' + value + '`' if h == 'Kiểu' else value
    return ('| ' + ' | '.join(headers) + ' |\n| ' + ' | '.join('---' for _ in headers)
            + ' |\n' + ''.join('| ' + ' | '.join(cell(h, r.get(h, '—')) for h in headers) + ' |\n' for r in rows) + '\n')


def relpath(p):
    return os.path.relpath(p, OUT.parent).replace('\\', '/')


def sources():
    paths = [p for p in BASE.rglob('*') if p.is_file() and p.suffix in {'.md', '.puml', '.png'}
             and p != OUT and not p.name.startswith(('CD-CODE-', 'DB-CODE-')) and '.work' not in p.parts]
    return {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(paths)}


def ownership():
    text = read(EC_VIEW)
    summary = mdtab.table(text, '3')[1]
    groups, labels = {}, {}
    for row in summary:
        match = re.fullmatch(r'\[([a-z]+)\]\(#ec-code-[a-z]+\)', row['Module'])
        assert match, ('Unexpected EC module', row)
        module = match.group(1)
        groups[module], labels[module] = [], row['Tên']
    owner, packages = {}, {}
    for section in mdtab.sections(text):
        for headers, rows in mdtab.tables(section['body']):
            if not {'Lớp', 'Sở hữu code', 'Package đề xuất'}.issubset(headers):
                continue
            for row in rows:
                c, m = row['Lớp'], row['Sở hữu code']
                assert c not in owner and m in groups
                owner[c], packages[c] = m, row['Package đề xuất']
                groups[m].append(c)
    assert len(owner) == 74 and sum(map(len, groups.values())) == 74
    return groups, labels, owner, packages


def model():
    return load_cd(str(CD_SOURCE))


def endpoints(row):
    return ((row['Thành phần'], row['Toàn thể']) if 'Thành phần' in row
            else (row['Lớp'], row['Lớp đích']))


def module_puml(module, groups, owner, d):
    own = set(groups[module])
    relationships = {key: [r for r in d['rows'][key] if own.intersection(endpoints(r))]
                     for key in ('3.1', '3.2')}
    external = {c for key in relationships for r in relationships[key] for c in endpoints(r)} - own
    if not own:
        return ('@startuml\n' + f'title CD - {module}\n' +
                'rectangle "common: technical ports and utilities\\n0 domain entities" as Scope\n@enduml\n')
    selected = {
        'module': module,
        'rows': {
            '1': [{**r, 'Sở hữu': owner[r['Lớp']]} for c in list(groups[module]) + sorted(external)
                  for r in d['rows']['1'] if r['Lớp'] == c],
            '2.1': [r for r in d['rows']['2.1'] if r['Lớp'] in own],
            '2.2': [],
            '3.1': relationships['3.1'], '3.2': relationships['3.2'],
            '4': [r for r in d['rows']['4'] if r['Lớp chứa'] in own],
        },
    }
    code = build_puml(selected)
    code = code.replace('@startuml\n', '@startuml\n' + f'title CD - {module}\n'
                        'skinparam classFontSize 13\n'
                        'skinparam classAttributeFontSize 12\n'
                        'skinparam linetype ortho\n', 1)
    # Relation IDs distinguish multiple roles between the same pair, including Comment self-relations.
    lines = code.splitlines()
    row_iter = iter(relationships['3.1'] + relationships['3.2'])
    for i, line in enumerate(lines):
        if any(symbol in line for symbol in (' o-- ', ' *-- ', ' <|-- ', ' ..> ')):
            lines[i] = line + ' : ' + next(row_iter)['ID']
    return '\n'.join(lines) + '\n'


def render(doc_id, code):
    # This task is local: never let an inherited environment variable send the model to a server.
    os.environ.pop('PLANTUML_SERVER', None)
    ok, msgs = mdtab.write_diagram(str(OUT), doc_id, code, str(TOOLS))
    for msg in msgs:
        print(msg, flush=True)
    if not ok:
        raise RuntimeError('Cannot render ' + doc_id)


def build():
    frozen = sources()
    groups, labels, owner, packages = ownership()
    d = model()
    ec = read(BASE / 'ec/EC-SYS.md')
    eclasses = {r['Lớp']: r for r in mdtab.table(ec, '2.2')[1]}
    erels = {r['ID']: r for r in mdtab.table(ec, '3.4')[1]}
    assert set(eclasses) == set(owner) == {r['Lớp'] for r in d['rows']['1']}
    obj_by_rel = {r['Quan hệ']: r for r in d['rows']['4']}
    all_rels = d['rows']['3.1'] + d['rows']['3.2']
    parts = ['''---
module: SYS
ma_tai_lieu: CD-CODE-MODULES
phien_ban: 0.2
trang_thai: Ownership theo Q&A/ADR-003, giữ dữ liệu CD phân tích
ngay: 2026-12-03
nguon: EC-CODE-MODULES v0.2 (Q&A/ADR-003); EC-SYS v1.0; CD-SYS v1.0
pham_vi: Giữ nguyên thiết kế đã chốt, phân nhóm theo module code của EC
---
# Thiết kế lớp thực thể theo module code — iShare

<!-- [Vietnamese Doc] Giữ nguyên mô hình CD; chỉ bổ sung góc nhìn sở hữu code và chỉ mục theo module. -->

Tài liệu này tiếp nối [bản EC chia theo module code](../ec/EC-CODE-MODULES.md) sau khi người dùng xác nhận đã audit và yêu cầu triển khai CD. Tập lớp và chủ sở hữu code được đọc trực tiếp từ các bảng EC đó; kiểu dữ liệu, tính bắt buộc, ràng buộc, enum, chiều quan hệ và thuộc tính đối tượng được giữ từ [CD-SYS v1.0](CD-SYS.md). Không chọn lại thiết kế theo tên module mới.

**Kết quả bảo toàn:** 74 lớp, 342 dòng thuộc tính đơn có kiểu (280 thuộc tính phân tích + 62 id), 134 thuộc tính đối tượng và 54 enum. Tập 146 quan hệ gồm 133 Kết tập, 1 Hợp thành, 4 Kế thừa, 8 Phụ thuộc. Không thêm lớp, không bỏ lớp thống kê/dẫn xuất, không thêm phương thức hay thuộc tính FK.

Yêu cầu “nguyên vẹn” được thực hiện bằng cách chuyển toàn bộ các trường CD hiện có, gồm cả các thuộc tính được bổ sung khi gộp hệ thống. Không quay lại chép riêng CD-Mxx vì sẽ thiếu thuộc tính được đề nghị cho lớp của module khác. Ownership và frontmatter CODE-MODULES được cập nhật theo Q&A/ADR-003; các bảng phân tích gốc giữ nguyên.

**Cách đọc:** các mục 1–4 là dữ liệu chuẩn toàn hệ thống, mỗi dòng định nghĩa đúng một lần. Mục 5 có ảnh toàn hệ thống; mục 6 chia theo đúng 12 package của EC, kèm toàn bộ trường trực tiếp, lớp cha, quan hệ và ảnh của từng module. Cột Sở hữu giữ mã BA gốc để chạy kiểm tra và truy vết; cột Sở hữu code/Package mới là nơi phân nhóm triển khai.

**Các cách xử lý đã đối chiếu:** (A) chỉ chuyển nội dung CD-Mxx sẽ ngắn hơn nhưng mất phần hợp nhất MD-15 và phân tán enum; (B) chiếu toàn bộ CD-SYS lên mapping EC giữ được thiết kế và kiểm tra từng dòng, được chọn ở đây; (C) đảo chiều object field hoặc gộp lớp để giảm import xuyên module làm thay đổi mô hình, không phù hợp yêu cầu. B không đổi thuật toán hay truy vấn nên chưa có căn cứ nói tăng hiệu năng; đổi lại cần giữ mapping rõ ràng. Các cổng service và kiểm tra quyền theo ADR-003; JPA mapping xuyên module được cho phép, hai chiều chỉ khi cần. Giữ mô hình UML phân tích, không mặc định mọi trường đối tượng vào DTO hay cascade.

## 1. Lớp, định danh và chủ sở hữu

62 lớp giữ id riêng kiểu long; 4 lớp con dùng id kế thừa; 8 lớp thống kê không kế thừa giữ trạng thái Không có id. Không thêm lại id vào lớp con hoặc lớp thống kê chỉ để đồng đều. Mỗi lớp có đúng một chủ sở hữu code giống EC.

''']
    parts.append(table(d['head']['1'] + ['Sở hữu code', 'Package đề xuất'], [
        {**r, 'Sở hữu code': owner[r['Lớp']], 'Package đề xuất': packages[r['Lớp']]}
        for r in d['rows']['1']]))
    parts.append('''## 2. Thuộc tính có kiểu

### 2.1 Thuộc tính đơn, dẫn xuất và định danh

Giữ nguyên cả bảy cột dữ liệu từ CD-SYS. Bắt buộc và Ràng buộc áp dụng đúng theo từng dòng; thuộc tính dẫn xuất vẫn có kiểu. Đặc biệt, Post.embedding giữ float[], dữ liệu JSON Tiptap giữ String và các mốc thời gian giữ Instant theo [quy ước đã xác nhận](../conventions.md). Map và enum không bị giản lược thành String.

''')
    parts.append(table(d['head']['2.1'], d['rows']['2.1']))
    parts.append('''### 2.2 Kiểu liệt kê

54 enum được giữ nguyên tên, mọi giá trị, nơi dùng và nguồn. Đây là kiểu dữ liệu của các trường, không phải thêm 54 thực thể. Cột Module code sử dụng được suy từ kiểu của thuộc tính, gồm cả enum làm khóa Map; không tự chuyển mọi enum vào common và không tạo một bản enum riêng cho mỗi module.

''')
    enum_rows = []
    for r in d['rows']['2.2']:
        modules = sorted({owner[a['Lớp']] for a in d['rows']['2.1']
                          if re.search(r'\b' + re.escape(r['Kiểu']) + r'\b', a['Kiểu'])})
        enum_rows.append({**r, 'Module code sử dụng': ', '.join(modules)})
    parts.append(table(d['head']['2.2'] + ['Module code sử dụng'], enum_rows))
    parts.append('''## 3. Chuẩn hóa quan hệ từ EC sang CD

33 dòng Liên kết của EC đã được chuẩn hóa thành Kết tập theo quyết định CD đã chốt. 100 dòng Kết tập và 1 dòng Hợp thành đã có ở EC giữ nguyên loại và bên chính. 4 Kế thừa và 8 Phụ thuộc được giữ riêng, không sinh object field. Tổng vẫn là 146 quan hệ với đúng các ID của EC; không tạo một quan hệ thứ hai chỉ vì nay hai lớp ở khác module.

Ở CD, thứ tự cột là thành phần–toàn thể; EC dùng A–B. Khi đổi thứ tự cột, bội số vẫn gắn với cùng đầu lớp. Hình thoi ở lớp toàn thể; mũi tên kế thừa chỉ về lớp cha. Thuộc tính đối tượng đặt đúng một lần ở lớp toàn thể, theo tên vai trò và kiểu đã chốt. Hai quan hệ tự thân của Comment giữ hai vai trò replies/repliedTo riêng, không khử trùng theo cặp lớp.

### 3.1 Quan hệ thành phần–toàn thể

134 dòng chuẩn hóa gồm 133 Kết tập và 1 Hợp thành. Bên toàn thể, dạng và bội số dưới đây giữ nguyên CD-SYS; các cột bổ sung chỉ truy vết về EC và owner mới. Trường đối tượng tương ứng được định nghĩa đầy đủ ở mục 4.

''')
    rel_rows = []
    for r in d['rows']['3.1']:
        a, b = endpoints(r)
        e, o = erels[r['ID']], obj_by_rel[r['ID']]
        rel_rows.append({**r, 'Đầu EC gốc': f"{e['Lớp A']} ({e['Bội số A']}) — {e['Lớp B']} ({e['Bội số B']})",
                         'Module thành phần': owner[a], 'Module toàn thể': owner[b],
                         'Phạm vi': 'Nội bộ' if owner[a] == owner[b] else 'Xuyên module',
                         'Trường tương ứng': f"{o['Lớp chứa']}.{o['Thuộc tính']} : {o['Kiểu']}"})
    parts.append(table(d['head']['3.1'] + ['Đầu EC gốc', 'Module thành phần', 'Module toàn thể', 'Phạm vi', 'Trường tương ứng'], rel_rows))
    parts.append('''### 3.2 Quan hệ giữ nguyên

Kế thừa giữ lớp con và lớp cha; Phụ thuộc giữ chiều lớp sử dụng → lớp được sử dụng. Bội số — ở EC không bị đổi thành 1–n. Không thêm object field cho 12 quan hệ này.

''')
    parts.append(table(d['head']['3.2'] + ['Module nguồn', 'Module đích'], [
        {**r, 'Module nguồn': owner[r['Lớp']], 'Module đích': owner[r['Lớp đích']]}
        for r in d['rows']['3.2']]))
    parts.append('''## 4. Thuộc tính đối tượng

134 trường ứng với đúng 134 quan hệ ở mục 3.1. Đây là các trường đã có trong thiết kế, không phải quan hệ mới. Kiểu List<X> được hiển thị nguyên vẹn; không tự thêm field trỏ ngược, không thay thành xxxId, không đổi một tham chiếu thành danh sách do thay module. Module chứa field được xác định bởi lớp chứa, có thể khác module sở hữu kiểu được tham chiếu.

''')
    parts.append(table(d['head']['4'] + ['Module lớp chứa', 'Module kiểu tham chiếu'], [
        {**r, 'Module lớp chứa': owner[r['Lớp chứa']], 'Module kiểu tham chiếu': owner[elem_type(r['Kiểu'])]}
        for r in d['rows']['4']]))
    parts.append('''## 5. Sơ đồ lớp thiết kế toàn hệ thống

Sơ đồ này giữ nguyên đồ thị và toàn bộ thuộc tính/enum của CD-SYS để kiểm tra tính nguyên vẹn. Cách nhóm theo module mới được thể hiện trong mục 6 và các sơ đồ module; không diễn giải các cạnh dữ liệu thành chiều gọi service.

![Sơ đồ lớp thiết kế toàn hệ thống](diagrams/CD-CODE-MODULES.png)

[Mã sơ đồ do tool sinh](diagrams/CD-CODE-MODULES.puml)

## 6. Thiết kế theo từng module code

Toàn bộ hệ thống đã có đủ 74 lớp; không có lớp ngoài hệ thống cần tạo thêm ở mục này. Bảng liên module của mẫu CD-SYS để trống; chi tiết các tham chiếu giữa module code nằm ở từng mục con.

''')
    parts.append(table(['Lớp', 'Module sở hữu', 'Module này dùng thế nào', 'Đề nghị cho module sở hữu'], []))
    summary = []
    for m, names in groups.items():
        own = set(names)
        internal = [r for r in all_rels if set(endpoints(r)).issubset(own)]
        cross = [r for r in all_rels if own.intersection(endpoints(r)) and not set(endpoints(r)).issubset(own)]
        summary.append({'Module': f'[{m}](#cd-code-{m})', 'Lớp': len(own),
                        'Trường đơn/id': sum(r['Lớp'] in own for r in d['rows']['2.1']),
                        'Trường đối tượng': sum(r['Lớp chứa'] in own for r in d['rows']['4']),
                        'Quan hệ nội bộ': len(internal), 'Quan hệ ngoài chạm module': len(cross)})
    parts.append(table(['Module', 'Lớp', 'Trường đơn/id', 'Trường đối tượng', 'Quan hệ nội bộ', 'Quan hệ ngoài chạm module'], summary))
    classes = {r['Lớp']: r for r in d['rows']['1']}

    def field_text(c, objects=False):
        rows = d['rows']['4'] if objects else d['rows']['2.1']
        key = 'Lớp chứa' if objects else 'Lớp'
        return ', '.join('`' + ('/' if r.get('Tính chất') == 'Dẫn xuất' else '') + r['Thuộc tính']
                         + ' : ' + r['Kiểu'] + '`' for r in rows if r[key] == c) or '—'

    for i, (m, names) in enumerate(groups.items(), 1):
        own = set(names)
        touching = [r for r in all_rels if own.intersection(endpoints(r))]
        external = sorted({c for r in touching for c in endpoints(r)} - own)
        parts.append(f'<a id="cd-code-{m}"></a>\n\n### 6.{i} `{m}` — {labels[m]}\n\n')
        if not own:
            parts.append('Giữ đúng EC: common không sở hữu thực thể nghiệp vụ nào trong mô hình hiện tại. Các tiện ích/cổng kỹ thuật không được tự thêm thành lớp thực thể.\n\n')
        else:
            parts.append('Các trường trực tiếp dưới đây đi theo lớp, kể cả field do module BA khác đề nghị và đã hợp nhất tại CD-SYS. Tính bắt buộc, ràng buộc và căn cứ kiểu đọc ở mục 2.1; quy tắc từng object field đọc ở mục 4.\n\n')
            parts.append(table(['Lớp', 'Package', 'id', 'Lớp cha', 'Toàn bộ trường đơn/id trực tiếp', 'Toàn bộ trường đối tượng trực tiếp'], [
                {'Lớp': c, 'Package': packages[c], 'id': classes[c]['id'], 'Lớp cha': classes[c]['Lớp cha'],
                 'Toàn bộ trường đơn/id trực tiếp': field_text(c), 'Toàn bộ trường đối tượng trực tiếp': field_text(c, True)}
                for c in names]))
            for c in names:
                parent = classes[c]['Lớp cha']
                if not mdtab.is_empty(parent):
                    parts.append(f'**{c} kế thừa {parent}** ([định nghĩa lớp cha](#cd-code-{owner[parent]})): dùng lại id và các trường lớp cha; không khai lại chúng thành thuộc tính trực tiếp mới.\n\n')
            used = [r['Kiểu'] for r in enum_rows if m in r['Module code sử dụng'].split(', ')]
            parts.append('**Enum dùng bởi các trường của module:** ' + ', '.join('`' + e + '`' for e in used) + '. Giá trị đầy đủ ở mục 2.2.\n\n' if used else 'Module không trực tiếp dùng enum trong các trường đơn.\n\n')
            parts.append(f'#### 6.{i}.1 Các quan hệ chạm module\n\n')
            parts.append(table(['Mã tra', 'Quan hệ CD', 'Loại', 'Phạm vi', 'Thuộc tính đối tượng'], [
                {'Mã tra': r['ID'],
                 'Quan hệ CD': (f"{r['Thành phần']} ({r['Bội số thành phần']}) — {r['Toàn thể']} ({r['Bội số toàn thể']})"
                                if 'Thành phần' in r else f"{r['Lớp']} → {r['Lớp đích']}"),
                 'Loại': r['Loại'], 'Phạm vi': 'Nội bộ' if len({owner[c] for c in endpoints(r)}) == 1 else 'Xuyên module',
                 'Thuộc tính đối tượng': (f"{obj_by_rel[r['ID']]['Lớp chứa']}.{obj_by_rel[r['ID']]['Thuộc tính']} : {obj_by_rel[r['ID']]['Kiểu']}"
                                         if r['ID'] in obj_by_rel else 'Không sinh field')}
                for r in touching]))
            if external:
                parts.append(f'#### 6.{i}.2 Lớp ngoài được tham chiếu\n\n')
                parts.append('Đây là cùng lớp đã định nghĩa tại owner của nó, không phải bản sao hoặc lớp mới. Sơ đồ module chỉ hiện khung lớp ngoài cho dễ đọc; các bảng dưới đây vẫn ghi đủ các trường trực tiếp của lớp ngoài.\n\n')
                parts.append(table(['Lớp ngoài', 'Sở hữu code', 'Lớp cha', 'Trường đơn/id trực tiếp', 'Trường đối tượng trực tiếp'], [
                    {'Lớp ngoài': c, 'Sở hữu code': f'[{owner[c]}](#cd-code-{owner[c]})', 'Lớp cha': classes[c]['Lớp cha'],
                     'Trường đơn/id trực tiếp': field_text(c), 'Trường đối tượng trực tiếp': field_text(c, True)}
                    for c in external]))
        parts.append(f'#### 6.{i}.3 Sơ đồ module\n\n')
        parts.append('Lớp sở hữu hiển thị đầy đủ trường trực tiếp; lớp ngoài có stereotype tên owner và chỉ hiện khung. Tên kiểu enum giữ ở field, danh sách giá trị xem mục 2.2. Mỗi cạnh ghi mã quan hệ để phân biệt vai trò; một quan hệ ngoài có thể xuất hiện ở hai hình nhưng vẫn chỉ có một định nghĩa chuẩn.\n\n')
        parts.append(f'![Thiết kế module {m}](diagrams/CD-CODE-{m}.png)\n\n[Mã sơ đồ {m}](diagrams/CD-CODE-{m}.puml)\n\n')
    parts.append('''## 7. Các quyết định CD đã chốt được giữ nguyên

Các dòng sau chép từ CD-SYS §7. Mã BA trong nội dung vẫn là dấu vết gốc; bảng phân nhóm mới không làm mất thuộc tính đã hợp nhất, không phục hồi ID quan hệ trùng đã được khử và không tạo lại enum dùng chung.

''')
    parts.append(table(*mdtab.table(read(CD_SOURCE), '7')))
    parts.append('''## 8. Câu hỏi phát sinh về mô hình

Không phát sinh lựa chọn mới về lớp, trường, kiểu hoặc chiều quan hệ trong lần phân nhóm này. Trạng thái CD vẫn là bản nháp để duyệt bản trình bày mới, không tự tuyên bố người dùng đã chốt CD.

''')
    parts.append(table(['Mã', 'Loại', 'Câu hỏi', 'Trả lời', 'Ghi vào'], []))
    parts.append('''## 9. Đối chiếu, giới hạn triển khai và kiểm chứng

### 9.1 Các điểm dễ làm mất dữ liệu khi chuyển module

- Giữ User.bookmarks, notificationSetting, mutedPosts, mutedConversations, earnedBadges ở User dù kiểu của chúng thuộc module khác; giữ Post.postTopics, postTags, summary, groupHolder ở Post. Không chuyển field sang lớp mới để né tham chiếu xuyên module.
- Giữ hai vai trò người dùng của Notification và nhiều vai trò người xử lý trong ReportCase, Appeal, AdminLog; không gộp theo cặp lớp. Giữ cả replies và repliedTo của Comment.
- User–Profile, User–UserWarningStatus và các cặp 1–1 khác vẫn là hai lớp sau khi chung owner. Không gộp thành User lớn hơn.
- Follow chỉ tham chiếu User/Topic; không tự thêm Post theo câu còn lệch ở ADR. Mention thuộc post theo EC, còn gợi ý @mention là truy vấn của discovery.
- Mọi lớp thống kê và mọi trường dẫn xuất còn nguyên ở CD, kể cả khi DB đã quyết định không lưu. Không lấy kết quả loại dư thừa DB để xóa trường ở CD.
- common sở hữu AdminLog, ModerationLog, ConfigSwitch theo Q&A/ADR-003. Entity có thể ánh xạ xuyên module và có chiều ngược khi cần; không mặc định mọi UML object field thành DTO/JPA association. Service không được dùng graph entity để vượt owner; không cascade xuyên module.

### 9.2 Giới hạn giữa thiết kế lớp và code modular monolith

Giữ các object field phân tích. Theo ADR-003, entity có thể ánh xạ xuyên module/hai chiều khi cần; vòng persistence không bị coi là vòng gọi nghiệp vụ. Service vẫn đọc/ghi qua owner service, không trả entity trong DTO, không cascade xuyên module. Danh sách chiều ngược và mapping cụ thể cần chốt theo use case, không tự biến mọi field UML thành JPA association.

Việc phân nhóm không tự cấp quyền đọc trường nhạy cảm hay quyền ghi dữ liệu của module khác. Ràng buộc nội dung private, trạng thái ban/warn, quyền xem nhật ký và quy tắc thay đổi dữ liệu vẫn theo FR. Các bảng thuộc tính không phải DTO công khai cho frontend.

### 9.3 Kiểm chứng tự động

Các kiểm tra gồm: so sánh đầy đủ từng cột của 74 lớp, 342 trường đơn, 54 enum, 134 quan hệ thành phần–toàn thể, 12 quan hệ giữ nguyên, 134 trường đối tượng với CD-SYS; kiểm tra mapping với EC-CODE-MODULES; đối chiếu 280 thuộc tính và toàn bộ 146 ID, hai đầu, bội số, loại của EC. Mỗi quan hệ thành phần–toàn thể có đúng một field ở bên toàn thể; Kế thừa/Phụ thuộc không sinh field. Hai quan hệ tự thân Comment được đối chiếu theo vai trò gốc.

Sơ đồ do tool sinh từ các bảng, render bằng Java/PlantUML cục bộ; không gửi dữ liệu đến dịch vụ ngoài. Các tệp gốc EC/CD/DB, quy ước và sơ đồ cũ được kiểm tra SHA-256 trước/sau. Chỉ đồng bộ ownership CODE-MODULES; không sửa DB-SYS, FR hoặc mã nguồn sản phẩm.

''')
    parts.append(f'Công cụ tái kiểm chứng: [build_cd_module_view.py]({relpath(Path(__file__))}) với tham số `--check`. [Báo cáo fingerprint và số lượng]({relpath(MANIFEST)}). Kiểm tra cơ học của skill: `python .agent-instructions/skills/designing-entity-classes/tools/check_cd.py --cd .agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md --system --final --ec .agents/.claude/system_analysis/output/data-model/ec/EC-SYS.md`.\n\n')
    parts.append('Kiểu mở rộng float[] và Map<…> có thể tạo WARN trong checker cũ; giữ theo QU-04 đã chốt, không đổi kiểu để làm hết WARN. Đây là cảnh báo kiểu đã có, không phải dữ liệu mới phát sinh từ việc chia module.\n')
    OUT.write_text(''.join(parts), encoding='utf-8', newline='\n')
    render('CD-CODE-MODULES', build_puml(load_cd(str(OUT))))
    for m in groups:
        render('CD-CODE-' + m, module_puml(m, groups, owner, d))
    assert sources() == frozen, 'An original artifact changed'
    MANIFEST.write_text(json.dumps({'date': '2026-12-03', 'source_sha256': frozen,
        'output': str(OUT.relative_to(ROOT)), 'counts': {'classes': 74, 'scalar_fields': 342,
            'object_fields': 134, 'enum_types': 54, 'relationships': 146,
            'internal_relationships': 47, 'cross_relationships': 99,
            'composition': 1, 'aggregation': 133, 'inheritance': 4, 'dependency': 8, 'diagrams': 13}},
        ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    verify()


def verify():
    groups, labels, owner, packages = ownership()
    original = model()
    current = load_cd(str(OUT))
    for section in ('1', '2.1', '2.2', '3.1', '3.2', '4'):
        headers = original['head'][section]
        sig = lambda rows: Counter(tuple(r[k] for k in headers) for r in rows)
        assert sig(original['rows'][section]) == sig(current['rows'][section]), ('CD drift', section)
    for r in current['rows']['1']:
        assert r['Sở hữu code'] == owner[r['Lớp']] and r['Package đề xuất'] == packages[r['Lớp']]
    classes = {r['Lớp'] for r in current['rows']['1']}
    assert classes == set(owner)
    ec = read(BASE / 'ec/EC-SYS.md')
    erels = {r['ID']: r for r in mdtab.table(ec, '3.4')[1]}
    ecattrs = {(r['Lớp'], r['Thuộc tính']): r for r in mdtab.table(ec, '2.3')[1]}
    actualattrs = {(r['Lớp'], r['Thuộc tính']): r for r in current['rows']['2.1'] if r['Thuộc tính'] != 'id'}
    assert actualattrs.keys() == ecattrs.keys()
    assert all(r['Tính chất'] == ecattrs[k]['Tính chất'] for k, r in actualattrs.items())
    crels = {r['ID']: r for s in ('3.1', '3.2') for r in current['rows'][s]}
    assert crels.keys() == erels.keys()
    objects = {r['Quan hệ']: r for r in current['rows']['4']}
    assert len(objects) == len(current['rows']['4']) == len(current['rows']['3.1']) == 134
    for r in current['rows']['3.1']:
        e = erels[r['ID']]
        assert Counter(endpoints(r)) == Counter((e['Lớp A'], e['Lớp B']))
        if e['Lớp A'] != e['Lớp B']:
            mults = {e['Lớp A']: e['Bội số A'], e['Lớp B']: e['Bội số B']}
            assert r['Bội số thành phần'] == mults[r['Thành phần']]
            assert r['Bội số toàn thể'] == mults[r['Toàn thể']]
        if e['Loại'] in {'Kết tập', 'Hợp thành'}:
            assert r['Loại'] == e['Loại'] and r['Toàn thể'] == e['Bên chính']
        assert r['Loại'] in {'Kết tập', 'Hợp thành'}
        o = objects[r['ID']]
        assert o['Lớp chứa'] == r['Toàn thể'] and type_matches(r['Dạng'], r['Thành phần'], o['Kiểu'])
    for r in current['rows']['3.2']:
        e = erels[r['ID']]
        assert r['ID'] not in objects and r['Loại'] == e['Loại']
        assert Counter(endpoints(r)) == Counter((e['Lớp A'], e['Lớp B']))
    scalar_keys = {(r['Lớp'], r['Thuộc tính']) for r in current['rows']['2.1']}
    object_keys = {(r['Lớp chứa'], r['Thuộc tính']) for r in current['rows']['4']}
    assert len(scalar_keys) == 342 and len(object_keys) == 134 and not scalar_keys.intersection(object_keys)
    code = read(OUT)
    assert sources() == json.loads(MANIFEST.read_text(encoding='utf-8'))['source_sha256']
    image_sizes = {}
    expected = {'CD-CODE-MODULES': build_puml(current)}
    expected.update({'CD-CODE-' + m: module_puml(m, groups, owner, original) for m in groups})
    for doc_id, puml in expected.items():
        src, png = OUT.parent/'diagrams'/(doc_id+'.puml'), OUT.parent/'diagrams'/(doc_id+'.png')
        assert read(src).strip() == puml.strip(), ('Diagram drift', doc_id)
        data = png.read_bytes()
        assert data.startswith(b'\x89PNG\r\n\x1a\n') and png.stat().st_mtime + 1 >= src.stat().st_mtime
        image_sizes[doc_id] = struct.unpack('>II', data[16:24])
        assert f'](diagrams/{doc_id}.png)' in code
    for dest in re.findall(r'\]\(([^)]+)\)', code):
        if dest.startswith('#'):
            assert f'id="{dest[1:]}"' in code, ('Missing anchor', dest)
        elif not dest.startswith(('http://','https://')):
            assert (OUT.parent/dest.split('#')[0]).resolve().exists(), ('Missing file', dest)
    counts = json.loads(MANIFEST.read_text(encoding='utf-8'))['counts']
    print(json.dumps({'result': 'PASS', **counts, 'frozen_artifacts': len(sources()),
                      'output_lines': len(code.splitlines()), 'image_sizes': image_sizes}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    verify() if args.check else build()
