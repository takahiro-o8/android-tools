"""Local-only policy regression checks. No Android build, emulator or GitHub I/O."""
from datetime import date
import json
import contextlib
import io
import runpy
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release_versions import (
    ApkVersion,
    MAX_CODE,
    format_calver,
    next_version,
    parse_version,
    published_apks,
    verify_candidate,
)

PACKAGE = "com.example.app"
TODAY = date(2026, 12, 17)


def apk(name, code):
    return ApkVersion(PACKAGE, code, name)


def release(name="1.4.0.b11", code=100011, **changes):
    result = {"id": 1, "tag_name": "misleading-tag-999", "name": "Misleading 99.0.0", "assets": [{"id": 2, "name": "app.apk"}],
              "body": f"Verified-APK: package={PACKAGE}; versionCode={code}; versionName={name}"}
    result.update(changes)
    return result


class VersionPolicy(unittest.TestCase):
    def test_first_release_uses_jst_date_and_code_floor(self):
        self.assertEqual(next_version("1.0.0", 7, [], today=TODAY), (7, "26.12.17"))
        self.assertEqual(next_version("26.01.01", 7, [], today=date(2026, 1, 5)), (7, "26.01.05"))

    def test_migrates_all_legacy_semver_apps_smoothly_to_date_version(self):
        for before, code in [("5.0.3", 100070), ("3.0.7", 100033), ("1.6.2", 100011),
                             ("0.3.1.b22", 100022), ("2.2.2.b20", 100020)]:
            with self.subTest(before=before):
                self.assertEqual(next_version(before.split(".b")[0], 1, [apk(before, code)], today=TODAY), (code + 1, "26.12.17"))

    def test_same_day_releases_append_b_c_suffix_and_next_day_resets(self):
        h1 = [apk("26.12.17", 100034)]
        self.assertEqual(next_version("3.0.0", 1, h1, today=TODAY), (100035, "26.12.17b"))
        h2 = h1 + [apk("26.12.17b", 100035)]
        self.assertEqual(next_version("3.0.0", 1, h2, today=TODAY), (100036, "26.12.17c"))
        # 翌日は再び添字なしに戻る
        self.assertEqual(next_version("3.0.0", 1, h2, today=date(2026, 12, 18)), (100036, "26.12.18"))

    def test_order_uses_date_and_suffix_not_history_order(self):
        history = [apk("26.12.17c", 100010), apk("26.12.16", 100008), apk("26.12.17b", 100009)]
        self.assertEqual(next_version("3.0.0", 1, history, today=TODAY), (100011, "26.12.17d"))

    def test_future_published_date_blocks_release(self):
        with self.assertRaises(ValueError):
            next_version("3.0.0", 1, [apk("26.12.18", 100040)], today=TODAY)

    def test_same_day_suffix_limit_at_z_is_enforced(self):
        self.assertEqual(format_calver(TODAY, 26), "26.12.17z")
        with self.assertRaises(ValueError):
            next_version("3.0.0", 1, [apk("26.12.17z", 100050)], today=TODAY)

    def test_unpublished_retry_does_not_consume_a_version(self):
        history = [apk("26.12.17", 100100)]
        self.assertEqual(next_version("3.0.0", 1, history, today=TODAY), (100101, "26.12.17b"))
        self.assertEqual(next_version("3.0.0", 1, history, today=TODAY), (100101, "26.12.17b"))
        self.assertEqual(next_version("3.0.0", 1, history + [apk("26.12.17b", 100101)], today=TODAY), (100102, "26.12.17c"))

    def test_explicit_code_floor_never_goes_backwards(self):
        self.assertEqual(next_version("1.0.0", 300, [apk("1.0.0.b9999", 250)], today=TODAY), (300, "26.12.17"))

    def test_only_canonical_date_versions_allowed_for_new_releases(self):
        for name in ["1.2", "3.0.7", "2026.12.17", "26.1.5", "26.12.17a", "26.12.17.2", "26.02.30", "v26.12.17", "26.12.17\n"]:
            with self.subTest(name=name), self.assertRaises(ValueError):
                parse_version(name)
        self.assertEqual(parse_version("26.12.17"), (1, 26, 12, 17, 1))
        self.assertEqual(parse_version("26.12.17b"), (1, 26, 12, 17, 2))
        self.assertEqual(parse_version("1.2.3.b173", legacy=True), (0, 1, 2, 3, 0))
        self.assertEqual(parse_version("3.0.7", legacy=True), (0, 3, 0, 7, 0))
        with self.assertRaises(ValueError):
            parse_version("1.2.3-beta", legacy=True)

    def test_android_integer_limit_is_enforced(self):
        for floor in [0, -1, MAX_CODE + 1]:
            with self.assertRaises(ValueError):
                next_version("1.0.0", floor, [], today=TODAY)
        with self.assertRaises(ValueError):
            next_version("1.0.0", 1, [apk("26.12.17", MAX_CODE)], today=TODAY)

    def test_signed_manifest_and_expected_identity_must_match(self):
        with self.assertRaises(ValueError):
            verify_candidate(ApkVersion("com.other.app", 101, "26.12.17"), apk("26.12.17", 101), [])

    def test_both_display_name_and_android_code_must_increase(self):
        # 旧版 → 新日付版は許可
        verify_candidate(apk("26.12.17", 101), apk("26.12.17", 101), [apk("3.0.7", 100)])
        # 新日付版 → 同日b は許可
        verify_candidate(apk("26.12.17b", 102), apk("26.12.17b", 102), [apk("26.12.17", 101)])
        # 後退・同一・コード不足・旧形式逆戻りはすべて拒否
        for candidate in [apk("26.12.17", 102), apk("26.12.16", 102), apk("26.12.17b", 101), apk("3.0.8", 102)]:
            with self.subTest(candidate=candidate), self.assertRaises(ValueError):
                verify_candidate(candidate, candidate, [apk("26.12.17", 101)])

    def test_final_gate_rejects_another_release_since_selection(self):
        planned = apk("26.12.17b", 101)
        with self.assertRaises(ValueError):
            verify_candidate(planned, planned, [apk("26.12.17", 100), apk("26.12.17b", 101)])

    def test_history_metadata_avoids_apk_downloads_and_ignores_titles(self):
        with patch("release_versions.command", return_value=json.dumps([release()])) as call:
            self.assertEqual(published_apks("owner/repo", PACKAGE, "aapt"), [apk("1.4.0.b11", 100011)])
            self.assertEqual(call.call_count, 1)

    def test_auxiliary_releases_do_not_consume_versions(self):
        rows = [release(draft=True), release(prerelease=True), release(assets=[])]
        with patch("release_versions.command", return_value=json.dumps(rows)):
            self.assertEqual(published_apks("owner/repo", PACKAGE, "aapt"), [])

    def test_wrong_package_unreadable_history_and_truncated_page_stop(self):
        for rows in [{"error": "denied"}, [release()] * 100, [release(body="Verified-APK: package=com.other.app; versionCode=4; versionName=1.0.0")]]:
            with patch("release_versions.command", return_value=json.dumps(rows)), self.assertRaises(ValueError):
                published_apks("owner/repo", PACKAGE, "aapt")

    def test_retired_application_id_is_ignored_only_when_listed(self):
        rows = [release(body="Verified-APK: package=com.old.app; versionCode=40; versionName=1.4.7"),
                release(code=5, name="26.12.17")]
        with patch("release_versions.command", return_value=json.dumps(rows)), patch.dict("os.environ", {"RETIRED_APPLICATION_IDS": "com.old.app"}):
            self.assertEqual(published_apks("owner/repo", PACKAGE, "aapt"), [apk("26.12.17", 5)])
        with patch("release_versions.command", return_value=json.dumps(rows)), patch.dict("os.environ", {"RETIRED_APPLICATION_IDS": ""}), self.assertRaises(ValueError):
            published_apks("owner/repo", PACKAGE, "aapt")

    def test_duplicate_guard_builds_when_only_retired_releases_exist(self):
        script = Path(__file__).resolve().parents[1] / "skip-duplicate-release.py"
        main = runpy.run_path(str(script))["main"]
        old = release(body="Verified-APK: package=com.old.app; versionCode=40; versionName=1.4.7")
        with patch.dict(main.__globals__, {"command": lambda *a: json.dumps([[old]])}), patch.dict("os.environ", {"RETIRED_APPLICATION_IDS": "com.old.app"}), patch.object(sys, "argv", [str(script), "--repo", "owner/repo", "--expected-package", PACKAGE, "--source-sha", "a" * 40]):
            self.assertEqual(main(), 2)

    def test_duplicate_guard_uses_max_code_not_latest_publication(self):
        script = Path(__file__).resolve().parents[1] / "skip-duplicate-release.py"
        main = runpy.run_path(str(script))["main"]
        current = "a" * 40
        older = release(code=100009, published_at="2099-01-01")
        newer = release(code=100011, published_at="2000-01-01")
        older["body"] += "\nSigned production APK from " + "b" * 40
        newer["body"] += "\nSigned production APK from " + current
        def command(*args):
            self.assertEqual(args[0], "gh", "A duplicate must not fetch git objects or rebuild")
            return json.dumps([[older, newer]])
        with patch.dict(main.__globals__, {"command": command}), patch.object(sys, "argv", [str(script), "--repo", "owner/repo", "--expected-package", PACKAGE, "--source-sha", current]), contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(main(), 0)

    def test_old_metadata_less_release_uses_actual_apk(self):
        def command(args):
            if args[:2] == ["gh", "api"]:
                return json.dumps([release(body="Legacy title 9.9.9")])
            directory = Path(args[args.index("--dir") + 1])
            (directory / "app.apk").write_bytes(b"x" * 100)
            return ""
        with patch("release_versions.command", side_effect=command), patch("release_versions.manifest", return_value=apk("1.4.0", 18)):
            self.assertEqual(published_apks("owner/repo", PACKAGE, "aapt"), [apk("1.4.0", 18)])


if __name__ == "__main__":
    unittest.main()
