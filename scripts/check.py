"""Static checks for the TV integration. Optionally validate or compare APK payloads."""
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


APK_REQUIRED = {"AndroidManifest.xml", "resources.arsc", "classes.dex"}
APK_SIGNATURE = re.compile(r"META-INF/(?:MANIFEST\.MF|[A-Za-z0-9_-]+\.(?:SF|RSA|DSA|EC))\Z",
                           re.IGNORECASE)


def payload(path):
    with ZipFile(path) as apk:
        entries = apk.infolist()
        names = [entry.filename for entry in entries]
        require(len(names) == len(set(names)), "Duplicate ZIP members: " + str(path))
        require(len(entries) <= 512 and sum(entry.file_size for entry in entries) <= 64 * 1024 * 1024,
                "APK exceeds expected package size")
        result = {}
        for entry in entries:
            name = entry.filename
            parts = name.rstrip("/").split("/")
            require(name and "\\" not in name and all(part not in ("", ".", "..") for part in parts),
                    "Invalid APK entry: " + name)
            if entry.is_dir():
                require(name == "META-INF/" or name.startswith("res/"), "Unexpected APK directory: " + name)
                continue
            if APK_SIGNATURE.fullmatch(name):
                continue
            require(name in APK_REQUIRED or name.startswith("res/"), "Unexpected APK payload: " + name)
            require(entry.file_size > 0, "Empty APK payload member: " + name)
            result[name] = sha256(apk.read(entry)).hexdigest()
        require(APK_REQUIRED <= result.keys() and any(name.startswith("res/") for name in result),
                "Missing required APK payload")
        require(not apk.testzip(), "ZIP integrity failure: " + str(path))
        return result


def check_intents(component, actions=(), categories=()):
    filters = component.findall("intent-filter")
    name = component.get(A + "name")
    require(len(filters) == (1 if actions or categories else 0), "Review intent filters: " + name)
    if filters:
        f = filters[0]
        require(all(child.tag in ("action", "category") for child in f), "Unexpected intent filter: " + name)
        require({child.get(A + "name") for child in f.findall("action")} == set(actions)
                and {child.get(A + "name") for child in f.findall("category")} == set(categories),
                "Review intent actions/categories: " + name)


def check_manifest(manifest, shortcut):
    app = manifest.find("application")
    require(app is not None, "Missing application")
    require(manifest.get("package") == "local.epg.guide", "Unexpected package")
    require(app.get(A + "allowBackup") == "false" and app.get(A + "debuggable", "false") == "false",
            "Review backup/debug flags")
    libraries = app.findall("uses-library")
    require(len(libraries) == 1 and libraries[0].get(A + "name") == "android.cultraview.tv"
            and libraries[0].get(A + "required") == "true", "Missing or unexpected tuner dependency")
    require({p.get(A + "name") for p in manifest.findall("uses-permission")} ==
            {"android.permission.WAKE_LOCK", "android.permission.RECEIVE_BOOT_COMPLETED"}, "Review permissions")
    require(not any(node.tag.startswith("uses-permission") and node.tag != "uses-permission"
                    for node in manifest), "Unexpected alternate permission declaration")
    expected = {
        ("activity", ".Guide"): ("true", None),
        ("activity", ".WakeScreen"): ("false", None),
        ("receiver", ".ProgramAlarm"): ("false", None),
        ("service", ".GuideShortcut"): ("true", "android.permission.BIND_ACCESSIBILITY_SERVICE"),
    }
    nodes = [node for node in app if node.tag in ("activity", "activity-alias", "receiver", "service", "provider")]
    components = {(node.tag, node.get(A + "name")): node for node in nodes}
    require(len(nodes) == len(expected) and components.keys() == expected.keys(), "Review app components")
    for key, (exported, permission) in expected.items():
        node = components[key]
        require(node.get(A + "exported") == exported and node.get(A + "permission") == permission,
                "Review component export/permission: " + key[1])
    check_intents(components[("activity", ".Guide")], ("android.intent.action.MAIN",),
                  ("android.intent.category.LAUNCHER", "android.intent.category.LEANBACK_LAUNCHER"))
    check_intents(components[("activity", ".WakeScreen")])
    check_intents(components[("receiver", ".ProgramAlarm")],
                  ("android.intent.action.BOOT_COMPLETED", "android.intent.action.MY_PACKAGE_REPLACED"))
    service = components[("service", ".GuideShortcut")]
    check_intents(service, ("android.accessibilityservice.AccessibilityService",))
    metadata = service.findall("meta-data")
    require(len(metadata) == 1 and metadata[0].get(A + "name") == "android.accessibilityservice"
            and metadata[0].get(A + "resource") == "@xml/shortcut", "Review accessibility metadata")
    require(shortcut.tag == "accessibility-service"
            and shortcut.get(A + "accessibilityEventTypes") == "typeWindowStateChanged",
            "Review accessibility event types")
    for attr in ("canRetrieveWindowContent", "canRequestFilterKeyEvents"):
        require(shortcut.get(A + attr) == "false", "Review accessibility scope: " + attr)
    for attr in ("canPerformGestures", "canRequestTouchExplorationMode", "canControlMagnification",
                 "canRequestFingerprintGestures", "canTakeScreenshot"):
        require(shortcut.get(A + attr, "false") == "false", "Review accessibility capability: " + attr)
    require(set(shortcut.get(A + "packageNames", "").split(",")) ==
            {"com.cultraview.setting", "com.cultraview.livetv"}, "Review shortcut packages")


def main():
    manifest = ET.parse(MAIN / "AndroidManifest.xml").getroot()
    shortcut = ET.parse(MAIN / "res/xml/shortcut.xml").getroot()
    check_manifest(manifest, shortcut)
    for node in manifest.find("application"):
        name = node.get(A + "name", "")
        if name.startswith("."):
            require((JAVA / (name[1:] + ".java")).is_file(), "Missing source " + name)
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
    args = sys.argv[1:]
    if len(args) == 2 and args[0] == "--apk":
        checked = payload(Path(args[1]))
        print("APK ZIP payload structure OK:", len(checked), "entries (signature checked separately)")
    elif len(args) == 2 and not any(arg.startswith("--") for arg in args):
        first, second = (payload(Path(arg)) for arg in args)
        different = sorted(k for k in first.keys() | second.keys() if first.get(k) != second.get(k))
        require(not different, "Different APK entries: " + ", ".join(different))
        print("APK payload matches:", len(first), "entries")
    elif args:
        raise SystemExit("Usage: check.py [--apk file.apk | first.apk second.apk]")


if __name__ == "__main__":
    main()
