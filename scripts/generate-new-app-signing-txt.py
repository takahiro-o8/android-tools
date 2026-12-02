#!/usr/bin/env python3
"""Create a new app's PKCS12 signing key and GUI-ready Actions Secret files.
Run locally, outside Git. Never reuse this script to silently rotate an existing key.
"""
import argparse
import base64
import hashlib
import os
from pathlib import Path
import re
import secrets
import string
import subprocess
import tempfile


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True, help="owner/repository")
    parser.add_argument("--application-id", required=True)
    parser.add_argument("--alias", required=True)
    parser.add_argument("--output", required=True, help="New directory OUTSIDE Git")
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", args.repo):
        parser.error("Repository must be owner/name")
    if not re.fullmatch(r"[A-Za-z_][A-Za-z_0-9]*(?:\.[A-Za-z_][A-Za-z_0-9]*)+", args.application_id):
        parser.error("Invalid Android applicationId")
    if not re.fullmatch(r"[a-zA-Z][a-zA-Z0-9_-]{1,49}", args.alias):
        parser.error("Invalid key alias")
    prefix = re.sub(r"[^A-Z0-9]", "_", args.repo.split("/")[1].upper()).strip("_")
    if not prefix or not re.fullmatch(r"[A-Z_][A-Z0-9_]*", prefix):
        parser.error("Repository name cannot form a valid Actions Secret prefix")
    if len(prefix) > 80 or prefix.startswith("GITHUB_"):
        parser.error("Invalid Actions Secret prefix")
    target = Path(args.output).expanduser().resolve()
    if any((p / ".git").exists() for p in (target, *target.parents)):
        parser.error("Never write signing material inside a Git repository")
    if not target.parent.is_dir() or target.exists():
        parser.error("Output must be a new directory in an existing parent")
    os.umask(0o077)
    password = "".join(secrets.choice(string.ascii_letters + string.digits) for _ in range(48))
    env = dict(os.environ, ANDROID_NEW_KEY_PASSWORD=password)
    with tempfile.TemporaryDirectory(prefix="android-signing-", dir=target.parent) as temp:
        ks = Path(temp) / "app.p12"
        cert = Path(temp) / "cert.der"
        subprocess.run(["keytool", "-genkeypair", "-keystore", str(ks), "-storetype", "PKCS12",
                        "-alias", args.alias, "-keyalg", "RSA", "-keysize", "3072",
                        "-validity", "36500", "-dname", "CN=" + args.alias + ", O=Android App",
                        "-storepass:env", "ANDROID_NEW_KEY_PASSWORD", "-keypass:env",
                        "ANDROID_NEW_KEY_PASSWORD", "-noprompt"],
                       env=env, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        subprocess.run(["keytool", "-exportcert", "-keystore", str(ks), "-storetype", "PKCS12",
                        "-alias", args.alias, "-storepass:env", "ANDROID_NEW_KEY_PASSWORD",
                        "-file", str(cert)], env=env, check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        digest = hashlib.sha256(cert.read_bytes()).hexdigest()
        encoded = base64.b64encode(ks.read_bytes()).decode("ascii")
        if len(encoded) > 48 * 1024:
            raise ValueError("Keystore exceeds Actions Secret size limit")
        target.mkdir(mode=0o700)
        (target / (prefix + "_KEYSTORE_BASE64.txt")).write_text(encoded, encoding="ascii")
        (target / (prefix + "_KEYSTORE_PASSWORD.txt")).write_text(password, encoding="ascii")
        (target / "PUBLIC-SETUP.txt").write_text(
            f"Repository: {args.repo}\nApplication ID: {args.application_id}\nAlias: {args.alias}\n"
            f"Certificate SHA-256: {digest}\n"
            f"Open https://github.com/{args.repo}/settings/secrets/actions\n"
            f"Register {prefix}_KEYSTORE_BASE64 and {prefix}_KEYSTORE_PASSWORD "
            "from the corresponding TXT files using New repository secret.\n"
            "Keep private files outside Git and logs. Pin the public certificate in build.yml.\n",
            encoding="utf-8")
    print("Created signing setup files in:", target)
    print("Certificate SHA-256:", digest)


if __name__ == "__main__":
    main()
