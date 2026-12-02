#!/usr/bin/env python3
"""Verify the actual signed user APK before attaching it to a draft release."""

import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def normalize_signing_secret(value):
    # Text-file copy/paste can append CR/LF; preserve meaningful password spaces.
    value = value.rstrip("\r\n")
    if not value or "\r" in value or "\n" in value:
        raise ValueError("Signing credentials must be nonempty single-line values.")
    return value


def check_manifest(badging, version, code):
    package = re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'", badging, re.M)
    if package is None or package.groups() != ("com.aarsht7.motamot", str(code), version):
        raise ValueError("APK package or version does not match the user release.")
    if "application-debuggable" in badging or "-dev" in version:
        raise ValueError("A debuggable/development APK cannot be a user release.")
    if "application-label:'Mot à Mot'" not in badging:
        raise ValueError("User launcher label is incorrect.")
    if not re.search(r"^sdkVersion:'26'$", badging, re.M):
        raise ValueError("APK minimum Android version changed unexpectedly.")


def check_bundled_deck(apk, expected):
    with zipfile.ZipFile(apk) as archive:
        info = archive.getinfo("assets/deck.json")
        if info.file_size > 2 * 1024 * 1024 or archive.read(info) != expected:
            raise ValueError("The APK does not contain the exact validated vocabulary deck.")
    return json.loads(expected)


def signing_fingerprint(output):
    if "CN=Android Debug" in output:
        raise ValueError("A debug signing key cannot be used for a user release.")
    match = re.search(r"Signer #1 certificate SHA-256 digest: ([0-9a-fA-F]{64})", output)
    if match is None or "Signer #2 certificate" in output:
        raise ValueError("Expected exactly one verified APK signing certificate.")
    return match.group(1).lower()


def check_signing_identity(fingerprint, certificate, pinned):
    permanent = pinned.strip().lower()
    if not re.fullmatch(r"[0-9a-f]{64}", permanent):
        raise ValueError("The permanent user signing certificate fingerprint is invalid.")
    if hashlib.sha256(certificate).hexdigest() != fingerprint:
        raise ValueError("APK was not signed by the configured permanent distribution key.")
    if fingerprint != permanent:
        raise ValueError("Signing key differs from the permanent user release identity. Restore the original key.")


def main():
    apk = Path(sys.argv[1] if len(sys.argv) > 1 else "release-files/mot-a-mot.apk")
    gradle = (ROOT / "app/build.gradle.kts").read_text()
    version = re.search(r'versionName = "([^"]+)"', gradle).group(1)
    code = int(re.search(r'versionCode = (\d+)', gradle).group(1))
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk:
        raise ValueError("Android SDK is required to verify a user APK.")
    tools = Path(sdk) / "build-tools/35.0.0"
    badging = subprocess.check_output([str(tools / "aapt"), "dump", "badging", str(apk)], text=True)
    check_manifest(badging, version, code)
    verified = subprocess.check_output([str(tools / "apksigner"), "verify", "--verbose", "--print-certs", str(apk)], text=True)
    fingerprint = signing_fingerprint(verified)
    # Export the public certificate only. Password values stay in the environment.
    certificate = subprocess.check_output([
        "keytool", "-exportcert", "-keystore", os.environ["ANDROID_KEYSTORE_PATH"],
        "-alias", os.environ["ANDROID_KEY_ALIAS"], "-storepass:env", "ANDROID_KEYSTORE_PASSWORD",
    ], stderr=subprocess.PIPE)
    check_signing_identity(fingerprint, certificate,
                          (ROOT / ".github/user-signing-certificate.sha256").read_text())
    deck = check_bundled_deck(apk, (ROOT / "content/deck.json").read_bytes())
    result = {"package": "com.aarsht7.motamot", "versionName": version, "versionCode": code,
              "debuggable": False, "minSdk": 26, "deckVersion": deck["version"], "entries": len(deck["words"]),
              "apkSha256": hashlib.sha256(apk.read_bytes()).hexdigest(), "signingCertificateSha256": fingerprint,
              "sourceCommit": os.environ.get("GITHUB_SHA", "")}
    (ROOT / "release-verification.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result))


if __name__ == "__main__":
    main()
