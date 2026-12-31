"""Static checks for the TV integration. Optionally compare two APK payloads."""
from hashlib import sha256
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "app/src/main"
JAVA = MAIN / "java/local/epg/guide"
A = "{http://schemas.android.com/apk/res/android}"


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def payload(path):
    with ZipFile(path) as apk:
        require(not apk.testzip(), "ZIP integrity failure: " + str(path))
        return {f: sha256(apk.read(f)).hexdigest() for f in apk.namelist()
                if f in ("AndroidManifest.xml", "resources.arsc") or f.startswith("res/") or f.endswith(".dex")}


def main():
    manifest = ET.parse(MAIN / "AndroidManifest.xml").getroot()
    app = manifest.find("application")
    require(manifest.get("package") == "local.epg.guide", "Unexpected package")
    require(app.find("uses-library").get(A + "name") == "android.cultraview.tv"
            and app.find("uses-library").get(A + "required") == "true", "Missing tuner dependency")
    require({p.get(A + "name") for p in manifest.findall("uses-permission")} ==
            {"android.permission.WAKE_LOCK", "android.permission.RECEIVE_BOOT_COMPLETED"}, "Review permissions")
    for node in app:
        name = node.get(A + "name", "")
        if name.startswith("."):
            require((JAVA / (name[1:] + ".java")).is_file(), "Missing source " + name)
    shortcut = ET.parse(MAIN / "res/xml/shortcut.xml").getroot()
    for attr in ("canRetrieveWindowContent", "canRequestFilterKeyEvents"):
        require(shortcut.get(A + attr) == "false", "Review accessibility scope: " + attr)
    require(set(shortcut.get(A + "packageNames").split(",")) ==
            {"com.cultraview.setting", "com.cultraview.livetv"}, "Review shortcut packages")
    guide = (JAVA / "Guide.java").read_text(encoding="utf-8-sig")
    require(guide.count('"selectProgram"') == 1, "Check tuner writes")
    require("selectProgram" not in guide.split("private void loadEvents()", 1)[1].split("private void render(", 1)[0],
            "Browsing must not tune")
    require("setMaxLines(5)" in guide, "Check description height")
    for md in ROOT.rglob("*.md"):
        if "build" in md.relative_to(ROOT).parts:
            continue
        for ref in re.findall(r'\]\(([^)]+)\)', md.read_text(encoding="utf-8")):
            path = ref.split("#")[0]
            if path and not path.startswith(("https://", "../../issues/", "mailto:")):
                require((md.parent / path).exists(), f"Broken link: {md.name} -> {path}")
    print("Manifest, source guardrails and local links OK")
    if len(sys.argv) == 3:
        first, second = (payload(Path(arg)) for arg in sys.argv[1:])
        require("classes.dex" in first and "AndroidManifest.xml" in first, "Missing APK payload")
        different = sorted(k for k in first.keys() | second.keys() if first.get(k) != second.get(k))
        require(not different, "Different APK entries: " + ", ".join(different))
        print("APK payload matches:", len(first), "entries")
    elif len(sys.argv) != 1:
        raise SystemExit("Usage: check.py [first.apk second.apk]")


if __name__ == "__main__":
    main()
