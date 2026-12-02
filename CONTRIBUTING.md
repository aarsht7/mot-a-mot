# Contributing

## Bugs, ideas and word suggestions

Use **Settings → Send feedback** in the app or the [feedback form](https://tally.so/r/X5WeyL). No account is needed. Keep personal information out of Summary and Details, which may be published after review; optional email and screenshots stay in the maintainer's feedback inbox.

GitHub users can also open an issue or use the [quick word list](https://github.com/aarsht7/mot-a-mot/issues/new?template=01-word-suggestions.yml) or [detailed word form](https://github.com/aarsht7/mot-a-mot/issues/new?template=02-detailed-word.yml).

For a quick suggestion, write one pair per line:

```text
umbrella | un parapluie
to choose | choisir
```

## Code changes

Keep pull requests focused and describe what changed and how it was checked. Follow the [build instructions](README.md#build). Check UI changes on a phone in both themes, with large text and TalkBack.

## Vocabulary changes

Edit `content/deck.json`. Keep existing IDs stable, check for duplicates and increment the deck `version` for every published update. Include the meaning, word type, topic and a translated example. Nouns need gender; verbs need all six tense tables. A1–C2 labels are editorial difficulty estimates. Use original examples or material you have permission to reuse.

Mark informal words and expressions with `informal: true`; other entries have no register tag. Run `python3 scripts/validate_deck.py`. Maintainers review suggestions before they reach the app.

## Maintainers

### Feedback

Review submissions in Tally, then use **Actions → Import reviewed Tally feedback** on `main`: `list` shows submission IDs, `preview` validates selected reports, and `import` creates issues. Review report text for private information before importing. Each run accepts at most ten IDs. Contact and attachment fields are excluded from issues.

The workflow uses the `TALLY_API_KEY` and `TALLY_FORM_ID` repository secrets. Form submissions do not automatically start workflows or create issues.

### Signed APK releases

Keep a permanent signing keystore and a secure backup. Configure these repository secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Never commit signing keys.

The public certificate fingerprint is pinned in `.github/user-signing-certificate.sha256`; release verification rejects a different signing identity.

Routine work builds Mot à Mot Dev only. Prepare a user APK only after an explicit user-release request: increase `versionCode` and `versionName`, then run **Actions → Prepare user Android release** on `main`, enter the version without `v` and type `PREPARE USER RELEASE`.

The workflow runs tests and release lint, builds and verifies the signed user APK, and attaches `mot-a-mot.apk` and `SHA256SUMS` to an unpublished draft release. Review the APK on a phone, including offline practice, large text, TalkBack, widget resizing and backup restore. Publish the draft only when publication is explicitly requested. Pushing tags does not build or publish a user APK.
