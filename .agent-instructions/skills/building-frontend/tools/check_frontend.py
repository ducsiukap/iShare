#!/usr/bin/env python3
"""Check iShare frontend code against the project's frontend rules.

Rules (ERROR fails the check, WARN must be explained at the gate):
  color       ERROR  hex/rgb()/hsl() color outside the token stylesheets
  fetch       ERROR  fetch( outside shared/api.ts, shared/auth.ts, shared/sse.ts and features/*/api.ts
  import      ERROR  shared/ importing features/ or app/; a feature importing another feature's pages/
  class       ERROR  is-* class used in code but missing from components.css / app.css
  route       ERROR  path in routes.md with no matching path in the router
  text        WARN   Vietnamese text written directly in TS/TSX (must go through i18n)
  style       WARN   inline style={{ ... }} (only dynamic sizes such as progress width are fine)
  date        WARN   toLocale*/Intl date formatting outside shared/format.ts
  storage     WARN   localStorage outside shared/theme.ts (only theme and search history are allowed)
  placeholder INFO   pages still rendering PlaceholderPage

Usage:
  check_frontend.py --root source/frontend [--specs docs/specs] [--feature post] [--summary]
Exit code: 1 if any ERROR, else 0. Standard library only.
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

VI_CHARS = (
    "àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ"
)
VI_RE = re.compile("[" + VI_CHARS + VI_CHARS.upper() + "]")
COLOR_RE = re.compile(r"#[0-9a-fA-F]{3,8}\b|\b(?:rgba?|hsla?)\(")
FETCH_RE = re.compile(r"(?<![\w.])fetch\(")
IMPORT_RE = re.compile(r"""(?:from\s+|import\s*\(\s*|import\s+)['"]([^'"]+)['"]""")
CLASS_RE = re.compile(r"(?<![\w-])(is-[a-z0-9]+(?:[-_][a-z0-9]+)*)(?![\w-]|\$\{)")
STYLE_RE = re.compile(r"style=\{\{")
DATE_RE = re.compile(r"\.toLocale(?:Date|Time)String\(|new Intl\.(?:DateTimeFormat|RelativeTimeFormat)")
STORAGE_RE = re.compile(r"\blocalStorage\b")
CSS_CLASS_DEF_RE = re.compile(r"\.(is-[a-zA-Z0-9_-]+)")
TOKEN_CSS = {"tokens.vars.css", "components.css"}
FETCH_ALLOWED = {"shared/api.ts", "shared/auth.ts", "shared/sse.ts"}
TEXT_EXEMPT = ("app/pages/KitPage.tsx",)
STYLE_DYNAMIC_RE = re.compile(r"style=\{\{\s*(?:(?:width|height)\s*:\s*`[^`]*`|display\s*:\s*'contents')\s*\}\}")


class Report:
    def __init__(self) -> None:
        self.items: list[tuple[str, str, str, str]] = []

    def add(self, level: str, rule: str, where: str, msg: str) -> None:
        self.items.append((level, rule, where, msg))

    def count(self, level: str) -> int:
        return sum(1 for i in self.items if i[0] == level)


def strip_comments(code: str) -> str:
    """Blank out // and /* */ comments while keeping line numbers. Strings are left intact."""
    out: list[str] = []
    i, n = 0, len(code)
    quote = ""
    while i < n:
        c = code[i]
        if quote:
            out.append(c)
            if c == "\\" and i + 1 < n:
                out.append(code[i + 1])
                i += 2
                continue
            if c == quote:
                quote = ""
            i += 1
            continue
        if c in "'\"`":
            quote = c
            out.append(c)
            i += 1
            continue
        if code.startswith("/*", i):
            end = code.find("*/", i + 2)
            end = n if end < 0 else end + 2
            out.append(re.sub(r"[^\n]", " ", code[i:end]))
            i = end
            continue
        if code.startswith("//", i):
            end = code.find("\n", i)
            end = n if end < 0 else end
            out.append(" " * (end - i))
            i = end
            continue
        if c == "{" and code.startswith("{/*", i):
            end = code.find("*/}", i)
            end = n if end < 0 else end + 3
            out.append(re.sub(r"[^\n]", " ", code[i:end]))
            i = end
            continue
        out.append(c)
        i += 1
    return "".join(out)


def rel(path: Path, src: Path) -> str:
    return path.relative_to(src).as_posix()


def feature_of(relpath: str) -> str | None:
    parts = relpath.split("/")
    return parts[1] if len(parts) > 2 and parts[0] == "features" else None


def resolve_import(spec: str, file_rel: str) -> str | None:
    """Return the import target relative to src/, or None for packages."""
    if spec.startswith("@/"):
        return spec[2:]
    if spec.startswith("."):
        base = Path(file_rel).parent
        return (base / spec).as_posix() if not spec.startswith("..") else _normalize(base, spec)
    return None


def _normalize(base: Path, spec: str) -> str:
    parts = list(base.parts)
    for p in spec.split("/"):
        if p == "..":
            if parts:
                parts.pop()
        elif p not in ("", "."):
            parts.append(p)
    return "/".join(parts)


def defined_classes(src: Path) -> set[str]:
    names: set[str] = set()
    for css in src.rglob("*.css"):
        names.update(CSS_CLASS_DEF_RE.findall(css.read_text(encoding="utf-8")))
    return names


def check_code(src: Path, feature: str | None, report: Report) -> None:
    classes = defined_classes(src)
    for path in sorted(src.rglob("*")):
        if path.suffix not in (".ts", ".tsx", ".css") or not path.is_file():
            continue
        r = rel(path, src)
        is_test = r.startswith("test/") or ".test." in r
        if feature and feature_of(r) != feature:
            continue
        text = path.read_text(encoding="utf-8")

        if path.suffix == ".css":
            if path.name in TOKEN_CSS:
                continue
            for no, line in enumerate(strip_comments(text).splitlines(), 1):
                for m in COLOR_RE.finditer(line):
                    report.add("ERROR", "color", f"{r}:{no}", f"màu viết cứng `{m.group(0)}` - dùng var(--…)")
            continue

        code = strip_comments(text)
        lines = code.splitlines()
        own = feature_of(r)
        for no, line in enumerate(lines, 1):
            where = f"{r}:{no}"
            if r != "shared/ui/icons.ts":
                for m in COLOR_RE.finditer(line):
                    report.add("ERROR", "color", where, f"màu viết cứng `{m.group(0)}` - dùng token")
            if FETCH_RE.search(line) and not is_test:
                allowed = r in FETCH_ALLOWED or (own is not None and r == f"features/{own}/api.ts")
                if not allowed:
                    report.add("ERROR", "fetch", where, "gọi fetch ngoài api.ts - chuyển vào features/<feature>/api.ts")
            for m in IMPORT_RE.finditer(line):
                target = resolve_import(m.group(1), r)
                if target is None:
                    continue
                if r.startswith("shared/") and (target.startswith("features/") or target.startswith("app/")):
                    report.add("ERROR", "import", where, f"shared/ không được import `{m.group(1)}`")
                tf = feature_of(target + "/x") if target.startswith("features/") else None
                if own and tf and tf != own and target.split("/")[2:3] == ["pages"]:
                    report.add("ERROR", "import", where, f"không import trang của feature khác `{m.group(1)}`")
            if not is_test:
                for m in CLASS_RE.finditer(line):
                    name = m.group(1)
                    if name not in classes and not _is_identifier_context(line, m.start()):
                        report.add("ERROR", "class", where, f"class `{name}` không có trong components.css/app.css")
            if is_test:
                continue
            if VI_RE.search(line) and not r.endswith(TEXT_EXEMPT):
                report.add("WARN", "text", where, f"chữ tiếng Việt viết cứng: {line.strip()[:80]}")
            if STYLE_RE.search(line) and not STYLE_DYNAMIC_RE.search(line):
                report.add("WARN", "style", where, "style inline - dùng class app-* với var(--…)")
            if DATE_RE.search(line) and r != "shared/format.ts":
                report.add("WARN", "date", where, "định dạng ngày giờ ngoài shared/format.ts")
            if STORAGE_RE.search(line) and r != "shared/theme.ts":
                report.add("WARN", "storage", where, "localStorage chỉ dùng cho theme và lịch sử tìm kiếm (ARCH-001 §7)")


def _is_identifier_context(line: str, start: int) -> bool:
    """`is-` inside an import path, a URL or an object key is not a class."""
    before = line[max(0, start - 1):start]
    return before in ("/", ".")


def route_paths_in_code(src: Path) -> set[str]:
    paths: set[str] = set()
    for f in list(src.glob("features/*/routes.tsx")) + [src / "app/router.tsx"]:
        if not f.exists():
            continue
        code = strip_comments(f.read_text(encoding="utf-8"))
        for block in re.findall(r"paths:\s*\[([^\]]*)\]", code):
            paths.update(re.findall(r"['\"`](/[^'\"`]*)['\"`]", block))
        paths.update(re.findall(r"path:\s*['\"`](/[^'\"`]*)['\"`]", code))
    return {p.rstrip("/") or "/" for p in paths}


def route_paths_in_spec(routes_md: Path) -> list[tuple[str, str]]:
    result: list[tuple[str, str]] = []
    for line in routes_md.read_text(encoding="utf-8").splitlines():
        if not line.startswith("| SCR-"):
            continue
        cells = re.split(r"(?<!\\)\|", line)
        if len(cells) < 3:
            continue
        screen = cells[1].strip().split(" ")[0]
        for raw in re.findall(r"`([^`]+)`", cells[2]):
            if not raw.startswith("/") or raw.startswith(("/mod/*", "/admin/*")):
                continue
            path = re.split(r"[?#]", raw)[0]
            path = re.sub(r"\{([^}]+)\}", lambda m: ":" + _param(m.group(1)), path)
            result.append((screen, path.rstrip("/") or "/"))
    return result


def _param(name: str) -> str:
    return "code" if not re.fullmatch(r"[A-Za-z_]\w*", name) else name


def normalize_params(path: str) -> str:
    return re.sub(r":[^/]+", ":_", path)


def check_routes(src: Path, specs: Path, report: Report) -> None:
    routes_md = specs / "design/handoff/routes.md"
    if not routes_md.exists():
        report.add("WARN", "route", str(routes_md), "không thấy routes.md - bỏ qua kiểm đường dẫn")
        return
    code = {normalize_params(p) for p in route_paths_in_code(src)}
    for screen, path in route_paths_in_spec(routes_md):
        if normalize_params(path) not in code:
            report.add("ERROR", "route", f"routes.md {screen}", f"đường dẫn `{path}` chưa có trong router")


def placeholders(src: Path, feature: str | None) -> dict[str, list[str]]:
    found: dict[str, list[str]] = {}
    for page in sorted(src.glob("features/*/pages/*.tsx")):
        r = rel(page, src)
        f = feature_of(r)
        if feature and f != feature:
            continue
        if "PlaceholderPage" in page.read_text(encoding="utf-8"):
            found.setdefault(f or "?", []).append(page.stem)
    return found


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--root", required=True, help="frontend project folder (has src/)")
    ap.add_argument("--specs", help="docs/specs folder, to check routes.md paths")
    ap.add_argument("--feature", help="only check src/features/<feature>")
    ap.add_argument("--summary", action="store_true", help="only list placeholder pages per feature")
    args = ap.parse_args()

    src = Path(args.root) / "src"
    if not src.is_dir():
        print(f"không thấy {src}", file=sys.stderr)
        return 2

    pending = placeholders(src, args.feature)
    if args.summary:
        total = sum(len(v) for v in pending.values())
        print(f"Trang tạm còn lại: {total}")
        for f, pages in sorted(pending.items()):
            print(f"  {f:<15} {len(pages):>2}  {', '.join(pages)}")
        return 0

    report = Report()
    check_code(src, args.feature, report)
    if args.specs and not args.feature:
        check_routes(src, Path(args.specs), report)

    for level in ("ERROR", "WARN"):
        for lv, rule, where, msg in report.items:
            if lv == level:
                print(f"{lv:<5} [{rule}] {where}: {msg}")
    total = sum(len(v) for v in pending.values())
    print(f"INFO  [placeholder] {total} trang tạm" + (f" ({', '.join(f'{k} {len(v)}' for k, v in sorted(pending.items()))})" if total else ""))
    print(f"Tổng: ERROR={report.count('ERROR')} WARN={report.count('WARN')}")
    return 1 if report.count("ERROR") else 0


if __name__ == "__main__":
    sys.exit(main())
