"""Regression checks for new-app signing and pinned certificate validation."""
import base64
import hashlib
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SigningSetupTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def generate(self, target):
        return subprocess.run(
            ["python3", str(ROOT / "scripts/generate-new-app-signing-txt.py"),
             "--repo", "example/test-app", "--application-id", "example.test.app",
             "--alias", "testapp", "--output", str(target)],
            capture_output=True, text=True)

    def test_generated_secret_opens_and_matches_public_pin(self):
        dest = self.root / "setup"
        result = self.generate(dest)
        self.assertEqual(result.returncode, 0, result.stderr)
        password = (dest / "TEST_APP_KEYSTORE_PASSWORD.txt").read_text()
        encoded = (dest / "TEST_APP_KEYSTORE_BASE64.txt").read_text()
        self.assertEqual(len(password), 48)
        self.assertNotIn(password, result.stdout)
        self.assertNotIn(encoded, result.stdout)
        ks = self.root / "key.p12"
        ks.write_bytes(base64.b64decode(encoded, validate=True))
        cert = self.root / "cert.der"
        subprocess.run(
            ["keytool", "-exportcert", "-keystore", str(ks), "-storepass:env", "TEST_PASSWORD",
             "-alias", "testapp", "-file", str(cert)],
            env=dict(os.environ, TEST_PASSWORD=password), capture_output=True, check=True)
        fingerprint = hashlib.sha256(cert.read_bytes()).hexdigest()
        self.assertIn(fingerprint, (dest / "PUBLIC-SETUP.txt").read_text())
        self.assertIn(fingerprint, result.stdout)
        if os.name == "posix":
            self.assertEqual(dest.stat().st_mode & 0o777, 0o700)
            self.assertEqual((dest / "TEST_APP_KEYSTORE_PASSWORD.txt").stat().st_mode & 0o777, 0o600)
        self.assertNotEqual(self.generate(dest).returncode, 0)

        # The production signing gate must reject a mismatched pin BEFORE Gradle/Android.
        work = self.root / "work"
        runner = self.root / "runner"
        work.mkdir()
        runner.mkdir()
        bad_pin = "0" * 64 if fingerprint != "0" * 64 else "1" * 64
        env = dict(os.environ, APP_NAME="Test", KEY_ALIAS="testapp",
                   EXPECTED_APP_ID="example.test.app", RUNNER_TEMP=str(runner),
                   KEYSTORE_PASSWORD=password, KEYSTORE_BASE64=encoded, EXPECTED_CERT=bad_pin)
        rejected = subprocess.run(["bash", str(ROOT / "actions/build/build.sh")],
                                  cwd=work, env=env, capture_output=True, text=True)
        self.assertNotEqual(rejected.returncode, 0)
        self.assertIn("Certificate differs from approved signing identity", rejected.stdout)
        self.assertFalse((runner / "production-keystore").exists())
        self.assertFalse((work / "keystore.properties").exists())

    def test_reject_git_directory(self):
        repo = self.root / "repo"
        repo.mkdir()
        (repo / ".git").mkdir()
        dest = repo / "setup"
        result = self.generate(dest)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse(dest.exists())


if __name__ == "__main__":
    unittest.main()
