"""Render Mermaid fences to their adjacent Markdown SVG paths."""

import argparse
import re
import shutil
import subprocess
import sys
import tempfile
from dataclasses import dataclass
from pathlib import Path
from xml.etree import ElementTree


MERMAID = re.compile(r"^ {0,3}```mermaid[^\S\n]*\n(.*?)^ {0,3}```[^\S\n]*$", re.M | re.S)
IMAGE = re.compile(r"!\[[^\]\n]*\]\(((?:\.\./[\w.-]+/)?diagrams/[\w.-]+\.svg)\)")
SVG_OPEN = re.compile(r"<svg\b[^>]*>")
BACKGROUND_ID = "diagram-white-background"
NOTE = re.compile(r"^\s*note\s+(?:over|left of|right of)\s+[^:]+:(.*)", re.I)
INLINE_CLASS = re.compile(r"^\s*class\s+[^\s{]+[^\n{]*\{.+\}\s*$")
RENDER_ERRORS = (ValueError, OSError, KeyError, ElementTree.ParseError)


@dataclass(frozen=True)
class DiagramSource:
    document: Path
    first_line: int
    code: str

    def lint(self):
        """Report known syntax pitfalls at their Markdown line numbers."""
        kind = None
        for offset, line in enumerate(self.code.splitlines()):
            if kind is None and line.strip() in {"sequenceDiagram", "classDiagram"}:
                kind = line.strip()
            if kind == "sequenceDiagram":
                note = NOTE.match(line)
                if note and ";" in note[1]:
                    yield f"line {self.first_line + offset}: replace ';' in a sequence Note with a comma or <br/>"
            if kind == "classDiagram" and INLINE_CLASS.match(line):
                yield f"line {self.first_line + offset}: put the class body and closing brace on separate lines"


def diagram_sources(module):
    """Index editable sources by SVG path and validate shared references."""
    module = module.resolve()
    sources = {}
    references = set()
    for document in sorted(module.rglob("*.md")):
        content = document.read_text(encoding="utf-8-sig")
        for match in IMAGE.finditer(content):
            reference = (document.parent / match[1]).resolve()
            if not reference.is_relative_to(module):
                raise ValueError(f"{document}: SVG reference outside the module: {match[1]}")
            references.add(reference)
        for block in MERMAID.finditer(content):
            following = content[block.end():].lstrip("\n")
            image = IMAGE.match(following.removeprefix("["))
            if not image:
                line = content.count("\n", 0, block.start()) + 1
                raise ValueError(f"{document.name}:{line}: expected a diagrams/*.svg image below Mermaid")
            destination = (document.parent / image[1]).resolve()
            if destination.parent != document.parent / "diagrams":
                raise ValueError(f"{document}: a Mermaid source must export to its own diagrams folder")
            if destination in sources:
                raise ValueError(f"{destination.name}: define the Mermaid source only once")
            first_line = content.count("\n", 0, block.start(1)) + 1
            sources[destination] = DiagramSource(document, first_line, block[1])
    if not sources:
        raise ValueError(f"{module}: no Mermaid sources found")
    for reference in sorted(references - sources.keys()):
        if not reference.is_file():
            raise ValueError(f"{reference}: shared SVG has no source or existing export")
    return sources, references


def white_background(svg):
    """Place white behind the full viewBox, including negative origins."""
    root = ElementTree.fromstring(svg)
    x, y, width, height = map(float, root.attrib["viewBox"].replace(",", " ").split())
    if width <= 0 or height <= 0:
        raise ValueError("SVG viewBox has nonpositive dimensions")
    background = (
        f'<rect id="{BACKGROUND_ID}" x="{x}" y="{y}" '
        f'width="{width}" height="{height}" fill="#ffffff"/>'
    )
    return SVG_OPEN.sub(lambda opening: opening[0] + background, svg, count=1)


def check_white_background(file):
    root = ElementTree.parse(file).getroot()
    x, y, width, height = map(float, root.attrib["viewBox"].replace(",", " ").split())
    for child in root:
        if child.tag.rsplit("}", 1)[-1] != "rect":
            continue
        if child.get("fill", "").lower() not in {"white", "#fff", "#ffffff"}:
            continue
        left, top, w, h = (
            float(child.get(key, "nan").removesuffix("px"))
            for key in ("x", "y", "width", "height")
        )
        if left <= x and top <= y and left + w >= x + width and top + h >= y + height:
            return
    raise ValueError(f"{file}: no white rectangle covering the viewBox")


def render(sources, executable):
    exports = {}
    errors = []
    with tempfile.TemporaryDirectory(prefix="ishare-mermaid-") as workspace:
        source = Path(workspace) / "diagram.mmd"
        output = source.with_suffix(".svg")
        for destination, diagram in sources.items():
            context = f"{diagram.document}:{diagram.first_line} -> {destination.name}"
            issues = list(diagram.lint())
            if issues:
                errors.extend(f"{context}: {issue}" for issue in issues)
                continue
            try:
                source.write_text(diagram.code, encoding="utf-8")
                output.unlink(missing_ok=True)
                result = subprocess.run(
                    [executable, "-i", str(source), "-o", str(output), "-b", "white"],
                    capture_output=True, encoding="utf-8", errors="replace",
                )
                if result.returncode:
                    detail = "\n".join(stream.strip() for stream in (result.stderr, result.stdout) if stream.strip())
                    raise ValueError(f"Mermaid CLI exited with code {result.returncode}" + (f"\n{detail}" if detail else ""))
                exports[destination] = white_background(output.read_text(encoding="utf-8"))
            except RENDER_ERRORS as error:
                errors.append(f"{context}: {error}")
    if errors:
        raise ValueError("\n".join(errors))
    for destination, svg in exports.items():
        destination.parent.mkdir(exist_ok=True)
        destination.write_text(svg, encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("module", type=Path)
    parser.add_argument("--mmdc", default="mmdc", help="Mermaid CLI executable")
    parser.add_argument("--check", action="store_true", help="Check existing SVGs without rendering")
    args = parser.parse_args()
    try:
        sources, references = diagram_sources(args.module)
        if not args.check:
            executable = shutil.which(args.mmdc)
            if not executable:
                raise ValueError("Mermaid CLI not found. Pass its path with --mmdc.")
            render(sources, executable)
        for reference in sorted(references):
            check_white_background(reference)
    except RENDER_ERRORS as error:
        print(error, file=sys.stderr)
        return 1
    print(f"Verified {len(sources)} Mermaid sources and {len(references)} referenced SVGs.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
