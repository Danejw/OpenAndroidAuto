#!/usr/bin/env python3
"""Provision the existing release signing secrets without printing or committing a key."""
import base64
import getpass
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

REPO = "Danejw/OpenAndroidAuto"
ALIAS = "openandroidauto"
KEY = Path.home() / ".openandroidauto-signing" / "release.p12"
KEY_SECRET = "AARE_KEYSTORE_BASE64"

def run(args, **kwargs):
    return subprocess.run(args, check=True, **kwargs)

def main():
    if set(sys.argv[1:]) - {"--run"}:
        sys.exit("Usage: python tools/setup-release-signing.py [--run]")
    for exe in ("gh", "keytool"):
        if not shutil.which(exe):
            sys.exit(f"{exe} is required. Install GitHub CLI and a JDK, then run gh auth login.")
    login = run(["gh", "api", "user", "--jq", ".login"], capture_output=True, text=True).stdout.strip()
    if login.casefold() != "danejw":
        sys.exit("Sign in to GitHub as Danejw before provisioning this repository.")
    existing = json.loads(run(
        ["gh", "secret", "list", "--repo", REPO, "--json", "name"],
        capture_output=True, text=True
    ).stdout)
    if KEY_SECRET in {s["name"] for s in existing}:
        sys.exit("A signing key is already configured. Refusing to replace it. Use the existing key.")
    KEY.parent.mkdir(mode=0o700, exist_ok=True)
    password = getpass.getpass("Release keystore password (keep it in your password manager): ")
    if len(password) < 16 or "\n" in password or "\r" in password:
        sys.exit("Choose a password with at least 16 characters and no line breaks.")
    env = dict(os.environ, OPENANDROIDAUTO_LOCAL_PASSWORD=password)
    if not KEY.exists():
        if password != getpass.getpass("Confirm password: "):
            sys.exit("Passwords do not match.")
        run(["keytool", "-genkeypair", "-storetype", "PKCS12",
             "-keystore", str(KEY), "-alias", ALIAS, "-keyalg", "RSA", "-keysize", "3072",
             "-validity", "10000", "-dname", "CN=OpenAndroidAuto",
             "-storepass:env", "OPENANDROIDAUTO_LOCAL_PASSWORD",
             "-keypass:env", "OPENANDROIDAUTO_LOCAL_PASSWORD"], env=env)
        if os.name != "nt":
            KEY.chmod(0o600)
    # Validate the local key and show only the public certificate details.
    run(["keytool", "-list", "-v", "-keystore", str(KEY), "-alias", ALIAS,
         "-storepass:env", "OPENANDROIDAUTO_LOCAL_PASSWORD"], env=env)
    key_bytes = base64.b64encode(KEY.read_bytes())
    if len(key_bytes) > 48000:
        sys.exit("Keystore exceeds GitHub's secret size limit.")
    print(f"Keep an encrypted offline backup of {KEY} and its password.")
    if input(f"Upload this signing key to {REPO} GitHub Actions secrets? [y/N] ").lower() != "y":
        sys.exit("No GitHub secrets were changed.")
    # Write the actual key last. If an earlier write fails, the helper can be run again.
    for name, data in (
        ("AARE_KEYSTORE_PASSWORD", password.encode()),
        ("AARE_KEY_ALIAS", ALIAS.encode()),
        ("AARE_KEY_PASSWORD", password.encode()),
        (KEY_SECRET, key_bytes),
    ):
        run(["gh", "secret", "set", name, "--repo", REPO], input=data)
    print("Release signing secrets configured. Keep the keystore and password for every future release.")
    if "--run" in sys.argv[1:]:
        run(["gh", "workflow", "run", "release.yml", "--repo", REPO, "--ref", "main"])

if __name__ == "__main__":
    main()
