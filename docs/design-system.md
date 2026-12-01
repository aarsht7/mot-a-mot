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

The default 4 × 2 compact layout uses half the grid area of the original 4 × 4 placement. It removes instructional hints, keeps noun gender and the deck counter, and fits the prompt between 14 sp and 28 sp. Taller placements restore the expanded layout. Android 12 and later receive responsive RemoteViews for both heights; earlier versions select a layout from launcher resize options. The preview uses the compact layout. Resizing never changes the study session or its deadline.

## Contrast

The original light accent blue is 3.96:1 on the card, and cappuccino is 2.28:1. Use them for accent graphics or decorative trim. Brown `#8B6548` on `#EEE2D3` is 4.06:1, so small labels in that container use the derived darker ink `#65462F` (6.66:1). Soft border colors are decorative; essential boundaries use the stronger outline tokens.

Run the local audit with:

```sh
python3 scripts/check_theme_contrast.py
```

The audit reads the real XML resources, resolves aliases, and checks 128 text/graphic pairs across both themes. It includes selected controls, input selection, fixed Material roles, focus indicators, and representative 8%, 12%, and 16% interaction layers. Every audited text pair meets 4.5:1; every audited essential graphic pair meets 3:1. Disabled states, decorative trim and animation frames are outside that audit. It also checks XML validity, resource references and hardcoded component colors.

This verifies the color assignments. The native app and widget previews in `docs/screenshots/` are generated under Robolectric and reviewed in both themes. Physical-device readability, launcher behavior and full accessibility conformance still require testing on a phone.
