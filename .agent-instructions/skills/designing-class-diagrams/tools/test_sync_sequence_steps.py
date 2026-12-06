"""Regression checks for sequence walkthrough synchronization."""

import tempfile
import unittest
from pathlib import Path

from sync_sequence_steps import render_walkthrough, synchronize


SEQUENCE = """sequenceDiagram
    participant C as Controller
    participant E as Entity
    C->>E: of(id, status)
    alt changed
        Note over E: entity mounted
        E-->>C: Entity
    else unchanged
        E-->>C: previous Entity
    end
"""


class SequenceStepsTest(unittest.TestCase):
    def test_walkthrough_matches_numbering_receivers_and_branches(self):
        output = render_walkthrough(SEQUENCE)
        self.assertIn("1. `Controller` → `Entity` — `of(id, status)`", output)
        self.assertIn("2. `Entity` → `Controller` — `Entity` · Nhánh `changed`", output)
        self.assertIn("Ngữ cảnh: `entity mounted`", output)
        self.assertIn("3. `Entity` → `Controller` — `previous Entity` · Nhánh `unchanged`", output)

    def test_sync_is_idempotent_and_reuses_steps_across_folders(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            common, flow = root / "M08_common", root / "M08_post-report"
            common.mkdir()
            flow.mkdir()
            detail = common / "detail.md"
            detail.write_text("```mermaid\n" + SEQUENCE + "```\n\n![Flow](diagrams/flow.svg)\n", encoding="utf-8")
            report = flow / "report.md"
            report.write_text("[![Flow](../M08_common/diagrams/flow.svg)](../M08_common/diagrams/flow.svg)\n", encoding="utf-8")
            updates, count = synchronize(root)
            self.assertEqual(count, 1)
            self.assertEqual(updates[detail].count("autonumber"), 1)
            self.assertIn("1. `Controller`", updates[report])
            for path, text in updates.items():
                path.write_text(text, encoding="utf-8")
            self.assertEqual(synchronize(root), ({}, 1))

    def test_note_at_end_of_branch_stays_with_that_branch(self):
        sequence = SEQUENCE.replace("    else unchanged", "        Note over C: render changed state\n    else unchanged")
        output = render_walkthrough(sequence)
        self.assertIn("Ngữ cảnh: `render changed state`\n3. `Entity`", output)
