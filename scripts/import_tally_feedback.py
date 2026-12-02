#!/usr/bin/env python3
"""Import up to ten maintainer-selected Tally submissions. Python standard library only."""

import json
import os
import re
import sys
import urllib.error
import urllib.request
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path

MAX_SUBMISSIONS = 10
MAX_ISSUE_PAGES = 10  # At most 1,000 existing issues/PRs; stop if the index is incomplete.
MAX_RESPONSE_BYTES = 4 * 1024 * 1024
ID_PATTERN = re.compile(r"[A-Za-z0-9_-]{1,128}\Z")
REPO_PATTERN = re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+\Z")
FOOTER_PATTERN = re.compile(r"<!-- mot-a-mot-tally:([A-Za-z0-9_-]+):([A-Za-z0-9_-]+) -->\s*\Z")
CATEGORIES = {
    "bug report": ("Bug report", "Bug", "bug"),
    "words or correction": ("Words or correction", "Vocabulary", "vocabulary"),
    "feature suggestion": ("Feature suggestion", "Idea", "enhancement"),
}
PUBLIC_FIELDS = {
    "feedback type", "summary", "details", "app_version", "deck_version",
    "android_version", "word_id",
}
CONTEXT_FIELDS = ("app_version", "deck_version", "android_version", "word_id")


class ImportFailure(Exception):
    """An error whose message is safe for public workflow logs."""


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None  # Never forward credentials through a redirect.


class JsonAPI:
    def __init__(self, origin, token, service, headers=None):
        self.origin = origin
        self.service = service
        self.headers = {
            "Authorization": "Bearer " + token,
            "Accept": "application/json",
            "User-Agent": "mot-a-mot-feedback-importer",
            **(headers or {}),
        }
        self.opener = urllib.request.build_opener(NoRedirect())

    def request(self, method, path, payload=None):
        if not path.startswith("/") or path.startswith("//"):
            raise ImportFailure("Invalid API path.")
        data = None if payload is None else json.dumps(payload).encode("utf-8")
        headers = dict(self.headers)
        if data is not None:
            headers["Content-Type"] = "application/json"
        request = urllib.request.Request(self.origin + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=10) as response:
                raw = response.read(MAX_RESPONSE_BYTES + 1)
                link = response.headers.get("Link", "")
        except urllib.error.HTTPError as error:
            # Error bodies can contain private submissions or signed URLs. Never log them.
            raise ImportFailure(f"{self.service} returned HTTP {error.code}; check access, IDs and configuration.") from None
        except (urllib.error.URLError, TimeoutError, OSError):
            raise ImportFailure(f"{self.service} request failed; check the service and retry after reviewing existing issues.") from None
        if len(raw) > MAX_RESPONSE_BYTES:
            raise ImportFailure(f"{self.service} response exceeded the size limit.")
        try:
            return json.loads(raw), link
        except (ValueError, UnicodeError):
            raise ImportFailure(f"{self.service} returned invalid JSON.") from None


def identifier(value, name):
    if not isinstance(value, str) or not ID_PATTERN.fullmatch(value):
        raise ImportFailure(f"{name} must be an ID, not a URL; use only letters, digits, underscores or hyphens.")
    return value


def selected_ids(raw):
    if len(raw) > 2000:
        raise ImportFailure("The submission ID input is too long.")
    parts = re.split(r"[\s,]+", raw.strip()) if raw.strip() else []
    if not parts or len(parts) > MAX_SUBMISSIONS:
        raise ImportFailure("Select between one and ten submission IDs per run.")
    return list(dict.fromkeys(identifier(part, "Submission ID") for part in parts))


def text(value, field, limit, required=False):
    if value is None:
        value = ""
    if not isinstance(value, str):
        raise ImportFailure(f"The {field} field must contain text.")
    value = value.replace("\r\n", "\n").replace("\r", "\n").strip()
    if any(ord(char) < 32 and char not in "\n\t" for char in value):
        raise ImportFailure(f"The {field} field contains unsupported control characters.")
    if len(value) > limit:
        raise ImportFailure(f"The {field} field exceeds the import length limit.")
    if required and not value:
        raise ImportFailure(f"The {field} field is missing or empty; check the form question names.")
    return value


def field_name(value):
    return " ".join(str(value).split()).casefold()


def feedback_category(question, response):
    candidates = [response.get("formattedAnswer")]
    raw = response.get("answer")
    options = {
        str(field.get("uuid")): field.get("title")
        for field in question.get("fields", []) if isinstance(field, dict)
    }
    if isinstance(raw, list) and len(raw) == 1:
        raw = raw[0]
    if isinstance(raw, str):
        candidates.extend([options.get(raw), raw])
    for candidate in candidates:
        if isinstance(candidate, str) and field_name(candidate) in CATEGORIES:
            return CATEGORIES[field_name(candidate)]
    raise ImportFailure("Feedback type must be Bug report, Words or correction, or Feature suggestion.")


def fenced(value):
    # Treat reports as text: no active Markdown images, HTML or mention formatting.
    longest = max((len(run) for run in re.findall(r"`+", value)), default=0)
    fence = "`" * max(3, longest + 1)
    return f"{fence}text\n{value}\n{fence}"


@dataclass
class Report:
    submission_id: str
    category: str
    title: str
    body: str
    labels: list


def parse_report(payload, form_id, submission_id):
    if not isinstance(payload, dict) or not isinstance(payload.get("submission"), dict):
        raise ImportFailure("Unexpected Tally submission response; check the API schema.")
    submission = payload["submission"]
    if submission.get("id") != submission_id or submission.get("formId") != form_id:
        raise ImportFailure("Tally returned a submission for a different form or ID.")
    if submission.get("isCompleted") is not True:
        raise ImportFailure("Only completed Tally submissions can be imported.")
    if not isinstance(payload.get("questions"), list) or not isinstance(submission.get("responses"), list):
        raise ImportFailure("Tally returned an unexpected question or answer structure.")
    questions = {}
    for question in payload["questions"]:
        if not isinstance(question, dict):
            continue
        name = field_name(question.get("title", ""))
        if name not in PUBLIC_FIELDS:
            continue  # Contact email, screenshots, names and other fields never enter the issue.
        if name in questions:
            raise ImportFailure("Mapped form question names must be unique.")
        kind = str(question.get("type", "")).upper()
        if any(private in kind for private in ("EMAIL", "PHONE", "FILE", "SIGNATURE", "PAYMENT")):
            raise ImportFailure("A public import field uses a private or attachment question type.")
        questions[name] = question
    responses = {response.get("questionId"): response for response in submission["responses"] if isinstance(response, dict)}
    values = {}
    category = None
    for name, question in questions.items():
        response = responses.get(question.get("id"), {})
        if name == "feedback type":
            category = feedback_category(question, response)
        else:
            raw = response.get("answer")
            if name in CONTEXT_FIELDS and isinstance(raw, (int, float)) and not isinstance(raw, bool):
                raw = str(raw)
            values[name] = text(raw, name, 20000 if name == "details" else 160, name == "details")
    if category is None:
        raise ImportFailure("Missing Feedback type question; use the exact form question names in the guide.")
    details = text(values.get("details"), "details", 20000, True)
    label, prefix, issue_label = category
    summary = values.get("summary", "")
    title_text = " ".join(summary.split()) if summary else "Tally submission " + submission_id
    # Keep titles on one line and disable accidental mention handles.
    title = f"[{prefix}] {title_text}".replace("@", "＠")[:180]
    sections = [
        "Submitted through the Mot à Mot feedback form after maintainer review.",
        "## Feedback type\n" + label,
    ]
    if summary:
        sections.append("## Summary\n" + fenced(summary))
    sections.append("## Details\n" + fenced(details))
    context = "\n".join(name + ": " + values[name] for name in CONTEXT_FIELDS if values.get(name))
    if context:
        sections.append("## App context\n" + fenced(context))
    sections.extend([
        "Contact and attachment fields are excluded from this issue.",
        "Tally submission ID: `" + submission_id + "`",
        f"<!-- mot-a-mot-tally:{form_id}:{submission_id} -->",
    ])
    return Report(submission_id, label, title, "\n\n".join(sections), [issue_label, "needs-triage", "from-tally"])


def existing_imports(github, repo, form_id):
    found = {}
    for page in range(1, MAX_ISSUE_PAGES + 1):
        issues, link = github.request("GET", f"/repos/{repo}/issues?state=all&sort=created&direction=desc&per_page=100&page={page}")
        if not isinstance(issues, list):
            raise ImportFailure("Unexpected GitHub issues response.")
        for issue in issues:
            if "pull_request" in issue or issue.get("user", {}).get("login") != "github-actions[bot]":
                continue
            match = FOOTER_PATTERN.search(issue.get("body") or "")
            if match and match.group(1) == form_id:
                number = issue.get("number")
                if isinstance(number, int) and not isinstance(number, bool):
                    found[match.group(2)] = f"https://github.com/{repo}/issues/{number}"
        if 'rel="next"' not in link:
            return found
    raise ImportFailure("Duplicate checking reached 1,000 issues/PRs. Increase the checked index limit or migrate the import ledger before importing more.")


def check_labels(github, repo, reports):
    needed = {label for report in reports for label in report.labels}
    if not needed:
        return
    available = set()
    for page in range(1, 4):
        labels, link = github.request("GET", f"/repos/{repo}/labels?per_page=100&page={page}")
        if not isinstance(labels, list):
            raise ImportFailure("Unexpected GitHub labels response.")
        available.update(label.get("name") for label in labels if isinstance(label, dict))
        if needed <= available or 'rel="next"' not in link:
            break
    missing = needed - available
    if missing:
        raise ImportFailure("Create these GitHub issue labels first: " + ", ".join(sorted(missing)))


def run_import(tally, github, repo, form_id, ids, dry_run):
    existing = existing_imports(github, repo, form_id)
    rows = [(sid, "Already imported", existing[sid]) for sid in ids if sid in existing]
    reports = []
    # Validate the entire selected batch before creating any issue.
    for sid in ids:
        if sid not in existing:
            payload, _ = tally.request("GET", f"/forms/{form_id}/submissions/{sid}")
            reports.append(parse_report(payload, form_id, sid))
    check_labels(github, repo, reports)
    for report in reports:
        if dry_run:
            rows.append((report.submission_id, "Ready: " + report.category, "Preview only"))
            continue
        issue, _ = github.request("POST", f"/repos/{repo}/issues", {
            "title": report.title, "body": report.body, "labels": report.labels,
        })
        number = issue.get("number") if isinstance(issue, dict) else None
        if not isinstance(number, int) or isinstance(number, bool):
            raise ImportFailure("GitHub returned an unexpected issue result. Check Issues before retrying.")
        url = f"https://github.com/{repo}/issues/{number}"
        rows.append((report.submission_id, "Imported", url))
        print("Created issue: " + url)
    return rows


def list_submission_ids(tally, form_id, page):
    if not re.fullmatch(r"[0-9]{1,5}", page) or not 1 <= int(page) <= 10000:
        raise ImportFailure("List page must be a number from 1 to 10000.")
    payload, _ = tally.request("GET", f"/forms/{form_id}/submissions?filter=completed&limit=25&page={int(page)}")
    if not isinstance(payload, dict) or not isinstance(payload.get("submissions"), list):
        raise ImportFailure("Unexpected Tally submission list response.")
    if len(payload["submissions"]) > 25:
        raise ImportFailure("Tally returned more submissions than the requested page size.")
    rows = []
    for submission in payload["submissions"]:
        if not isinstance(submission, dict) or submission.get("formId") != form_id or submission.get("isCompleted") is not True:
            raise ImportFailure("Tally returned an unexpected form or incomplete submission in the listing.")
        sid = identifier(submission.get("id"), "Tally submission ID")
        stamp = submission.get("submittedAt")
        try:
            parsed = datetime.fromisoformat(stamp.replace("Z", "+00:00"))
            if parsed.tzinfo is None:
                raise ValueError()
            stamp = parsed.astimezone(timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")
        except (ValueError, AttributeError, TypeError):
            stamp = "timestamp unavailable"
        rows.append((sid, "Submitted: " + stamp, "List only"))
    return rows, payload.get("hasMore") is True


def main():
    try:
        if os.environ.get("GITHUB_REF") != "refs/heads/main":
            raise ImportFailure("Run this workflow from main.")
        repo = os.environ.get("GITHUB_REPOSITORY", "")
        if not REPO_PATTERN.fullmatch(repo):
            raise ImportFailure("Missing or invalid GITHUB_REPOSITORY.")
        form_id = identifier(os.environ.get("TALLY_FORM_ID", "").strip(), "TALLY_FORM_ID")
        operation = os.environ.get("OPERATION", "list")
        if operation not in ("list", "preview", "import"):
            raise ImportFailure("Operation must be list, preview or import.")
        tally_key = os.environ.get("TALLY_API_KEY", "").strip()
        github_key = os.environ.get("GITHUB_TOKEN", "").strip()
        if not tally_key or not github_key:
            raise ImportFailure("Missing TALLY_API_KEY secret or workflow GITHUB_TOKEN.")
        tally = JsonAPI("https://api.tally.so", tally_key, "Tally", {"tally-version": "2025-02-01"})
        github = JsonAPI("https://api.github.com", github_key, "GitHub", {"Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2026-03-10"})
        more = False
        if operation == "list":
            rows, more = list_submission_ids(tally, form_id, os.environ.get("LIST_PAGE", "1"))
        else:
            ids = selected_ids(os.environ.get("SUBMISSION_IDS", ""))
            rows = run_import(tally, github, repo, form_id, ids, operation == "preview")
        summary = "# Reviewed Tally feedback\n\n| Submission ID | Result | Issue |\n| --- | --- | --- |\n"
        summary += "\n".join(f"| `{sid}` | {status} | {url} |" for sid, status, url in rows) + "\n"
        if operation == "list":
            summary += "\nReview the actual report text in Tally before choosing IDs to import.\n"
            if not rows:
                summary += "\nTally connection verified. No completed submissions were found on this page. No issues were created.\n"
            if more:
                summary += "\nMore results are available; run list again with the next list_page value.\n"
        summary += "\nRaw answers, contact fields and attachment links were not written to workflow logs.\n"
        if os.environ.get("GITHUB_STEP_SUMMARY"):
            Path(os.environ["GITHUB_STEP_SUMMARY"]).write_text(summary, encoding="utf-8")
        print(f"Completed {operation} for {len(rows)} submissions.")
        return 0
    except ImportFailure as error:
        print("::error::" + str(error))
        return 1
    except Exception:
        # Do not let a traceback expose a submission value or an authenticated URL.
        print("::error::Unexpected importer error. No raw submissions were logged; check the API schema and script tests.")
        return 1


if __name__ == "__main__":
    sys.exit(main())
