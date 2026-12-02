# Mot à Mot wordmark

The brand uses a stacked **Mot à / Mot** serif wordmark with a warm curved underline. The launcher, app header and widget use the same outlined geometry.

- `wordmark.svg` is the editable vector master. Its background is transparent.
- [wordmark-dark.png](wordmark-dark.png) is a 200 × 200 transparent PNG export for dark backgrounds, including the Tally feedback form. It preserves the approved outlined geometry and uses `mot_dark_brand_ink` and `mot_dark_brand_accent` from the centralized color tokens. Download the PNG and upload it using Tally's **Add logo** control.
- Runtime colors remain centralized in `app/src/main/res/values/colors.xml`, with system-night launcher aliases in `values-night/colors.xml`.
- `python3 scripts/generate_brand_assets.py` regenerates the seven Android brand resources. `--check` verifies they match the master.
- The header has explicit light/dark vectors so manual app appearance works independently of the phone's setting. It draws directly over the screen background.
- The launcher uses system light/dark color aliases, an adaptive foreground/background, and an Android 13+ monochrome layer for supported themed launchers. Artwork stays inside the central 66 × 66 dp safe zone.
- The Study navigation icon remains the existing Material card symbol. It identifies the destination, while the wordmark identifies the app.

Lettering is outlined from **Noto Serif Bold**, by Google, under the SIL Open Font License 1.1; see `OFL.txt`. No font binary is bundled or required at runtime. Practice control vectors are Material Icons (Apache 2.0); see `Material-Icons-LICENSE.txt`.
