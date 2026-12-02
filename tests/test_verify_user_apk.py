import importlib.util
import hashlib
import io
from pathlib import Path
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("verify_user_apk", ROOT / "scripts/verify_user_apk.py")
verify = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verify)
MANIFEST = "package: name='com.aarsht7.motamot' versionCode='10' versionName='1.0.0'\nsdkVersion:'26'\napplication-label:'Mot à Mot'\n"


class UserApkTests(unittest.TestCase):
    def test_pasted_credentials_accept_terminal_line_endings_without_changing_password_spaces(self):
        for value in ["motamot-release", "motamot-release\n", "motamot-release\r\n"]:
            self.assertEqual("motamot-release", verify.normalize_signing_secret(value))
        self.assertEqual(" password ", verify.normalize_signing_secret(" password \r\n"))
        for invalid in ["", "\r\n", "one\ntwo", "one\rtwo"]:
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                verify.normalize_signing_secret(invalid)

    def test_release_identity_is_verified(self):
        verify.check_manifest(MANIFEST, "1.0.0", 10)
        for invalid in [MANIFEST.replace("motamot'", "motamot.dev'"), MANIFEST.replace("versionCode='10'", "versionCode='9'"),
                        MANIFEST.replace("1.0.0", "1.0.0-dev"), MANIFEST + "application-debuggable\n",
                        MANIFEST.replace("Mot à Mot'", "Mot à Mot Dev'"), MANIFEST.replace("sdkVersion:'26'", "sdkVersion:'28'")]:
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                verify.check_manifest(invalid, "1.0.0", 10)

    def test_packaged_vocabulary_must_match_exactly(self):
        expected = b'{"version":5,"words":[]}'
        archive = io.BytesIO()
        with zipfile.ZipFile(archive, "w") as output:
            output.writestr("assets/deck.json", expected)
        archive.seek(0)
        self.assertEqual(5, verify.check_bundled_deck(archive, expected)["version"])
        archive.seek(0)
        with self.assertRaises(ValueError):
            verify.check_bundled_deck(archive, expected.replace(b"5", b"4"))

    def test_only_a_single_valid_certificate_is_accepted(self):
        line = "Signer #1 certificate SHA-256 digest: " + "a" * 64
        self.assertEqual("a" * 64, verify.signing_fingerprint(line))
        for invalid in ["no certificate", line + "\nSigner #2 certificate SHA-256 digest: " + "b" * 64,
                        line + "\nSigner #1 certificate DN: CN=Android Debug, O=Android, C=US"]:
            with self.assertRaises(ValueError):
                verify.signing_fingerprint(invalid)

    def test_signing_identity_must_match_the_apk_keystore_and_permanent_certificate(self):
        certificate = b"public certificate"
        fingerprint = hashlib.sha256(certificate).hexdigest()
        verify.check_signing_identity(fingerprint, certificate, fingerprint.upper() + "\n")
        for actual, configured, permanent in [
            ("a" * 64, certificate, fingerprint),
            (fingerprint, b"different public certificate", fingerprint),
            (fingerprint, certificate, "b" * 64),
            (fingerprint, certificate, ""),
            (fingerprint, certificate, "not a certificate fingerprint"),
        ]:
            with self.subTest(actual=actual, permanent=permanent), self.assertRaises(ValueError):
                verify.check_signing_identity(actual, configured, permanent)


if __name__ == "__main__":
    unittest.main()
