"""Regression checks for the local build and APK/source contract."""
import copy
import io
import tempfile
import unittest
import warnings
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

from scripts import build, check


class ApkPayloadTests(unittest.TestCase):
    required = [("AndroidManifest.xml", b"manifest"), ("resources.arsc", b"table"),
                ("classes.dex", b"dex"), ("res/drawable/icon.xml", b"res")]

    def payload(self, entries):
        buf = io.BytesIO()
        with warnings.catch_warnings():
            warnings.simplefilter("ignore", UserWarning)
            with ZipFile(buf, "w") as z:
                for name, content in entries:
                    z.writestr(name, content)
        buf.seek(0)
        return check.payload(buf)

    def test_valid_payload_and_v1_signatures(self):
        baseline = self.payload(self.required)
        signed = self.payload(self.required + [("META-INF/MANIFEST.MF", b"manifest"),
                                                ("META-INF/DEBUG.SF", b"signature"),
                                                ("META-INF/DEBUG.RSA", b"cert")])
        self.assertEqual(baseline, signed)

    def test_reject_duplicate_members(self):
        with self.assertRaisesRegex(SystemExit, "Duplicate ZIP"):
            self.payload(self.required + [("classes.dex", b"other")])

    def test_reject_unexpected_payload(self):
        for name in ("assets/extra.dat", "lib/arm64-v8a/foo.so", "classes2.dex", "META-INF/extra.txt"):
            with self.subTest(name=name), self.assertRaisesRegex(SystemExit, "Unexpected APK"):
                self.payload(self.required + [(name, b"extra")])

    def test_reject_traversal_and_missing_entries(self):
        with self.assertRaisesRegex(SystemExit, "Invalid APK"):
            self.payload(self.required + [("res/../evil", b"extra")])
        with self.assertRaisesRegex(SystemExit, "Missing required APK"):
            self.payload(self.required[:-1])
        with self.assertRaisesRegex(SystemExit, "Empty APK"):
            self.payload(self.required[:-1] + [("res/drawable/icon.xml", b"")])


class ManifestTests(unittest.TestCase):
    def setUp(self):
        self.manifest = ET.parse(check.MAIN / "AndroidManifest.xml").getroot()
        self.shortcut = ET.parse(check.MAIN / "res/xml/shortcut.xml").getroot()

    def test_manifest_contract(self):
        check.check_manifest(self.manifest, self.shortcut)

    def test_reject_backup_export_and_wrong_accessibility(self):
        for name, mutation in (
            ("backup", lambda m: m.find("application").set(check.A + "allowBackup", "true")),
            ("export", lambda m: m.find("application/receiver").set(check.A + "exported", "true")),
            ("permission", lambda m: m.find("application/service").set(check.A + "permission", "")),
            ("internet", lambda m: ET.SubElement(m, "uses-permission-sdk-23", {check.A + "name": "android.permission.INTERNET"})),
        ):
            with self.subTest(name=name), self.assertRaises(SystemExit):
                manifest = copy.deepcopy(self.manifest)
                mutation(manifest)
                check.check_manifest(manifest, self.shortcut)
        changed = copy.deepcopy(self.shortcut)
        changed.set(check.A + "canRetrieveWindowContent", "true")
        with self.assertRaises(SystemExit):
            check.check_manifest(self.manifest, changed)


class JdkDiscoveryTests(unittest.TestCase):
    def test_explicit_jdk_is_not_mixed_with_path(self):
        with tempfile.TemporaryDirectory() as temp:
            bindir = Path(temp)
            suffix = ".exe" if build.os.name == "nt" else ""
            (bindir / ("java" + suffix)).touch()
            with patch.object(build, "JDK", bindir), patch.object(build.shutil, "which", return_value="unrelated"):
                self.assertEqual(build.java_tool("java"), (bindir / ("java" + suffix)).resolve())
                with self.assertRaises(SystemExit):
                    build.java_tool("javac")

    def test_without_java_home_requires_javac(self):
        with patch.object(build, "JDK", None), patch.object(build.shutil, "which", return_value=None):
            with self.assertRaisesRegex(SystemExit, "Missing javac"):
                build.java_tool("java")


if __name__ == "__main__":
    unittest.main()
