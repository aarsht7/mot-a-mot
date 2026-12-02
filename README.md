# Mot à Mot · Android

A quiet daily ritual for learning French, word by word. Native Kotlin and Jetpack Compose, Android 8.0 and later. Works offline, with no account, ads, analytics, Firebase, or Supabase.

## Download and install

[**Download the development APK**](https://github.com/aarsht7/mot-a-mot/releases/download/dev-latest/mot-a-mot-dev.apk) · [Release page](https://github.com/aarsht7/mot-a-mot/releases/tag/dev-latest)

Download **mot-a-mot-dev.apk** directly to your Android phone, open it, and allow installation from your browser or file manager if Android asks. No ZIP or extraction is required. On the release page, choose the `.apk` asset; GitHub's automatic **Source code** ZIP and tar archives contain the project source.

The development prerelease follows successful Android checks on `main`. It installs separately from the release app. Development signing keys can change between builds; if an update cannot be installed, export a progress backup before reinstalling and restore it afterwards. While this repository is private, downloads require a GitHub account with repository access.

## Android preview

The app and home-screen widget use the [French Blue, Cream & Cappuccino design system](docs/design-system.md). These previews are rendered from the native Android views under Robolectric. [Builds, test results and development APK downloads](https://github.com/aarsht7/mot-a-mot/actions/workflows/android.yml).

| Study · light | Study · dark | Conjugations |
| --- | --- | --- |
| ![Light theme card](docs/screenshots/study-light.png) | ![Dark theme card](docs/screenshots/study-dark.png) | ![Verb conjugation sheet](docs/screenshots/conjugation.png) |

The selected [stacked serif wordmark](docs/brand/README.md) is shared by the adaptive launcher icon, transparent app header and widget. The launcher follows the phone's appearance and supports themed icons; the header follows the app's selected appearance. The Study destination keeps its card symbol.

| Brand · light | Brand · dark |
| --- | --- |
| ![Launcher and transparent header in light mode](docs/screenshots/brand-light.png) | ![Launcher and transparent header in dark mode](docs/screenshots/brand-dark.png) |

[All words with future-scheduled reviews](docs/screenshots/study-all-words.png) · [A2 practice level](docs/screenshots/study-a2.png).

## Learn

- Think of the meaning, then tap the eye or card to reveal the English translation and an example sentence. Optional review controls use a cross for Again and a checkmark for Know it, with accessible descriptions.
- Swipe left to review again in ten minutes. Swipe right when you know it. Recall taking longer than your chosen threshold stays in Learning for tomorrow.
- Successful fast recalls are spaced at 1, 3, 7, 14, 30 and 60 days. This is a simple scheduling policy, not a calibrated FSRS model or a guarantee of mastery.
- Recall timing stops at reveal and pauses in the background or while a sheet is open. Listening and conjugation lookup count as help and keep a right swipe in Learning.
- Undo reverses your last swipe, including its schedule and daily count.
- Verb cards have a Conjugate control at the top: présent, passé composé, imparfait, futur simple, conditionnel and subjonctif. French verbs have no grammatical gender. Nouns show gender; adjectives include feminine-form notes where useful.
- Search both languages, choose English → French practice, and check your daily activity and vocabulary progress.
- Choose **Practice level → A1, A2, B1, B2, C1 or C2**, or **All levels**, in Study, Words or Settings. The choice is saved on the phone and filters every study mode and the word library. Cards show their level. Progress remains shared across levels; the Progress tab shows overall totals.
- The home filters have distinct scopes: Daily mix includes due reviews and unseen words; Learning includes missed or assisted/slow recalls; All words includes the full vocabulary even when its reviews are scheduled for later. Each filter shows its scope and queue count. A single word opened from the library is marked Selected word; tapping All words returns to the complete deck. Selecting an active full-deck filter preserves the current card; a completed All words session offers Start all words again.
- Choose system, light or dark appearance, gentler motion, a daily goal, haptics, and optional rating buttons. TalkBack also exposes review actions and displays buttons.

The deck contains **230 authored entries**, including **19 verbs with six tenses each**. All six levels have vocabulary, sentences and informal language: **96 A1, 34 A2 and 25 each at B1, B2, C1 and C2**. The latest expansion adds 150 entries, with original examples and usage notes that distinguish friendly conversation, slang, idioms and formal language. Search **Slang** in Words to find the informal collection. See [vocabulary coverage and references](docs/vocabulary.md).

Level labels are editorial estimates for the particular meaning and example, rather than official CEFR word certifications or a proficiency assessment. See [word-level guidance](docs/word-levels.md). Language corrections and difficulty refinements are welcome. Study cards measure the text against the available width, reduce the main prompt to a readable 20 sp floor, and grow vertically when necessary. Translations use an 18 sp floor; examples and notes wrap naturally. System text scaling remains enabled.

## Suggest new words

Use the [quick word suggestion form](https://github.com/aarsht7/mot-a-mot/issues/new?template=01-word-suggestions.yml) for one or several `English | French` pairs. Only the list is required; maintainers add and verify grammar, examples and conjugations. Use the [detailed entry form](https://github.com/aarsht7/mot-a-mot/issues/new?template=02-detailed-word.yml) if you already have those details. These GitHub forms require an account and repository access; issues become public if the repository is public. Suggestions are reviewed before they enter the deck.

Choose **Settings → Send feedback** to report a bug, suggest words or share an idea without an account. The [public feedback form](https://tally.so/r/X5WeyL) opens inside the app with dark navigation, screenshot selection, retry controls and an **Open in browser** fallback. Feedback needs internet; practice and progress remain offline. The form URL includes only the app, word-deck and Android versions, not progress or a device identifier.

Maintainers review submissions in Tally and use the manual **Import reviewed Tally feedback** workflow to turn selected reports into GitHub issues. See [the feedback setup guide](docs/feedback-setup.md). Raw submissions do not trigger GitHub jobs; contact and attachment fields are excluded from imported issues. See [the contribution guide](CONTRIBUTING.md) for the complete published-word format, including the suggested level.

## Practise on your home screen

Use **Settings → Add practice widget**, or long-press an empty space on the Android home screen, choose Widgets and find **Mot à Mot · 15-card practice**. Pinning support depends on the launcher; the widget picker is the fallback.

The widget starts at **4 × 2 cells** and can now shrink to a **2 × 2 placement**, subject to the launcher's grid. Long-press it and drag the resize handles. The minimum resize dimensions are 110 × 110 dp; native layout tests cover that minimum, 150 × 160 dp and 180 × 180 dp. Taller placements show the expanded card. The square layout keeps one 48 dp header action: its wordmark opens the app, and its undo arrow reverses the last review. At heights below 160 dp the header collapses to reserve space for reading and review controls; resizing taller restores it and any available undo. At large text settings, decorative metadata is reduced and the header's accessible description keeps the full language, gender and level. Existing placements retain their size until resized. Resizing keeps the current card, reading position and cooldown.

- Each widget keeps a deck of **15 distinct cards**, shown one at a time: ten vocabulary prompts and five example sentences. A smaller vocabulary produces a smaller deck. Unfinished decks stay in place until completed.
- Prompts and answers automatically size between **14 sp and 28 sp**, respecting the phone's text setting. If a sentence cannot fit at the readable minimum, the **next arrow** shows its next part. The eye appears after the final question part; rating controls appear after the final answer part. Text is preserved in full, rather than being ellipsized or reduced to tiny print. Reading parts does not add reviews or start the cooldown.
- Think of the answer, tap the **eye** to reveal, then choose the **cross** (Again) or **checkmark** (Know it). The **undo arrow** reverses the last widget review. All icons have accessible action names. Android launchers reserve horizontal swipes, so the widget uses tap controls.
- The **one-hour break starts after the fifteenth rating**, rather than when a deck is first opened. The finished screen shows when the next deck becomes available. Its **refresh icon** (New deck now) skips the wait.
- A persistent background task prepares the next deck after the hour. Android may delay it under battery-saving rules. Tapping the finished card also checks whether the hour has passed; New deck now is always available on a finished deck. An unread deck never rotates away on a timer.
- Reviews and daily activity are shared with the app and saved together with the card position. The widget works offline and resumes after process death or reboot. New decks prioritise due reviews and unseen words, avoiding the previous fifteen where the vocabulary allows.
- The launcher cannot measure attention time: Know it on a word is an explicit self-rating. A sentence provides context, so a correct sentence answer keeps the underlying word in Learning. There are no timed-recall penalties in the widget.
- System/light/dark appearance and practice direction follow app preferences. The current deck keeps its direction until the next deck, so an active question never flips languages unexpectedly. Resizing preserves progress.
- The widget uses the selected practice level. Changing level explicitly starts a fresh matching deck and keeps all completed reviews. A level with fewer than fifteen words produces a smaller deck; an empty level offers an Open app action. The one-hour break starts after the last card, even for a smaller deck.

Each placed widget has its own deck. Review data is shared across placements; undo never replaces a newer review from the app or another widget. No exact-alarm permission, account or network request is needed for practice.

| Widget · light | Widget · dark | Deck complete |
| --- | --- | --- |
| ![Home-screen question](docs/screenshots/widget-light.png) | ![Dark home-screen question](docs/screenshots/widget-dark.png) | ![Finished deck with refresh action](docs/screenshots/widget-complete.png) |

| 2 × 2 · light | 2 × 2 · dark |
| --- | --- |
| ![First readable part of the longest sentence in a light 2×2 widget](docs/screenshots/widget-2x2-longest-light.png) | ![First readable part of the longest sentence in a dark 2×2 widget](docs/screenshots/widget-2x2-longest-dark.png) |

The next arrow continues the same question; it does not advance to another card. [Full sentence in the app](docs/screenshots/study-longest-sentence.png).

## Build and test

Open the repository in a compatible Android Studio, or install JDK 17, Android SDK platform 36 and build tools 35.0.0. Set `ANDROID_HOME` or a local `sdk.dir` in the ignored `local.properties`.

```sh
python3 scripts/validate_deck.py
python3 scripts/check_theme_contrast.py
python3 scripts/generate_brand_assets.py --check
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The checked-in Gradle 8.13 wrapper, AGP 8.13.2, Kotlin 2.2.21 and Compose BOM 2025.10.01 pin the build baseline. Tests cover scheduling, level filtering and backup compatibility, recall timing, deck validation, real Compose reveal/swipe/undo interactions, conjugations, dark mode, the widget's fifteen-card limit, cooldown, manual refresh, stale taps, undo and concurrent progress transactions. UI tests run under Robolectric with native graphics and save screenshots in `app/build/screenshots/`.

Every app or workflow change pushed to `main` runs these checks in GitHub Actions and uploads test reports, screenshots, and a **development APK**. After all checks pass, the APK and SHA-256 checksum are published to the rolling [`dev-latest` prerelease](https://github.com/aarsht7/mot-a-mot/releases/tag/dev-latest), providing a plain APK download. Pull requests do not publish releases. Development builds use `com.aarsht7.motamot.dev` and are separate from release installations. Their automatically generated debug keys are not a stable public update channel.

## GitHub distribution

GitHub is the public source and distribution channel; the Android app runs on the phone.

For this account-free distribution design, the repository must be public: the app's word-deck request does not authenticate to GitHub. A private repository restricts the issue forms and raw word-deck URL to authorized access. Alternatively, publish the deck at a separate public location and update the app's deck URL. A public contribution form can receive suggestions regardless of repository visibility.

| Item | Location | How updates work |
| --- | --- | --- |
| App | GitHub Releases, signed APK | Settings → Check app updates opens a newer public release. Android asks the user to install it. |
| Words | `content/deck.json` on `main` | Settings → Update words validates and atomically caches a newer deck version. No APK rebuild is required. |
| Learning progress | Private app storage | Atomic local saves. Export/restore JSON backups through Android's file picker. |

Words are fetched only on request, over HTTPS, without an API token. Missing network, malformed decks, oversized files and unsupported schemas leave the offline deck available. Stable IDs preserve schedules when content changes. Public distribution does **not** make personal progress public. The app has no signup or cross-device sync; export and restore backups to move progress.

### Publish a release

1. Generate a release signing keystore privately using Android Studio's signed APK wizard or `keytool`. Back it up securely; keep the same key for every release. Never commit it.
2. Set these GitHub Actions repository secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
3. Increase `versionCode` and `versionName` in `app/build.gradle.kts` for every app update. Commit the change, then push a matching tag such as `v0.3.0`.
4. The release workflow checks the version and secrets, runs tests and lint, builds a signed APK, and publishes **mot-a-mot.apk** as a direct download with SHA-256 checksums. Missing signing secrets stop the release; no unsigned APK is published. Download the APK under **Assets**; the source-code archives are not needed for installation.

Public sideloading requires Android's installation consent and may be subject to Android developer-verification requirements for the user's region and device. Check the [official distribution guidance](https://developer.android.com/distribute/marketing-tools/alternative-distribution) and [developer verification guidance](https://developer.android.com/developer-verification) before wider distribution.

### Update the word deck

Edit `content/deck.json`, keep existing IDs stable, increment `version`, run `python3 scripts/validate_deck.py`, and push to `main`. Review French, translation, noun gender, examples and all six-person conjugation tables before publishing. The validator checks structure; it cannot check the truth of a translation. App-side validation allows up to 5,000 words and 2 MiB. Higher limits require an app change.

## Data and recovery

Progress is local to this Android app, survives ordinary signed app updates, and is removed when the app is uninstalled or its data is cleared. Android cloud backup is disabled. Use Settings → Export backup before moving phones. Restore replaces local progress after confirmation. The archived website's browser-local backup format is different; Android import does not claim compatibility.

Exports contain learning progress and preferences, and omit launcher-specific widget IDs and active decks. Restoring a backup keeps widgets already placed on this device. Removing a widget discards its deck but keeps its completed reviews.

Unreadable progress is copied to a recovery file in private app storage before a fresh session starts. Unknown word IDs in backups remain preserved when decks change. Daily goals count reviews; revisiting the same word is another review.

## Previous version

The complete earlier static website and its history are preserved on [`archive/web-2026-12-01`](https://github.com/aarsht7/mot-a-mot/tree/archive/web-2026-12-01), starting at `fa371fcebcceae9ab57c3d4e0d7a775cdccb32eb`. The Android project replaces the files on `main` with a normal descendant commit; history is not force-pushed.

## Design and contributions

Cream and navy matte surfaces, French blue actions, restrained cappuccino accents, platform typography, a serif word face, generous touch targets and direct manipulation keep attention on the word. Green indicates known words and muted red indicates review-again states. The [design system](docs/design-system.md) documents the shared tokens and local contrast audit. Spring motion follows drag velocity and can be interrupted before a review is committed. Android font scaling and system animation settings are respected; the app adds a gentler-motion preference.

Review changes on a real phone with TalkBack, large text, gesture navigation, a small screen, landscape, offline mode and both themes before a broad release. Automated screenshots do not prove physical-device polish or pronunciation availability.

MIT licensed. See [ATTRIBUTION.md](ATTRIBUTION.md).
