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

## Contrast

The original light accent blue is 3.96:1 on the card, and cappuccino is 2.28:1. Use them for accent graphics or decorative trim. Brown `#8B6548` on `#EEE2D3` is 4.06:1, so small labels in that container use the derived darker ink `#65462F` (6.66:1). Soft border colors are decorative; essential boundaries use the stronger outline tokens.

Run the local audit with:

```sh
python3 scripts/check_theme_contrast.py
```

The audit reads the real XML resources, resolves aliases, and checks 126 text/graphic pairs across both themes. It includes selected controls, input selection, fixed Material roles, focus indicators, and representative 8%, 12%, and 16% interaction layers. Every audited text pair meets 4.5:1; every audited essential graphic pair meets 3:1. Disabled states, decorative trim and animation frames are outside that audit. It also checks XML validity, resource references and hardcoded component colors.

This verifies the color assignments. Android rendering, device readability and full accessibility conformance still require native UI review. GitHub checks were intentionally skipped for this palette-only change; the screenshots in `docs/screenshots/` show the earlier green theme and will be regenerated during a later native render run.
