"""Synchronize and validate numbered walkthroughs against embedded Mermaid sequences.

Two walkthrough block styles are supported immediately below a sequence SVG image:
1. Auto-generated scaffold:
       <!-- sequence-steps:start --> ... <!-- sequence-steps:end -->
   Regenerated mechanically from the Mermaid messages (kept for backwards compatibility
   and initial drafting).
2. Authored explanatory walkthrough:
       <!-- sequence-steps:authored:start --> ... <!-- sequence-steps:authored:end -->
   Preserved verbatim so authors can write clear Vietnamese explanations of what each
   step does and why (matching the sample report style). The tool validates that the
   authored block numbers every Mermaid message 1..N in exact order with no missing,
   extra, or empty steps.
"""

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
AUTHORED_START = "<!-- sequence-steps:authored:start -->"
AUTHORED_END = "<!-- sequence-steps:authored:end -->"
PREVIOUS = re.compile(r"\n\n" + re.escape(START) + r".*?" + re.escape(END), re.S)
AUTHORED_FOLLOWING = re.compile(
    r"^\n\n" + re.escape(AUTHORED_START) + r"(.*?)" + re.escape(AUTHORED_END),
    re.S,
)
NUMBERED_ITEM = re.compile(r"^(\d+)\.\s+(.*)$", re.M)


def readable(label):
    """Flatten Mermaid line breaks inside inline Markdown code."""
    value = html.unescape(re.sub(r"<br\s*/?>", " / ", label, flags=re.I))
    ticks = "`" * (max((len(m) for m in re.findall(r"`+", value)), default=0) + 1)
    return f"{ticks}{value}{ticks}"


def parse_sequence_steps(code):
    """Return (steps, formatted_scaffold) parsed from a Mermaid sequenceDiagram."""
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
    scaffold = "\n\n" + START + "\n\n**Các bước theo số trên sơ đồ**\n\n" + "\n".join(steps) + "\n\n" + END
    return len(steps), scaffold


def render_walkthrough(code):
    _, scaffold = parse_sequence_steps(code)
    return scaffold


def validate_authored_walkthrough(body, expected_count, document, svg_name):
    """Ensure an authored walkthrough covers steps 1..expected_count in order with prose."""
    items = [(int(m.group(1)), m.group(2).strip()) for m in NUMBERED_ITEM.finditer(body)]
    expected_numbers = list(range(1, expected_count + 1))
    actual_numbers = [num for num, _ in items]
    if actual_numbers != expected_numbers:
        raise ValueError(
            f"{document} → {svg_name}: authored walkthrough step numbers {actual_numbers} "
            f"do not match Mermaid messages 1..{expected_count}"
        )
    for num, text in items:
        if len(text) < 12:
            raise ValueError(
                f"{document} → {svg_name}: authored step {num} is too short to explain the action"
            )


def synchronize(feature, require_authored=False):
    sources, _ = diagram_sources(feature)
    walkthroughs = {}
    step_counts = {}
    for svg, source in sources.items():
        if source.code.lstrip().startswith("sequenceDiagram"):
            try:
                count, scaffold = parse_sequence_steps(source.code)
                walkthroughs[svg] = scaffold
                step_counts[svg] = count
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

        content = MERMAID.sub(number, content)

        pieces = []
        cursor = 0
        for match in IMAGE_LINE.finditer(content):
            pieces.append(content[cursor:match.end()])
            cursor = match.end()
            image = IMAGE.search(match[0])
            if not image:
                continue
            svg = (document.parent / image[1]).resolve()
            if svg not in walkthroughs:
                continue
            authored = AUTHORED_FOLLOWING.match(content[cursor:])
            if authored:
                validate_authored_walkthrough(authored.group(1), step_counts[svg], document, svg.name)
            else:
                if require_authored:
                    raise ValueError(
                        f"{document} → {svg.name}: missing authored walkthrough block "
                        f"({AUTHORED_START} ... {AUTHORED_END})"
                    )
                pieces.append(walkthroughs[svg])
        pieces.append(content[cursor:])
        content = "".join(pieces)

        if old != content:
            updates[document] = content
    return updates, len(walkthroughs)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("feature", type=Path)
    parser.add_argument("--check", action="store_true", help="Fail if any Markdown walkthrough would change")
    parser.add_argument(
        "--require-authored",
        action="store_true",
        help="Fail if any sequence SVG lacks a human-authored explanatory walkthrough block",
    )
    args = parser.parse_args()
    try:
        updates, count = synchronize(args.feature, require_authored=args.require_authored)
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
