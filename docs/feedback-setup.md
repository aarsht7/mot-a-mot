# Mot à Mot: Tally and GitHub Actions setup

Maintainer setup for `aarsht7/mot-a-mot`. The repository includes the importer, its manual workflow, offline tests and a separate read-only connection check.

Users submit feedback without a GitHub account. Tally holds the reports. You review the reports, then manually run a GitHub Action to import the selected reports as issues. No Make account, Make credits, webhook receiver or app backend is involved.

If you already activated a Tally-to-Make scenario, turn it off and disconnect that form integration before switching to this process; otherwise the old flow could continue consuming Make credits.

The prepared workflow has three operations:

| Operation | What it does |
| --- | --- |
| `list` | Reads one page of up to 25 completed submissions and shows only submission IDs and UTC timestamps in the workflow summary. |
| `preview` | Checks one to ten selected submission IDs, the form fields, required GitHub labels and existing imports. Creates no issues. It does not display report contents. |
| `import` | Creates GitHub issues for the selected, validated submissions that have not already been imported. |

## 1. Create your Tally account and form

1. Sign up or sign in at [Tally](https://tally.so/). Only the maintainer needs an account.
2. Choose **New form** and start with a blank form.
3. Use the title **Mot à Mot — Feedback & word suggestions**.
4. Add this introduction:

> Report a problem, suggest French words, or share an idea. No account is needed. Report text and the optional summary may be published on GitHub after review. Optional contact email and screenshot fields stay in our feedback inbox. Please keep personal information out of the report text.

5. Add the following questions using the **+** button or `/` menu. Keep the question names unique and use the exact names below; the importer maps answers using these names.

| Question name | Question type | Required? |
| --- | --- | --- |
| `Feedback type` | Single-select dropdown | Yes |
| `Summary` | Short answer | No |
| `Details` | Long answer | Yes |
| `Screenshot` | File upload; images only | No |
| `Contact email` | Email | No |

Use exactly these dropdown options: **Bug report**, **Words or correction**, **Feature suggestion**.

For `Details`, add this helper text:

> Bug: explain what happened, what you expected and the steps to reproduce it. Words: paste one English | French pair per line; suggested levels and context are optional. Idea: describe your suggestion and how it would help.

Example word list:

```text
umbrella | un parapluie
to choose | choisir
See you tomorrow! | À demain !
```

Use Tally's normal text limit controls if available. The importer accepts at most 20,000 characters in Details and 160 in Summary; longer entries fail validation without silently cutting the report text.

## 2. Add optional app context and CAPTCHA

1. Type `/hidden` and add four hidden field names:

```text
app_version
deck_version
android_version
word_id
```

These are optional. The Android app supplies `app_version`, `deck_version` (when available) and `android_version` through URL parameters. `word_id` remains empty for the general Settings feedback screen. Ordinary browser submissions may leave all four empty. These parameters provide context, not trusted evidence about a report.

2. Type `/recaptcha` immediately before the submit button. This adds a bot check at the form boundary.
3. Do not use a blanket one-submission-per-person restriction: the same user may need to report another bug later. CAPTCHA reduces spam but does not guarantee that all spam is blocked.
4. Add a Thank You page. Suggested message: **Thanks — your feedback is waiting for maintainer review.** You can also type `@` and choose **Submission ID** to show the respondent their reference number.
5. In Tally's free basic customization controls, use the app's fixed dark palette: background `#0F192B`, text `#F5EDE0`, primary/button `#8AB4E8`, button text `#0F192B`, and cappuccino `#C4A484` where a decorative accent is available. Use surface `#1E2D45` for fields/cards if the controls expose it. Upload [the transparent dark wordmark](brand/wordmark-dark.png) as the form logo. Preview input text, errors and buttons for readable contrast. Keep Tally branding. This setup uses no Pro subscription or custom CSS; the app does not override the hosted form's styling.

## 3. Publish and record the form ID

1. Preview the form, including on a phone.
2. Click **Publish**, then **Share** and copy the normal respondent URL.
3. A standard URL such as `https://tally.so/r/AbC123` has form ID `AbC123`. Record the original form ID, not a custom-domain URL, submission ID or signed private preview link. Case matters.
4. Open the published form in an incognito/private window. Submit a harmless test report and confirm no respondent signup is required. Add a dummy email and optional test image so the later privacy check can verify that those fields are excluded.

Do not connect Make or configure a submission webhook. A form submission should only be saved in Tally.

## 4. Inspect the repository files

These files are included on `main`:

| File | Repository path |
| --- | --- |
| `import_tally_feedback.py` | `scripts/import_tally_feedback.py` |
| `import-tally-feedback.yml` | `.github/workflows/import-tally-feedback.yml` |
| `test_import_tally_feedback.py` | `tests/test_import_tally_feedback.py` |
| `feedback-checks.yml` | `.github/workflows/feedback-checks.yml` |

The import workflow only permits execution from `main` and has only a `workflow_dispatch` trigger. The separate **Feedback importer checks** workflow runs offline tests when importer files change. On trusted `main` pushes it also reads one page from the configured Tally form using `list`; that job has only read permissions and cannot create GitHub issues. Pull requests run synthetic tests without Tally credentials. Neither workflow is triggered by form submissions.

The optional tests use only Python's standard library. Run them from the repository root with:

```sh
python3 -m unittest discover -s tests -p test_import_tally_feedback.py -v
```

## 5. Create the Tally API key and store it as a secret

1. In Tally, open **Settings → API keys**.
2. Choose **Create API key**. Give it a name such as **Mot à Mot reviewed feedback import**.
3. Copy the generated key. Enter it directly into GitHub's secret field in the following steps.
4. In `aarsht7/mot-a-mot`, open **Settings → Secrets and variables → Actions → Secrets**.
5. Click **New repository secret**.
6. Set the name to `TALLY_API_KEY` and paste the key as its value. Click **Add secret**.

Tally's current API keys inherit the creating user's permissions across that user's resources; they are not restricted to one form. Treat the key as an account credential. The importer itself reads only the configured form. Do not commit the key, put it in a workflow input, paste it into chat, or add it to the APK.

No additional GitHub personal access token is needed. The workflow uses the built-in `GITHUB_TOKEN` with `contents: read` and `issues: write`. Leave other workflows' permissions alone.

## 6. Configure the form ID

1. Stay in **Settings → Secrets and variables → Actions**.
2. Open **Secrets → New repository secret**, or **Variables → New repository variable**.
3. Name it `TALLY_FORM_ID`.
4. Set its value to the form ID from Step 3, for example `AbC123`.
5. Save it. Do not paste the whole form URL into this field.

The workflow accepts `TALLY_FORM_ID` as either a secret or a variable; a secret takes precedence if both exist. Keep `TALLY_API_KEY` in Secrets. There is no need to move an already-configured form ID between the two tabs.

## 7. Prepare GitHub issue labels

Open **Issues → Labels** and create any missing labels below. Reuse existing labels with these names.

```text
bug
vocabulary
enhancement
needs-triage
from-tally
```

| Feedback type | Labels applied |
| --- | --- |
| Bug report | `bug`, `needs-triage`, `from-tally` |
| Words or correction | `vocabulary`, `needs-triage`, `from-tally` |
| Feature suggestion | `enhancement`, `needs-triage`, `from-tally` |

The importer validates these labels; it does not create labels or change repository settings.

## 8. List IDs and check the connection

1. Open the repository's **Actions** tab.
2. Select **Import reviewed Tally feedback** in the sidebar.
3. Click **Run workflow**.
4. Choose branch `main`, operation `list`, and list page `1`. Leave `submission_ids` empty.
5. Click **Run workflow** and wait for the run to finish.
6. Open the completed run and read its **Summary**. It lists at most 25 completed submission IDs with UTC timestamps. It does not show names, email addresses, answers, signed links or images.
7. If more results are available, run `list` again with `list_page` set to `2`, then `3`, and so on. It fetches one page per manual run, never the entire inbox automatically.
8. Open Tally's **Submissions** tab to read the actual reports. Match timestamps to identify your own test report; Tally may display your local timezone while the workflow summary uses UTC. The optional Submission ID on your test report's Thank You page provides a direct reference.

Keep raw feedback review in Tally. The listing operation deliberately avoids publishing report previews in Actions logs, which may become public with the repository.

## 9. Preview one reviewed submission

1. Copy your test report's submission ID.
2. Run the same workflow again with operation `preview`.
3. Enter the ID in `submission_ids`; the list page value is ignored for this operation.
4. Open the run Summary. It should show **Ready** and the recognized feedback type. This checks the selected report, field mapping, labels and duplicate index without creating issues.
5. If it says **Already imported**, the workflow found the existing issue and will not import it again.

Preview validates the mapping, not the privacy of arbitrary free text. Read Summary and Details in Tally yourself: if someone put an email or other private information into those fields, do not approve that submission for automatic import. Write a sanitized GitHub issue manually instead.

## 10. Import the report and verify it once

1. Run the workflow with operation `import` and the same reviewed submission ID.
2. Open the issue link in the run Summary.
3. Check that the report text, optional app context and labels are correct.
4. Confirm the dummy Contact email and Screenshot fields, respondent identifiers, PDF links and private preview links are absent.
5. Repeat with one test submission for each feedback type to check all three categories.
6. Run `preview` again for an imported ID. It should say **Already imported**; this checks repeat protection without another write.
7. Close test issues when finished. Keep the hidden import marker at the end of their issue body so repeat protection continues to recognize them, including after closure.

For a batch, enter up to ten reviewed IDs separated by spaces, commas or newlines. More than ten are rejected before any API import. A batch is validated before issue creation begins. If a network failure interrupts creation partway through, inspect the issues already created, then rerun the same IDs; intact import markers let the workflow skip completed imports.

## 11. Use it day to day

1. Read incoming reports in Tally.
2. Discard spam from consideration; it does not need to be sent to GitHub.
3. Use `list` to obtain the IDs you need.
4. Select up to ten reviewed reports.
5. Run `preview`, then `import` for those IDs.
6. Work through the resulting GitHub issues normally. Review and verify vocabulary before editing `content/deck.json`; publishing new words remains a separate maintainer action.

Submitted forms cannot start a GitHub job. Only someone with repository write access can run this workflow. Each run has a five-minute timeout, serialized import execution, bounded API reads and a maximum of ten imported submissions. The cap is per run, not a daily total. A maintainer can intentionally run another batch.

Spam can still clutter the Tally inbox and remains subject to Tally's service limits and fair-use policies. It cannot consume one GitHub Actions run per submission with this configuration. Private-repository Actions usage still counts against the owner's included compute usage; standard hosted runners for public repositories are free under GitHub's current billing rules.

## 12. Use the form inside the Android app

The published respondent link is [https://tally.so/r/X5WeyL](https://tally.so/r/X5WeyL), with form ID `X5WeyL`. **Settings → Send feedback** opens this form inside a dedicated Android screen. The native screen always uses Mot à Mot's dark colors, independently of the appearance selected for practice. Set the hosted form's dark appearance in Tally using Step 2. The API key belongs in GitHub Secrets and is never needed on the phone.

The screen supports the Android file picker for optional screenshot uploads without storage or camera permissions. It offers retry after a main-page network/HTTP failure and an accessible browser button at all times. Retry starts a fresh GET rather than repeating a submitted form. Rotation retains the current form; leaving the screen or Android reclaiming the process may discard an unfinished draft. External HTTPS links tapped in the form open in the browser. The WebView has no native JavaScript bridge or local-file access and cancels certificate errors.

Automated Android tests check version-only URL context, navigation restrictions, connection errors, retry, browser fallback and file selection/cancellation with synthetic data. They do not submit a live report. Before release, test the actual CAPTCHA, screenshot upload, keyboard, dark styling, TalkBack and large text on a real phone; then review any intentional sample response in Tally before using the import workflow. No form response automatically creates a GitHub issue.

## Troubleshooting

| Result | Check |
| --- | --- |
| Workflow missing / no Run workflow button | Commit the workflow file on `main`, then refresh Actions. Check repository Actions are enabled. |
| Run skipped | Select branch `main`. |
| Missing TALLY_API_KEY | Add `TALLY_API_KEY` under Actions **Secrets**, not Variables. |
| Invalid TALLY_FORM_ID | Add the original form ID under Actions **Variables**, not a full URL. Preserve case. |
| Tally HTTP 401/403 | Check the key and the Tally user's access to the form. Replace a revoked key in GitHub Secrets. |
| Tally HTTP 404 | Check both the form ID and selected submission IDs. |
| Missing/empty Details or Feedback type | Use the exact unique question names and the three supported dropdown options. |
| Create these GitHub issue labels first | Create the named labels in Issues → Labels. |
| GitHub HTTP 403 | Check that repository/organization policy permits the workflow's `issues: write` permission; Issues must be enabled. |
| GitHub HTTP 422 | Check Issues are enabled, required labels exist and API limits are not being hit. |
| Duplicate check reached 1,000 issues/PRs | The script stops rather than risk missing old imports. Increase its bounded index limit with a code review or migrate to a durable import ledger. |
| Ready, but no issue | `preview` intentionally creates no issue. Use `import` after reviewing the report. |

The tests cover synthetic API responses, privacy checks, an empty form, preview/list behavior, batch limits and repeat imports. A read-only check against an empty form verifies the credentials and form access, but not the mapping of answered questions or issue creation. Complete Steps 8–10 with a harmless sample response before relying on those operations.

## Official references

- [Tally form creation](https://tally.so/help/create-a-form)
- [Tally CAPTCHA](https://tally.so/help/recaptcha)
- [Tally hidden fields](https://tally.so/help/hidden-fields)
- [Tally Thank You page and Submission ID](https://tally.so/help/how-to-create-a-thank-you-page)
- [Tally API keys and their current scope](https://developers.tally.so/api-reference/api-keys)
- [Tally submission listing](https://developers.tally.so/api-reference/endpoint/forms/submissions/list)
- [Tally single-submission retrieval](https://developers.tally.so/api-reference/endpoint/forms/submissions/get)
- [GitHub Actions secrets](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets)
- [GitHub workflow manual runs](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow)
- [GitHub built-in workflow token](https://docs.github.com/en/actions/tutorials/authenticate-with-github_token)
- [GitHub Actions billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions)
