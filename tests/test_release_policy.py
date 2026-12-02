"""Guard the repository's dev-by-default policy without building a user APK."""

from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]


class ReleasePolicyTests(unittest.TestCase):
    def test_user_workflow_has_only_an_explicit_manual_trigger(self):
        source = (ROOT / ".github/workflows/release.yml").read_text()
        triggers = source.split("on:\n", 1)[1].split("\npermissions:", 1)[0]
        self.assertIn("  workflow_dispatch:", triggers)
        self.assertNotRegex(triggers, r"(?m)^  (push|pull_request|schedule|workflow_run|workflow_call):")
        self.assertIn("inputs.confirmation == 'PREPARE USER RELEASE'", source)
        self.assertIn("github.ref == 'refs/heads/main'", source)
        creation = [line for line in source.splitlines() if "gh release create" in line]
        self.assertEqual(1, len(creation))
        self.assertIn("--draft", creation[0])
        self.assertNotIn("--draft=false", source)
        self.assertIn("python3 scripts/verify_user_apk.py", source)
        self.assertIn("app/build/test-results/", source)

    def test_routine_workflow_builds_only_development(self):
        source = (ROOT / ".github/workflows/android.yml").read_text()
        self.assertIn("./gradlew assembleDebug", source)
        self.assertIn("testDebugUnitTest lintDebug", source)
        self.assertNotRegex(source, r"assembleRelease|bundleRelease|lintRelease|ANDROID_KEYSTORE")

    def test_archiving_does_not_clobber_apks_or_allow_publication_cancellation(self):
        source = (ROOT / ".github/workflows/android.yml").read_text()
        upload_lines = [line for line in source.splitlines() if "gh release upload" in line and ".apk" in line]
        self.assertTrue(upload_lines)
        self.assertTrue(all("--clobber" not in line for line in upload_lines))
        self.assertIn('name="mot-a-mot-dev-build-$ASSET_ID.apk"', source)
        for path in ["android.yml", "release.yml", "download-counts.yml"]:
            text = (ROOT / ".github/workflows" / path).read_text()
            self.assertRegex(text, r"group: motamot-release-data\n\s+cancel-in-progress: false")

    def test_reports_are_stored_only_under_docs(self):
        readme = (ROOT / "README.md").read_text()
        self.assertNotIn("downloads.json", readme)
        self.assertNotIn("downloads.md", readme)
        self.assertNotRegex(readme.lower(), r"download count|cumulative download")


if __name__ == "__main__":
    unittest.main()
