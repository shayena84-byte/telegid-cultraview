"""Build Telegid with a local JDK and Android SDK. No network access or vendor JAR."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "app" / "src" / "main"
OUT = ROOT / "build"
JDK = Path(os.environ.get("JAVA_HOME", "")) / "bin"
SDK = os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME")


def java_tool(tool):
    name = tool + (".exe" if os.name == "nt" else "")
    path = JDK / name
    if path.is_file():
        return path.resolve()
    if not shutil.which(name):
        sys.exit("Missing " + name + ". Set JAVA_HOME to a JDK 17 directory.")
    return name


def run(*args):
    # Some SDK binaries on Windows cannot open absolute paths containing Cyrillic.
    def cli(arg):
        if isinstance(arg, Path) and arg.is_absolute() and arg.drive == ROOT.drive:
            return os.path.relpath(arg, ROOT)
        return str(arg)
    subprocess.run([str(args[0])] + [cli(arg) for arg in args[1:]], cwd=ROOT, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--platform", type=Path, help="Path to android.jar (default: API 30)")
    parser.add_argument("--tools", type=Path, help="Android build-tools directory (default: 34.0.0)")
    parser.add_argument("--unsigned", action="store_true", help="Produce an aligned APK without signing")
    opt = parser.parse_args()
    if not SDK and not (opt.tools and opt.platform):
        parser.error("Set ANDROID_SDK_ROOT or pass both --platform and --tools.")
    sdk = Path(SDK or ".")
    lib = (opt.platform or sdk / "platforms/android-30/android.jar").resolve()
    bt = (opt.tools or sdk / "build-tools/34.0.0").resolve()
    ext = ".exe" if os.name == "nt" else ""
    aapt, align = (bt / (name + ext) for name in ("aapt", "zipalign"))
    d8, signer = bt / "lib/d8.jar", bt / "lib/apksigner.jar"
    for path in (lib, aapt, align, d8, signer):
        if not path.is_file():
            parser.error("Android SDK file missing: " + str(path))
    java = java_tool("java")
    OUT.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        tmp = Path(tmp)
        classes, dex = tmp / "classes", tmp / "dex"
        classes.mkdir()
        dex.mkdir()
        run(java_tool("javac"), "-encoding", "UTF-8", "--release", "8", "-classpath", lib,
            "-d", classes, *sorted((MAIN / "java").rglob("*.java")))
        run(java, "-cp", d8, "com.android.tools.r8.D8", "--min-api", "26", "--lib", lib,
            "--output", dex, *sorted(classes.rglob("*.class")))
        unsigned = tmp / "base.apk"
        run(aapt, "package", "-f", "-M", MAIN / "AndroidManifest.xml", "-S", MAIN / "res",
            "-I", lib, "-F", unsigned)
        with zipfile.ZipFile(unsigned, "a") as package:
            package.write(dex / "classes.dex", "classes.dex", zipfile.ZIP_DEFLATED)
        aligned = tmp / "aligned.apk"
        run(align, "-f", "4", unsigned, aligned)
        run(align, "-c", "4", aligned)
        if opt.unsigned:
            apk = OUT / "telegid-unsigned.apk"
            aligned.replace(apk)
        else:
            key = OUT / "debug.p12"
            if not key.exists():
                run(java_tool("keytool"), "-genkeypair", "-keystore", key, "-storetype", "PKCS12",
                    "-alias", "debug", "-storepass", "android", "-keypass", "android",
                    "-keyalg", "RSA", "-keysize", "2048", "-validity", "3650", "-dname", "CN=Local debug")
            apk = OUT / "telegid-debug.apk"
            run(java, "-jar", signer, "sign", "--ks", key, "--ks-pass", "pass:android",
                "--v4-signing-enabled", "false", "--out", apk, aligned)
            run(java, "-jar", signer, "verify", "--verbose", apk)
        run(aapt, "dump", "permissions", apk)
        print(hashlib.sha256(apk.read_bytes()).hexdigest(), apk.name)


if __name__ == "__main__":
    main()
