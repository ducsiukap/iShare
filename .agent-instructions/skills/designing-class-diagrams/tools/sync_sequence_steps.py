"""Synchronize numbered walkthroughs with the messages in embedded Mermaid sequences."""

import argparse
import html
import re
import sys
from pathlib import Path

from render_mermaid import IMAGE, MERMAID, diagram_sources


PARTICIPANT = re.compile(r"^(?:actor|participant)\s+(\S+?)(?:\s+as\s+(.+))?$")
MESSAGE = re.compile(r"^(\S+?)\s*(?:--?>>|--?>|--?x|--?\))\s*[+-]?\s*(\S+?)\s*:\s*(.+)$")
BRANCH = re.compile(r"^(alt|opt|loop|break|par|critical|rect)(?:\s+(.*))?$")
ALTERNATIVE = re.compile(r"^(else|and|option)(?:\s+(.*))?$")
IMAGE_LINE = re.compile(r"^(?:\[)?!\[.*$", re.M)
START = "<!-- sequence-steps:start -->"
END = "<!-- sequence-steps:end -->"
PREVIOUS = re.compile(r"\n\n" + re.escape(START) + r".*?" + re.escape(END), re.S)


def readable(label):
    """Flatten Mermaid line breaks inside inline Markdown code."""
    value = html.unescape(re.sub(r"<br\s*/?>", " / ", label, flags=re.I))
    ticks = "`" * (max((len(m) for m in re.findall(r"`+", value)), default=0) + 1)
    return f"{ticks}{value}{ticks}"


def render_walkthrough(code):
    names = {}
    conditions = []
    notes = []
    steps = []
    previous_branch = ()

    def finish_branch():
        if notes and steps:
            branch = tuple(condition for condition in conditions if condition)
            context = " · ".join(readable(note) for note in notes)
            if branch and branch != previous_branch:
                context = "Nhánh " + " → ".join(map(readable, branch)) + " · " + context
            steps[-1] += "\n   - Ngữ cảnh: " + context
            notes.clear()

    for line in code.splitlines():
        line = line.strip()
        if participant := PARTICIPANT.match(line):
            names[participant[1]] = participant[2] or participant[1]
        elif branch := BRANCH.match(line):
            conditions.append(branch[2] if branch[1] != "rect" else None)
        elif alternate := ALTERNATIVE.match(line):
            if conditions:
                finish_branch()
                conditions[-1] = alternate[2] or "Nhánh còn lại"
        elif line == "end":
            if conditions:
                finish_branch()
                conditions.pop()
        elif line.lower().startswith("note ") and ":" in line:
            notes.append(line.split(":", 1)[1].strip())
        elif message := MESSAGE.match(line):
            caller, callee, payload = message.groups()
            branch = tuple(condition for condition in conditions if condition)
            prefix = ""
            if branch != previous_branch and branch:
                prefix = " · Nhánh " + " → ".join(readable(condition) for condition in branch)
            step = f"{len(steps) + 1}. {readable(names.get(caller, caller))} → {readable(names.get(callee, callee))} — {readable(payload)}{prefix}"
            if notes:
                step += "\n   - Ngữ cảnh: " + " · ".join(readable(note) for note in notes)
                notes.clear()
            steps.append(step)
            previous_branch = branch
    if not steps:
        raise ValueError("sequence has no supported messages")
    if notes:
        steps[-1] += "\n   - Ngữ cảnh kết thúc: " + " · ".join(readable(note) for note in notes)
    return "\n\n" + START + "\n\n**Các bước theo số trên sơ đồ**\n\n" + "\n".join(steps) + "\n\n" + END


def synchronize(feature):
    sources, _ = diagram_sources(feature)
    walkthroughs = {}
    for svg, source in sources.items():
        if source.code.lstrip().startswith("sequenceDiagram"):
            try:
                walkthroughs[svg] = render_walkthrough(source.code)
            except ValueError as error:
                raise ValueError(f"{source.document}:{source.first_line} → {svg.name}: {error}") from error
    updates = {}
    for document in sorted(feature.rglob("*.md")):
        old = document.read_text(encoding="utf-8-sig")
        content = PREVIOUS.sub("", old)

        def number(block):
            source = block[1]
            if source.lstrip().startswith("sequenceDiagram") and not re.search(r"(?m)^\s*autonumber\s*$", source):
                return block[0].replace("sequenceDiagram", "sequenceDiagram\n    autonumber", 1)
            return block[0]

        def add_walkthrough(line):
            image = IMAGE.search(line[0])
            if image:
                return line[0] + walkthroughs.get((document.parent / image[1]).resolve(), "")
            return line[0]

        content = IMAGE_LINE.sub(add_walkthrough, MERMAID.sub(number, content))
        if old != content:
            updates[document] = content
    return updates, len(walkthroughs)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("feature", type=Path)
    parser.add_argument("--check", action="store_true", help="Fail if any Markdown walkthrough would change")
    args = parser.parse_args()
    try:
        updates, count = synchronize(args.feature)
        if args.check and updates:
            for file in updates:
                print(f"{file}: sequence walkthrough out of sync", file=sys.stderr)
            return 1
        for file, content in updates.items():
            file.write_text(content, encoding="utf-8")
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        return 1
    print(f"Checked {count} sequences. Updated {len(updates)} Markdown files.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
