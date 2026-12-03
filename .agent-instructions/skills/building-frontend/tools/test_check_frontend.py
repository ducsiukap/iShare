"""Self-test for check_frontend.py: python3 -m unittest test_check_frontend (run inside tools/)."""
import subprocess
import sys
import unittest
from pathlib import Path

HERE = Path(__file__).parent
SAMPLE = HERE / "fixtures" / "sample"


def run(*args: str) -> tuple[int, str]:
    proc = subprocess.run(
        [sys.executable, str(HERE / "check_frontend.py"), *args],
        capture_output=True, text=True, encoding="utf-8",
    )
    return proc.returncode, proc.stdout


class CheckFrontendTest(unittest.TestCase):
    def test_sample_reports_every_rule(self) -> None:
        code, out = run("--root", str(SAMPLE), "--specs", str(SAMPLE / "specs"))
        self.assertEqual(code, 1)
        expected = [
            "ERROR [import] features/user/pages/ProfilePage.tsx:1",
            "ERROR [fetch] features/user/pages/ProfilePage.tsx:7",
            "ERROR [color] shared/styles/app.css:2",
            "ERROR [import] shared/ui/Bad.tsx:1",
            "ERROR [class] shared/ui/Bad.tsx:4: class `is-ghost`",
            "ERROR [route] routes.md SCR-M02-01",
            "WARN  [date] features/user/pages/ProfilePage.tsx:8",
            "WARN  [storage] features/user/pages/ProfilePage.tsx:9",
            "WARN  [style] features/user/pages/ProfilePage.tsx:11",
            "WARN  [text] features/user/pages/ProfilePage.tsx:12",
            "Tổng: ERROR=6 WARN=4",
        ]
        for line in expected:
            self.assertIn(line, out)

    def test_clean_files_and_comments_are_not_reported(self) -> None:
        _, out = run("--root", str(SAMPLE), "--specs", str(SAMPLE / "specs"))
        self.assertNotIn("Clean.tsx", out)
        self.assertNotIn("features/post/api.ts", out)
        self.assertNotIn("ProfilePage.tsx:4", out)  # Vietnamese comment

    def test_feature_filter(self) -> None:
        code, out = run("--root", str(SAMPLE), "--feature", "post")
        self.assertEqual(code, 0)
        self.assertIn("Tổng: ERROR=0 WARN=0", out)

    def test_summary(self) -> None:
        code, out = run("--root", str(SAMPLE), "--summary")
        self.assertEqual(code, 0)
        self.assertIn("Trang tạm còn lại: 1", out)
        self.assertIn("PostDetailPage", out)


if __name__ == "__main__":
    unittest.main()
