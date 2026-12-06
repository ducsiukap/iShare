"""Tests for Mermaid source association, rendering, and SVG validation."""

import sys
from contextlib import redirect_stderr
from io import StringIO
from subprocess import CompletedProcess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import render_mermaid as tool


FENCE = "```mermaid\nclassDiagram\n    class A\n```\n\n"
IMAGE = "![Class diagram](diagrams/a.svg)\n"
SVG = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="-50 -10 90.125 70"><g/></svg>'


class RenderMermaidTest(unittest.TestCase):
    def setUp(self):
        self.workspace = tempfile.TemporaryDirectory()
        self.addCleanup(self.workspace.cleanup)
        self.module = Path(self.workspace.name)
        self.image = self.module / "diagrams/a.svg"

    def write(self, content, name="detail.md"):
        (self.module / name).write_text(content, encoding="utf-8")

    def main(self, *args):
        with patch.object(sys, "argv", ["render_mermaid.py", str(self.module), *args]):
            return tool.main()

    def test_shared_image_can_be_linked_and_rendered_once(self):
        self.write(FENCE + "[" + IMAGE.strip() + "](diagrams/a.svg)\n")
        self.write(IMAGE, "summary.md")

        def run(command, **kwargs):
            self.assertTrue(kwargs["capture_output"])
            self.assertEqual(command[-2:], ["-b", "white"])
            self.assertIn("class A", Path(command[2]).read_text(encoding="utf-8"))
            Path(command[4]).write_text(SVG, encoding="utf-8")
            return CompletedProcess(command, 0, "", "")

        with patch.object(tool.shutil, "which", return_value="mmdc"), patch.object(tool.subprocess, "run", side_effect=run) as renderer:
            self.assertEqual(self.main(), 0)
            renderer.assert_called_once()
        self.assertEqual(self.main("--check"), 0)
        self.assertIn('x="-50.0" y="-10.0" width="90.125"', self.image.read_text(encoding="utf-8"))

    def test_requires_adjacent_image_and_unique_owner(self):
        self.write(FENCE)
        with self.assertRaisesRegex(ValueError, "image below Mermaid"):
            tool.diagram_sources(self.module)

        self.write(FENCE + IMAGE + "\n" + FENCE + IMAGE)
        with self.assertRaisesRegex(ValueError, "only once"):
            tool.diagram_sources(self.module)

    def test_check_rejects_missing_or_transparent_export(self):
        self.write(FENCE + IMAGE)
        self.assertEqual(self.main("--check"), 1)
        self.image.parent.mkdir()
        self.image.write_text(SVG, encoding="utf-8")
        self.assertEqual(self.main("--check"), 1)

    def test_check_accepts_white_rectangle_larger_than_viewbox(self):
        self.image.parent.mkdir()
        self.image.write_text(
            SVG.replace("<g/>", '<rect x="-100" y="-100" width="200" height="200" fill="white"/><g/>'),
            encoding="utf-8",
        )
        tool.check_white_background(self.image)

    def test_nested_flow_reuses_one_module_svg(self):
        shared = self.module / "M08_common"
        flow = self.module / "M08_post-report"
        shared.mkdir()
        flow.mkdir()
        self.write(FENCE + IMAGE, "M08_common/detail.md")
        self.write(IMAGE.replace("diagrams/", "../M08_common/diagrams/"), "M08_post-report/summary.md")
        sources, references = tool.diagram_sources(self.module)
        expected = shared.resolve() / "diagrams/a.svg"
        self.assertEqual(set(sources), {expected})
        self.assertEqual(references, {expected})

    def test_lint_and_cli_failures_include_source_and_svg_and_continue(self):
        self.write("heading\n\n```mermaid\nsequenceDiagram\nNote over A: One; two\n```\n\n" + IMAGE, "a.md")
        self.write(FENCE.replace("class A", "class A { +call() }") + IMAGE.replace("a.svg", "b.svg"), "b.md")
        self.write(FENCE + IMAGE.replace("a.svg", "c.svg"), "c.md")
        self.write(FENCE + IMAGE.replace("a.svg", "d.svg"), "d.md")
        output = StringIO()

        def succeed(command, **_kwargs):
            Path(command[4]).write_text(SVG, encoding="utf-8")
            return CompletedProcess(command, 0, "", "")

        def fail_then_succeed(command, **kwargs):
            if renderer.call_count == 1:
                return CompletedProcess(command, 1, "", "Unexpected token")
            return succeed(command, **kwargs)

        with patch.object(tool.shutil, "which", return_value="mmdc"), patch.object(
            tool.subprocess, "run", side_effect=fail_then_succeed
        ) as renderer, redirect_stderr(output):
            self.assertEqual(self.main(), 1)
        self.assertEqual(renderer.call_count, 2)
        for expected in ("a.md:4 -> a.svg", "line 5", "b.md:2 -> b.svg", "c.md:2 -> c.svg", "Unexpected token"):
            self.assertIn(expected, output.getvalue())
        self.assertFalse((self.module / "diagrams/d.svg").exists())


if __name__ == "__main__":
    unittest.main()
