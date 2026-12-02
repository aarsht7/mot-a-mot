# Mot à Mot

Offline French practice for Android 8.0 and later. No ads or account required. Learning progress stays on your device.

[**Download the development APK**](https://github.com/aarsht7/mot-a-mot/releases/download/dev-latest/mot-a-mot-dev.apk) · [Releases](https://github.com/aarsht7/mot-a-mot/releases) · [Build status](https://github.com/aarsht7/mot-a-mot/actions/workflows/android.yml)

## Install

Download the `.apk` on your Android phone, open it and allow installation from your browser or file manager when prompted. No ZIP extraction is needed. Downloads require repository access while the repository is private.

Development builds install separately from the release app. Export a backup in Settings before reinstalling or moving phones; restore it afterwards.

## Preview

| Light | Dark |
| --- | --- |
| ![Study in light mode](docs/screenshots/study-light.png) | ![Study in dark mode](docs/screenshots/study-dark.png) |

## Practice

- Swipe left to review again or right when you know it. Slow or assisted recall stays in Learning.
- Reveal translations, hear pronunciation, look up verb conjugations and undo a review.
- Choose Daily mix, Learning or All words, with A1–C2 level filters and an Include informal checkbox.
- Practice from the home-screen widget, with progress shared with the app.
- Choose light, dark or system appearance, and export or restore a local backup.

## Feedback and contributions

Use **Settings → Send feedback** or the [feedback form](https://tally.so/r/X5WeyL) to report bugs, suggest words or share an idea. Feedback needs an internet connection; no account is required.

See [CONTRIBUTING.md](CONTRIBUTING.md) for code and vocabulary contributions.

## Build

Use JDK 17, Android SDK platform 36, build tools 35.0.0 and Python 3. Configure `ANDROID_HOME` or `sdk.dir` in `local.properties`.

```sh
python3 scripts/validate_deck.py
python3 scripts/check_theme_contrast.py
python3 scripts/generate_brand_assets.py --check
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Successful checks on `main` also publish the development APK linked above.

## License

[MIT](LICENSE). See [third-party notices](ATTRIBUTION.md) for the wordmark and icons.
