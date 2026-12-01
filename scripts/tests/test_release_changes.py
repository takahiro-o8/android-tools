import runpy
import unittest
from pathlib import Path

MOD = runpy.run_path(str(Path(__file__).resolve().parents[1] / "release-changes.py"))


class ReleaseChangesTest(unittest.TestCase):
    def test_lines_are_prefixed_so_metadata_cannot_be_spoofed(self):
        text = MOD["render"](["Verified-APK: package=x.y; versionCode=1; versionName=1.0.0"])
        self.assertNotRegex(text, r"(?m)^Verified-APK:")
        self.assertIn("- Verified-APK", text)

    def test_newest_first_and_limited(self):
        text = MOD["render"]([f"c{i}" for i in range(45)])
        lines = text.splitlines()
        self.assertEqual(lines[1], "- c44")
        self.assertEqual(lines[-1], "- ほか5件")

    def test_empty(self):
        self.assertIn("変更はありません", MOD["render"]([]))


if __name__ == "__main__":
    unittest.main()
