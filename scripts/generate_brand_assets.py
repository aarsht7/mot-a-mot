"""Generate Android brand vectors from the outlined, editable SVG master.

Run with Python 3; no font files or imaging packages are needed.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
master = ET.parse(ROOT / "docs/brand/wordmark.svg").getroot()
paths = {p.attrib["data-role"]: p.attrib["d"] for p in master if "data-role" in p.attrib}
assert set(paths) == {"ink", "accent"}


def vector(width, height, ink, accent, launcher=False, background=False):
    opening = (f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{width}dp" '
               f'android:height="{height}dp" android:viewportWidth="{width}" android:viewportHeight="{height}">')
    body = []
    if background:
        body.append('    <path android:fillColor="@color/mot_launcher_background" android:pathData="M0,0h108v108h-108z" />')
    if launcher:
        # All lettering and the underline fit inside Android's central 66 × 66 dp safe zone.
        body.append('    <group android:scaleX="0.32" android:scaleY="0.32" android:translateX="22" android:translateY="26.48">')
    for role, color in [("ink", ink), ("accent", accent)]:
        body.append(f'    <path android:fillColor="@color/{color}" android:pathData="{paths[role]}" />')
    if launcher:
        body.append('    </group>')
    return '<?xml version="1.0" encoding="utf-8"?>\n' + '\n'.join([opening, *body, '</vector>']) + '\n'


files = {
    "drawable/brand_wordmark_light.xml": vector(200, 172, "mot_light_brand_ink", "mot_light_brand_accent"),
    "drawable/brand_wordmark_dark.xml": vector(200, 172, "mot_dark_brand_ink", "mot_dark_brand_accent"),
    "drawable/ic_launcher.xml": vector(108, 108, "mot_brand_ink", "mot_brand_accent", launcher=True, background=True),
    "drawable/ic_launcher_foreground.xml": vector(108, 108, "mot_brand_ink", "mot_brand_accent", launcher=True),
    "drawable/ic_launcher_monochrome.xml": vector(108, 108, "mot_light_surface", "mot_light_surface", launcher=True),
}
for api in (26, 33):
    monochrome = '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n' if api == 33 else ''
    files[f"mipmap-anydpi-v{api}/ic_launcher.xml"] = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/mot_launcher_background" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
        + monochrome + '</adaptive-icon>\n')

for name, content in files.items():
    target = RES / name
    if "--check" in sys.argv:
        assert target.read_text() == content, f"Regenerate {name}"
    else:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(content)
print(f"{'Checked' if '--check' in sys.argv else 'Generated'} {len(files)} brand resources")
