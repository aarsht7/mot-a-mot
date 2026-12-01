# French Blue, Cream & Cappuccino

Mot à Mot uses neutral matte surfaces for most of the screen, French blue for navigation and primary actions, and restrained cappuccino accents for secondary controls and Learning. Treat 60–30–10 as a hierarchy of emphasis. Semantic green and muted red are reserved for learning outcomes.

## Source of truth

All color values live in [`colors.xml`](../app/src/main/res/values/colors.xml). [`Theme.kt`](../app/src/main/java/com/aarsht7/motamot/ui/Theme.kt) maps them to Material color roles and `MaterialTheme.motColors`. Components consume semantic roles. Android startup backgrounds and the launcher reference the same resources.

Explicit light/dark resource IDs keep manual appearance independent of Android's system appearance. The existing System, Light, and Dark settings continue to choose the active palette. Tonal elevation is disabled globally so dialogs, sheets and other elevated surfaces retain their matte palette colors. Shadows are subtle and do not supply a control's only visual boundary.

| Role | Light | Dark |
| --- | --- | --- |
| Primary | `#1F3A6D` | `#8AB4E8` |
| Blue accent | `#3B82C4` | `#8AB4E8` |
| Background | `#FAF5E9` | `#0F192B` |
| Navigation | `#FFFCF7` | `#162338` |
| Card/dialog/sheet | `#FFFCF7` | `#1E2D45` |
| Cappuccino accent | `#C4A484` | `#C4A484` |
| Secondary actions | `#8B6548` | `#E8D4BD` |
| Secondary containers | `#EEE2D3` | `#3D3531` |
| Primary text | `#222C3D` | `#F5EDE0` |
| Secondary text | `#756B61` | `#B5BDCA` |
| Decorative border | `#E2D6C5` | `#34435A` |

Additional roles support the supplied palette without replacing it:

| Semantic role | Light content / container | Dark content / container |
| --- | --- | --- |
| Known | `#276650` / `#E3EFE6` | `#A6D4B2` / `#243A31` |
| Learning | `#65462F` / `#EEE2D3` | `#E8D4BD` / `#3D3531` |
| Unknown / review again | `#9F463F` / `#F6E5DF` | `#E5A59A` / `#492E30` |
| Unreviewed / new | `#1F3A6D` / `#E5EDF8` | `#F5EDE0` / `#294268` |
| Essential control outline | `#8C7C6A` | `#7F8CA2` |
| Raised neutral surface | `#F7F1E5` | `#293A53` |

Status pills retain their text labels so meaning does not depend on color. Review-again and know-it controls, swipe feedback, and progress statistics use the same semantic roles. A two-tone keyboard focus ring remains visible on both filled and outlined controls. Selected navigation and chips have explicit outlines.

## Home-screen widget

The native RemoteViews widget uses the same semantic XML colors as the Compose app. Explicit light/dark drawable resources let a manual theme override the launcher's system appearance. The initial widget preview follows system appearance until the saved preference is loaded.

The [stacked serif wordmark](brand/README.md) is shared by the launcher, app header and widget. Header vectors have transparent backgrounds and explicit light/dark ink; the launcher uses system appearance and supports monochrome themed icons. The Study destination retains its Material card symbol. Familiar practice actions use eye, cross, checkmark, undo and refresh icons with accessible descriptions; navigation and conjugation keep visible labels.

The card shows one prompt or answer, a deck counter and one row of actions. Reveal and New deck now use primary blue; Again and Know it retain labelled red/green semantics. Controls have 48 dp minimum touch targets and visible pressed/focus outlines. A serif prompt, matte card surface and restrained warm border carry the app's visual identity onto the home screen. TalkBack reads the full prompt and describes review actions.

The default 4 × 2 compact layout uses half the grid area of the original 4 × 4 placement. A separate square layout supports resizing down to 110 × 110 dp for 2 × 2 grids. Android 12 and later receive layouts for the exact sizes reported by the launcher, with responsive size variants as a fallback; earlier Android versions use the host's resize options. The initial preview remains the default compact layout. See [Android's widget size guidance](https://developer.android.com/develop/ui/views/appwidgets/layouts).

Every prompt uses native uniform text sizing from 14 sp to 28 sp. A measured word-boundary pager keeps longer text readable at that floor: the next arrow advances through question or answer parts, then changes to the eye or rating controls. There is no timer or review event for reading a part. Part offsets are stored with the widget session, checked in action intents and preserved on resize. Old taps cannot advance a new part or count another review.

On square placements, the entire 48 dp header is one action target: the logo opens the app until a review can be undone; then the undo arrow and accessible action replace it. The small inner graphic is decorative, rather than a tiny touch target. Below 160 dp high the header collapses, keeping 48 dp review buttons and the readable prompt. Enlarging the widget restores the header and available undo. Larger text settings simplify visible metadata while keeping full descriptions for TalkBack. Resizing never replaces a deck or changes its cooldown.

## Adaptive study typography

Card prompts use measured line wrapping rather than a character-count threshold. They prefer three lines at up to 44 sp, with a 20 sp minimum; translations prefer two lines at 18–21 sp. Tracking tightens for display sizes and returns towards zero at smaller sizes, with more generous leading. When text still needs more room at its readable floor, the card grows and the Study screen scrolls. Examples and register notes wrap in full. Android font scaling remains in effect; the card does not compensate by shrinking the user's scale back down.

## Contrast

The original light accent blue is 3.96:1 on the card, and cappuccino is 2.28:1. Use them for accent graphics or decorative trim. Brown `#8B6548` on `#EEE2D3` is 4.06:1, so small labels in that container use the derived darker ink `#65462F` (6.66:1). Soft border colors are decorative; essential boundaries use the stronger outline tokens.

Run the local audit with:

```sh
python3 scripts/check_theme_contrast.py
```

The audit reads the real XML resources, resolves aliases, and checks 128 text/graphic pairs across both themes. It includes selected controls, input selection, fixed Material roles, focus indicators, and representative 8%, 12%, and 16% interaction layers. Every audited text pair meets 4.5:1; every audited essential graphic pair meets 3:1. Disabled states, decorative trim and animation frames are outside that audit. It also checks XML validity, resource references and hardcoded component colors.

This verifies the color assignments. The native app and widget previews in `docs/screenshots/` are generated under Robolectric and reviewed in both themes. Physical-device readability, launcher behavior and full accessibility conformance still require testing on a phone.
