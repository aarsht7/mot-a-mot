"""Offline WCAG AA audit of the actual semantic color resources.

Run with: python3 scripts/check_theme_contrast.py
Text: 4.5:1 for every size; meaningful graphics and outlines: 3:1.
Decorative borders, cappuccino trim, disabled controls and animation frames are
not treated as essential text/graphics. This does not replace Android rendering
or a full accessibility review.
"""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
tokens = {element.attrib["name"]: element.text.strip()
          for element in ET.parse(RES / "values/colors.xml").getroot()}


def resolve(name, visited=()):
    assert name not in visited, f"Color resource cycle: {visited + (name,)}"
    value = tokens[name]
    if value.startswith("@color/"):
        return resolve(value.removeprefix("@color/"), visited + (name,))
    assert re.fullmatch(r"#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?", value), name
    return tuple(int(value[index:index + 2], 16) / 255 for index in range(len(value) - 6, len(value), 2))


def luminance(rgb):
    linear = [channel / 12.92 if channel <= 0.04045 else ((channel + 0.055) / 1.055) ** 2.4 for channel in rgb]
    return sum(channel * weight for channel, weight in zip(linear, (0.2126, 0.7152, 0.0722)))


def contrast(foreground, background):
    lighter, darker = sorted((luminance(foreground), luminance(background)), reverse=True)
    return (lighter + 0.05) / (darker + 0.05)


def composite(foreground, background, opacity):
    return tuple(front * opacity + back * (1 - opacity) for front, back in zip(foreground, background))


text_pairs = [
    ("Brand wordmark on background", "brand_ink", "background"),
    ("Primary text on background", "text", "background"),
    ("Primary text on cards/dialogs", "text", "surface"),
    ("Primary text on raised surfaces", "text", "surface_raised"),
    ("Secondary text on background", "text_secondary", "background"),
    ("Secondary text on cards/dialogs", "text_secondary", "surface"),
    ("Secondary text on raised surfaces", "text_secondary", "surface_raised"),
    ("Primary button label", "on_primary", "primary"),
    ("Secondary button label", "on_secondary", "secondary"),
    ("Reveal, selected navigation, hero labels", "on_primary_container", "primary_container"),
    ("Selected chips and Learning labels", "on_secondary_container", "secondary_container"),
    ("Known labels", "known", "known_container"),
    ("Review-again labels", "unknown", "unknown_container"),
    ("Unselected navigation", "text", "navigation"),
    ("Links and ordinary actions", "primary", "surface"),
    ("Review-again action", "unknown", "surface"),
    ("Known action label", "on_primary", "known"),
    ("Snackbar message", "inverse_text", "inverse_surface"),
    ("Snackbar action", "inverse_primary", "inverse_surface"),
]
graphic_pairs = [
    ("Control outlines on background", "control_outline", "background"),
    ("Control outlines on cards", "control_outline", "surface"),
    ("Control outlines on raised surfaces", "control_outline", "surface_raised"),
    ("Selected chip outline", "secondary", "secondary_container"),
    ("Focus ring on cards", "primary", "surface"),
    ("Focus ring on background", "primary", "background"),
    ("Focus ring on selected navigation", "primary", "primary_container"),
    ("Focus ring on navigation surface", "primary", "navigation"),
    ("Focus gap inside filled buttons", "surface", "primary"),
    ("Blue accent icon on cards", "accent", "surface"),
    ("Cappuccino action icon on reveal", "secondary", "primary_container"),
    ("Progress indicator against track", "primary", "secondary_container"),
    ("Active chart bar", "primary", "surface"),
    ("Zero-review chart bar", "control_outline", "surface"),
]
pressed_pairs = [
    ("Primary action pressed", "on_primary", "primary"),
    ("Selected navigation pressed", "on_primary_container", "primary_container"),
    ("Unselected navigation pressed", "text", "navigation"),
    ("Selected chip pressed", "on_secondary_container", "secondary_container"),
    ("Unselected chip pressed", "text", "surface"),
    ("Review action pressed", "unknown", "surface"),
    ("Known action pressed", "on_primary", "known"),
    ("Snackbar action pressed", "inverse_primary", "inverse_surface"),
]

failures, results = [], []
for mode in ("light", "dark"):
    def color(suffix):
        return resolve(f"mot_{mode}_{suffix}")

    checks = [(label, contrast(color(fg), color(bg)), 4.5) for label, fg, bg in text_pairs]
    checks += [(label, contrast(color(fg), color(bg)), 3.0) for label, fg, bg in graphic_pairs]
    for label, foreground, background in pressed_pairs:
        for opacity in (0.08, 0.12, 0.16):
            state_background = composite(color(foreground), color(background), opacity)
            checks.append((f"{label} ({opacity:.0%} state layer)", contrast(color(foreground), state_background), 4.5))
    selected_text = composite(color("primary"), color("surface"), 0.40)
    checks.append(("Selected input text", contrast(color("text"), selected_text), 4.5))
    for opacity in (0.08, 0.12):
        icon_background = composite(color("primary"), color("surface"), opacity)
        checks.append((f"Conjugation icon pressed ({opacity:.0%})", contrast(color("accent"), icon_background), 3.0))
    for label, foreground, background in [
        ("Fixed primary", "mot_light_primary", "mot_light_primary_container"),
        ("Fixed primary dim", "mot_light_primary", "mot_dark_primary"),
        ("Fixed secondary and tertiary", "mot_light_text", "mot_light_secondary_container"),
        ("Fixed secondary and tertiary dim", "mot_light_text", "mot_cappuccino"),
    ]:
        checks.append((label, contrast(resolve(foreground), resolve(background)), 4.5))
    for label, ratio, threshold in checks:
        if ratio < threshold:
            failures.append(f"{mode}: {label}: {ratio:.3f}:1 < {threshold}:1")
    results.append((mode, checks))
    print(f"{mode}: {len(checks)} color pairs; minimum text ratio {min(r for _, r, t in checks if t == 4.5):.2f}:1; "
          f"minimum graphic ratio {min(r for _, r, t in checks if t == 3.0):.2f}:1")

# Parse every resource and resolve every reference used by XML or the Compose theme.
for resource in RES.rglob("*.xml"):
    ET.parse(resource)
    for reference in re.findall(r"@color/([a-z0-9_]+)", resource.read_text()):
        resolve(reference)
for reference in re.findall(r"R\.color\.([a-z0-9_]+)", (ROOT / "app/src/main/java/com/aarsht7/motamot/ui/Theme.kt").read_text()):
    resolve(reference)
for source in (ROOT / "app/src/main/java").rglob("*.kt"):
    assert not re.search(r"Color\(0x|Color\.(White|Black|Red|Green|Blue|Transparent)|#[0-9A-Fa-f]{6}", source.read_text()), source

assert not failures, "\n" + "\n".join(failures)
print(f"PASS: {sum(len(checks) for _, checks in results)} AA color pairs; XML references resolve; no hardcoded component colors")
