import importlib.util
from pathlib import Path
import unittest

SCRIPT_PATH = Path(__file__).resolve().parents[1] / "check-android-sdk-update.py"
spec = importlib.util.spec_from_file_location("check_android_sdk_update", SCRIPT_PATH)
mod = importlib.util.module_from_spec(spec)
assert spec.loader is not None
spec.loader.exec_module(mod)


SAMPLE_REPO_37_AND_38_BETA = """<?xml version="1.0" encoding="UTF-8"?>
<sdk:sdk-repository xmlns:sdk="http://schemas.android.com/sdk/android/repo/repository2/03">
  <remotePackage path="platforms;android-38.0-beta2"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="platforms;android-37.2-ext25"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="platforms;android-37.2"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="platforms;android-37.0"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="build-tools;38.0.0-rc2"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="build-tools;37.0.0"><channelRef ref="channel-0"/></remotePackage>
</sdk:sdk-repository>
"""

SAMPLE_REPO_37_MINOR_UPDATE = """<?xml version="1.0" encoding="UTF-8"?>
<sdk:sdk-repository xmlns:sdk="http://schemas.android.com/sdk/android/repo/repository2/03">
  <remotePackage path="platforms;android-37.3"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="platforms;android-37.2"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="platforms;android-37.0"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="build-tools;37.0.1"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="build-tools;37.0.0"><channelRef ref="channel-0"/></remotePackage>
</sdk:sdk-repository>
"""

SAMPLE_REPO_38_STABLE = """<?xml version="1.0" encoding="UTF-8"?>
<sdk:sdk-repository xmlns:sdk="http://schemas.android.com/sdk/android/repo/repository2/03">
  <remotePackage path="platforms;android-38.0"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="platforms;android-37.2"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="platforms;android-37.0"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="build-tools;38.0.0"><channelRef ref="channel-0"/></remotePackage>
  <remotePackage path="build-tools;37.0.0"><channelRef ref="channel-0"/></remotePackage>
</sdk:sdk-repository>
"""

CURRENT_37 = {
    "COMPILE_SDK": "37",
    "COMPILE_SDK_MINOR": "2",
    "TARGET_SDK": "37",
    "MIN_SDK": "37",
    "JDK": "21",
    "BUILD_TOOLS": "37.0.0",
    "SDK_PACKAGES": "platform-tools platforms;android-37.0 platforms;android-37.2 build-tools;37.0.0",
}


class SdkUpdateTest(unittest.TestCase):
    def test_ignores_beta_and_rc_packages(self):
        updated, changed, major_upgrade, _ = mod.compute_target_sdk(
            CURRENT_37, SAMPLE_REPO_37_AND_38_BETA, {35, 36, 37}
        )
        self.assertFalse(changed)
        self.assertFalse(major_upgrade)
        self.assertEqual(updated["COMPILE_SDK"], "37")
        self.assertEqual(updated["MIN_SDK"], "37")

    def test_updates_minor_and_build_tools_within_same_major(self):
        updated, changed, major_upgrade, summary = mod.compute_target_sdk(
            CURRENT_37, SAMPLE_REPO_37_MINOR_UPDATE, {35, 36, 37}
        )
        self.assertTrue(changed)
        self.assertFalse(major_upgrade)
        self.assertEqual(updated["COMPILE_SDK_MINOR"], "3")
        self.assertEqual(updated["BUILD_TOOLS"], "37.0.1")
        self.assertEqual(
            updated["SDK_PACKAGES"],
            "platform-tools platforms;android-37.0 platforms;android-37.3 build-tools;37.0.1",
        )
        self.assertIn("37.3", summary)

    def test_waits_for_robolectric_before_upgrading_to_android_18(self):
        updated, changed, major_upgrade, summary = mod.compute_target_sdk(
            CURRENT_37, SAMPLE_REPO_38_STABLE, {35, 36, 37}
        )
        self.assertFalse(changed)
        self.assertFalse(major_upgrade)
        self.assertEqual(updated["COMPILE_SDK"], "37")
        self.assertEqual(updated["MIN_SDK"], "37")
        self.assertIn("API 38", summary)

    def test_upgrades_compile_target_and_min_together_once_robolectric_supports_api_38(self):
        updated, changed, major_upgrade, _ = mod.compute_target_sdk(
            CURRENT_37, SAMPLE_REPO_38_STABLE, {35, 36, 37, 38}
        )
        self.assertTrue(changed)
        self.assertTrue(major_upgrade)
        self.assertEqual(updated["COMPILE_SDK"], "38")
        self.assertEqual(updated["COMPILE_SDK_MINOR"], "0")
        self.assertEqual(updated["TARGET_SDK"], "38")
        self.assertEqual(updated["MIN_SDK"], "38")
        self.assertEqual(updated["BUILD_TOOLS"], "38.0.0")
        self.assertEqual(
            updated["SDK_PACKAGES"],
            "platform-tools platforms;android-38.0 build-tools;38.0.0",
        )

    def test_parses_robolectric_android_all_metadata(self):
        meta = """<metadata><versioning><versions>
            <version>15-robolectric-14663667-i7</version>
            <version>16-robolectric-13921718-i7</version>
            <version>17-robolectric-16653203-i7</version>
            <version>18-robolectric-17000000-i7</version>
        </versions></versioning></metadata>"""
        self.assertEqual(mod.parse_robolectric_supported_apis(meta), {35, 36, 37, 38})

    def test_render_preserves_comments(self):
        original = "# コメント\nCOMPILE_SDK=37\nMIN_SDK=37\n"
        rendered = mod.render_sdk_properties(original, {"COMPILE_SDK": "38", "MIN_SDK": "38"})
        self.assertEqual(rendered, "# コメント\nCOMPILE_SDK=38\nMIN_SDK=38\n")


if __name__ == "__main__":
    unittest.main()
