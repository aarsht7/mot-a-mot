"""Offline tests with synthetic Tally/GitHub responses. No service credentials required."""

import copy
import io
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import urllib.error

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import import_tally_feedback as importer

FORM = "Form123"
SUBMISSION = "Sub123"
REPO = "aarsht7/mot-a-mot"
LABELS = ["bug", "vocabulary", "enhancement", "needs-triage", "from-tally"]


def sample(sid=SUBMISSION):
    fields = [
        ("type", "Feedback type", "DROPDOWN", ["opt-bug"]),
        ("summary", "Summary", "INPUT_TEXT", "Widget paging problem"),
        ("details", "Details", "TEXTAREA", "Steps to reproduce: resize the widget."),
        ("email", "Contact email", "INPUT_EMAIL", "private@example.invalid"),
        ("image", "Screenshot", "FILE_UPLOAD", [{"url": "https://private.invalid/image?secret=private"}]),
        ("app", "app_version", "HIDDEN_FIELDS", "0.5.0-dev"),
        ("deck", "deck_version", "HIDDEN_FIELDS", 3),
    ]
    questions = [dict(id=qid, title=title, type=kind, fields=[]) for qid, title, kind, value in fields]
    questions[0]["fields"] = [{"uuid": "opt-bug", "title": "Bug report"}]
    responses = [dict(questionId=qid, answer=value) for qid, title, kind, value in fields]
    responses[0]["formattedAnswer"] = "Bug report"
    return {"questions": questions, "submission": {
        "id": sid, "formId": FORM, "isCompleted": True,
        "respondentId": "private-respondent", "previewUrl": "https://private.invalid/preview?token=private",
        "pdfUrl": "https://private.invalid/report?token=private", "responses": responses,
    }}


class FakeTally:
    def __init__(self, payloads=None):
        self.payloads = payloads or {SUBMISSION: sample()}
        self.calls = []

    def request(self, method, path, payload=None):
        self.calls.append((method, path, payload))
        assert method == "GET"
        return copy.deepcopy(self.payloads[path.rsplit("/", 1)[-1]]), ""


class FakeGitHub:
    def __init__(self, pages=None, labels=None):
        self.pages = pages or [([], "")]
        self.labels = LABELS if labels is None else labels
        self.calls = []
        self.created = []

    def request(self, method, path, payload=None):
        self.calls.append((method, path, payload))
        if method == "GET" and "/issues?" in path:
            page = int(path.rsplit("page=", 1)[-1])
            return self.pages[min(page - 1, len(self.pages) - 1)]
        if method == "GET" and "/labels?" in path:
            return [{"name": label} for label in self.labels], ""
        if method == "POST" and path.endswith("/issues"):
            self.created.append(payload)
            return {"number": len(self.created)}, ""
        raise AssertionError((method, path))


class ImporterTests(unittest.TestCase):
    def test_selection_validation_and_limit(self):
        self.assertEqual(importer.selected_ids("Sub123, Sub234\nSub123"), ["Sub123", "Sub234"])
        for value in ("", "../secret", "https://tally.so/r/abc", "a;echo", " ".join("id" + str(i) for i in range(11))):
            with self.subTest(value=value), self.assertRaises(importer.ImportFailure):
                importer.selected_ids(value)

    def test_private_fields_and_access_links_never_enter_issue(self):
        report = importer.parse_report(sample(), FORM, SUBMISSION)
        self.assertIn("Steps to reproduce", report.body)
        self.assertIn("deck_version: 3", report.body)
        for private in ("private@example.invalid", "private.invalid", "private-respondent", "previewUrl", "pdfUrl", "opt-bug"):
            self.assertNotIn(private, report.title + report.body)
        self.assertEqual(report.labels, ["bug", "needs-triage", "from-tally"])

    def test_choice_resolves_option_ids_without_formatted_answer(self):
        payload = sample()
        del payload["submission"]["responses"][0]["formattedAnswer"]
        self.assertEqual(importer.parse_report(payload, FORM, SUBMISSION).category, "Bug report")

    def test_all_three_feedback_categories(self):
        for value, label in (("Bug report", "bug"), ("Words or correction", "vocabulary"), ("Feature suggestion", "enhancement")):
            payload = sample()
            payload["submission"]["responses"][0].update(answer=value, formattedAnswer=value)
            self.assertIn(label, importer.parse_report(payload, FORM, SUBMISSION).labels)

    def test_markdown_is_fenced_even_when_report_contains_backticks(self):
        payload = sample()
        payload["submission"]["responses"][2]["answer"] = "```\n![image](https://private.invalid)\n@someone\n````"
        report = importer.parse_report(payload, FORM, SUBMISSION)
        self.assertIn("`````text\n", report.body)
        self.assertTrue(report.body.endswith(f"<!-- mot-a-mot-tally:{FORM}:{SUBMISSION} -->"))

    def test_rejects_mismatched_form_incomplete_and_duplicate_field_names(self):
        bad_payloads = []
        payload = sample()
        payload["submission"]["formId"] = "OtherForm"
        bad_payloads.append(payload)
        payload = sample()
        payload["submission"]["isCompleted"] = False
        bad_payloads.append(payload)
        payload = sample()
        payload["questions"].append(dict(payload["questions"][2], id="other-details"))
        bad_payloads.append(payload)
        payload = sample()
        payload["questions"][2]["type"] = "INPUT_EMAIL"
        bad_payloads.append(payload)
        for payload in bad_payloads:
            with self.subTest(payload=payload), self.assertRaises(importer.ImportFailure):
                importer.parse_report(payload, FORM, SUBMISSION)

    def test_preview_has_no_github_writes(self):
        github = FakeGitHub()
        rows = importer.run_import(FakeTally(), github, REPO, FORM, [SUBMISSION], True)
        self.assertEqual(len(rows), 1)
        self.assertTrue(all(call[0] == "GET" for call in github.calls))
        self.assertEqual(github.created, [])

    def test_invalid_second_submission_prevents_partial_batch_creation(self):
        invalid = sample("Sub234")
        invalid["submission"]["responses"][2]["answer"] = ""
        github = FakeGitHub()
        with self.assertRaises(importer.ImportFailure):
            importer.run_import(FakeTally({SUBMISSION: sample(), "Sub234": invalid}), github, REPO, FORM, [SUBMISSION, "Sub234"], False)
        self.assertEqual(github.created, [])

    def test_missing_labels_prevents_creation(self):
        github = FakeGitHub(labels=[])
        with self.assertRaisesRegex(importer.ImportFailure, "Create these GitHub issue labels"):
            importer.run_import(FakeTally(), github, REPO, FORM, [SUBMISSION], False)
        self.assertEqual(github.created, [])

    def test_closed_issue_marker_prevents_repeat_import(self):
        issue = {"number": 42, "state": "closed", "user": {"login": "github-actions[bot]"},
                 "body": f"Old report\n<!-- mot-a-mot-tally:{FORM}:{SUBMISSION} -->"}
        tally = FakeTally()
        github = FakeGitHub(pages=[([issue], "")])
        rows = importer.run_import(tally, github, REPO, FORM, [SUBMISSION], False)
        self.assertEqual(tally.calls, [])
        self.assertEqual(github.created, [])
        self.assertEqual(rows[0][1], "Already imported")

    def test_user_forged_marker_does_not_block_an_import(self):
        issue = {"number": 42, "user": {"login": "other-user"},
                 "body": f"<!-- mot-a-mot-tally:{FORM}:{SUBMISSION} -->"}
        github = FakeGitHub(pages=[([issue], "")])
        with patch("sys.stdout", new_callable=io.StringIO):
            importer.run_import(FakeTally(), github, REPO, FORM, [SUBMISSION], False)
        self.assertEqual(len(github.created), 1)

    def test_duplicate_check_paginates_and_fails_closed_at_scan_limit(self):
        issue = {"number": 42, "user": {"login": "github-actions[bot]"},
                 "body": f"<!-- mot-a-mot-tally:{FORM}:{SUBMISSION} -->"}
        github = FakeGitHub(pages=[([], '<next>; rel="next"'), ([issue], "")])
        self.assertIn(SUBMISSION, importer.existing_imports(github, REPO, FORM))
        github = FakeGitHub(pages=[([], '<next>; rel="next"')])
        with self.assertRaisesRegex(importer.ImportFailure, "1,000"):
            importer.existing_imports(github, REPO, FORM)
        self.assertEqual(len(github.calls), importer.MAX_ISSUE_PAGES)

    def test_successful_write_has_expected_labels_and_only_public_content(self):
        github = FakeGitHub()
        with patch("sys.stdout", new_callable=io.StringIO) as output:
            rows = importer.run_import(FakeTally(), github, REPO, FORM, [SUBMISSION], False)
        self.assertEqual(len(github.created), 1)
        self.assertEqual(rows[0][1], "Imported")
        self.assertIn("https://github.com/aarsht7/mot-a-mot/issues/1", output.getvalue())
        self.assertNotIn("Steps to reproduce", output.getvalue())

    def test_http_error_does_not_expose_private_response(self):
        api = importer.JsonAPI("https://api.tally.so", "private-key", "Tally")
        error = urllib.error.HTTPError("https://private.invalid", 401, "private-error", {}, io.BytesIO(b"private@example.invalid"))
        with patch.object(api.opener, "open", side_effect=error):
            with self.assertRaises(importer.ImportFailure) as caught:
                api.request("GET", "/forms/abc")
        message = str(caught.exception)
        self.assertIn("HTTP 401", message)
        self.assertNotIn("private", message)

    def test_main_summary_omits_raw_answers_and_preview_is_read_only(self):
        github = FakeGitHub()
        with tempfile.TemporaryDirectory() as temp:
            summary_path = Path(temp) / "summary.md"
            env = {"GITHUB_REF": "refs/heads/main", "GITHUB_REPOSITORY": REPO,
                   "TALLY_FORM_ID": FORM, "TALLY_API_KEY": "key", "GITHUB_TOKEN": "token",
                   "SUBMISSION_IDS": SUBMISSION, "OPERATION": "preview", "GITHUB_STEP_SUMMARY": str(summary_path)}
            with patch.dict(os.environ, env, clear=True), patch.object(importer, "JsonAPI", side_effect=[FakeTally(), github]), patch("sys.stdout", new_callable=io.StringIO) as output:
                self.assertEqual(importer.main(), 0)
            rendered = summary_path.read_text() + output.getvalue()
            for value in ("Widget paging", "Steps to reproduce", "private@example.invalid", "private.invalid"):
                self.assertNotIn(value, rendered)
            self.assertIn("Preview only", rendered)
        self.assertEqual(github.created, [])

    def test_redirects_never_forward_credentials(self):
        self.assertIsNone(importer.NoRedirect().redirect_request(None, None, 302, "Found", {}, "https://other.invalid"))

    def test_listing_exposes_only_ids_and_normalized_timestamps(self):
        payload = {"submissions": [sample()["submission"]], "hasMore": True}
        payload["submissions"][0]["submittedAt"] = "2026-12-01T10:00:00+01:00"
        tally = FakeTally()
        with patch.object(tally, "request", return_value=(payload, "")) as request:
            rows, more = importer.list_submission_ids(tally, FORM, "1")
        request.assert_called_once_with("GET", f"/forms/{FORM}/submissions?filter=completed&limit=25&page=1")
        self.assertTrue(more)
        self.assertIn("09:00:00 UTC", rows[0][1])
        self.assertNotIn("private", json.dumps(rows))
        self.assertNotIn("Widget paging", json.dumps(rows))

    def test_listing_rejects_bad_pages_and_mismatched_form(self):
        for page in ("0", "1&limit=500", "10001"):
            with self.subTest(page=page), self.assertRaises(importer.ImportFailure):
                importer.list_submission_ids(FakeTally(), FORM, page)
        payload = {"submissions": [sample()["submission"]]}
        payload["submissions"][0]["formId"] = "OtherForm"
        with patch.object(FakeTally, "request", return_value=(payload, "")), self.assertRaises(importer.ImportFailure):
            importer.list_submission_ids(FakeTally(), FORM, "1")

    def test_main_list_never_requests_github_and_does_not_log_private_answers(self):
        tally = FakeTally()
        github = FakeGitHub()
        payload = {"submissions": [sample()["submission"]], "hasMore": False}
        payload["submissions"][0]["submittedAt"] = "2026-12-01T10:00:00Z"
        env = {"GITHUB_REF": "refs/heads/main", "GITHUB_REPOSITORY": REPO,
               "TALLY_FORM_ID": FORM, "TALLY_API_KEY": "key", "GITHUB_TOKEN": "token",
               "OPERATION": "list", "LIST_PAGE": "1"}
        with patch.dict(os.environ, env, clear=True), patch.object(importer, "JsonAPI", side_effect=[tally, github]), patch.object(tally, "request", return_value=(payload, "")), patch("sys.stdout", new_callable=io.StringIO) as output:
            self.assertEqual(importer.main(), 0)
        self.assertEqual(github.calls, [])
        self.assertNotIn("private", output.getvalue())

    def test_empty_form_connection_check_succeeds_without_any_writes(self):
        tally = FakeTally()
        github = FakeGitHub()
        env = {"GITHUB_REF": "refs/heads/main", "GITHUB_REPOSITORY": REPO,
               "TALLY_FORM_ID": FORM, "TALLY_API_KEY": "key", "GITHUB_TOKEN": "token",
               "OPERATION": "list", "LIST_PAGE": "1"}
        with tempfile.TemporaryDirectory() as temp:
            summary_path = Path(temp) / "summary.md"
            env["GITHUB_STEP_SUMMARY"] = str(summary_path)
            with patch.dict(os.environ, env, clear=True), patch.object(importer, "JsonAPI", side_effect=[tally, github]), patch.object(tally, "request", return_value=({"submissions": [], "hasMore": False}, "")), patch("sys.stdout", new_callable=io.StringIO) as output:
                self.assertEqual(importer.main(), 0)
            self.assertIn("Completed list for 0 submissions", output.getvalue())
            self.assertIn("Tally connection verified", summary_path.read_text())
            self.assertIn("No issues were created", summary_path.read_text())
        self.assertEqual(github.calls, [])


if __name__ == "__main__":
    unittest.main()
