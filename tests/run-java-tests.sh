#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
java_home="${JAVA_HOME:-}"
if [[ -n "$java_home" ]]; then
  javac="$java_home/bin/javac"; java="$java_home/bin/java"
else
  javac="$(command -v javac)"; java="$(dirname "$(readlink -f "$javac")")/java"
fi
jar="${1:-${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}/platforms/android-30/android.jar}"
test -f "$jar" || { echo "Missing Android API 30 jar" >&2; exit 1; }
tmp="$(mktemp -d)"
trap 'rm -rf -- "$tmp"' EXIT
mapfile -t sources < <(find app/src/main/java tests/java -name '*.java' -type f | sort)
"$javac" -encoding UTF-8 --release 8 -classpath "$jar" -d "$tmp" "${sources[@]}"
"$java" -cp "$tmp:$jar" local.epg.guide.GuideLogicTest
