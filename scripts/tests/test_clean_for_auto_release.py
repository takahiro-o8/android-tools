import importlib.util
from pathlib import Path
import unittest

SCRIPT_PATH = Path(__file__).resolve().parents[1] / "check-clean-for-auto-release.py"
spec = importlib.util.spec_from_file_location("check_clean_for_auto_release", SCRIPT_PATH)
mod = importlib.util.module_from_spec(spec)
assert spec.loader is not None
spec.loader.exec_module(mod)


SHA_A = "a" * 40
SHA_B = "b" * 40


class CleanForAutoReleaseTest(unittest.TestCase):
    def test_clean_when_head_matches_latest_release(self):
        clean, _ = mod.evaluate_cleanliness(SHA_A, SHA_A, [], "v27.01.02")
        self.assertTrue(clean)

    def test_clean_when_only_markdown_and_release_request_changed(self):
        clean, _ = mod.evaluate_cleanliness(
            SHA_A, SHA_B, ["docs/DEVLOG.md", "docs/TODO.md", ".release-request"], "v27.01.02"
        )
        self.assertTrue(clean)

    def test_dirty_when_unreleased_code_exists(self):
        clean, reason = mod.evaluate_cleanliness(
            SHA_A, SHA_B, ["docs/DEVLOG.md", "app/src/main/kotlin/Main.kt"], "v27.01.02"
        )
        self.assertFalse(clean)
        self.assertIn("Main.kt", reason)

    def test_dirty_when_no_prior_release(self):
        clean, _ = mod.evaluate_cleanliness(None, SHA_B, [], None)
        self.assertFalse(clean)

    def test_find_latest_release_sha_ignores_draft_and_prerelease(self):
        releases = [
            {
                "draft": True,
                "prerelease": False,
                "published_at": "2027-01-03T00:00:00Z",
                "tag_name": "v27.01.03",
                "assets": [{"name": "App.apk"}],
                "body": f"Signed production APK from {SHA_B}",
            },
            {
                "draft": False,
                "prerelease": False,
                "published_at": "2027-01-02T00:00:00Z",
                "tag_name": "v27.01.02",
                "assets": [{"name": "App-27.01.02.apk"}],
                "body": f"## 変更内容\n\nSigned production APK from {SHA_A}\n",
            },
        ]
        sha, tag = mod.find_latest_release_sha(releases)
        self.assertEqual(sha, SHA_A)
        self.assertEqual(tag, "v27.01.02")


if __name__ == "__main__":
    unittest.main()
