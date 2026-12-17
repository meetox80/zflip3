#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/lib.sh"

[ $# -ge 1 ] && [ $# -le 2 ] || die "Usage: scripts/build-plugin.sh <plugin folder> [output.apk]"
SRC="$(cd "$1" 2>/dev/null && pwd)" || die "No such folder: $1"
APK="$(realpath -m "${2:-$DIST/plugins/$(basename "$SRC").apk}")"
[ -f "$SRC/AndroidManifest.xml" ] || die "$SRC/AndroidManifest.xml is missing"
need_toolchain

OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" "$(dirname "$APK")"
build_plugin_api "$OUT/api.jar"

RES=()
if [ -d "$SRC/res" ]; then
  "$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/res.zip"
  RES=("$OUT/res.zip")
fi
ASSETS=()
[ -d "$SRC/assets" ] && ASSETS=(-A "$SRC/assets")
"$BT/aapt2" link -I "$SDK" --manifest "$SRC/AndroidManifest.xml" "${ASSETS[@]}" \
  --java "$OUT/gen" --min-sdk-version 34 --target-sdk-version 36 \
  -o "$OUT/res.apk" "${RES[@]}"

LIBS=()
[ -d "$SRC/libs" ] && mapfile -t LIBS < <(find "$SRC/libs" -name '*.jar')
CP="$SDK:$OUT/api.jar:$OUT/classes"
for lib in "${LIBS[@]}"; do CP="$CP:$lib"; done

mapfile -t JAVA < <(find "$SRC" "$OUT/gen" -name '*.java')
mapfile -t KOTLIN < <(find "$SRC" -name '*.kt')
[ $((${#JAVA[@]} + ${#KOTLIN[@]})) -gt 0 ] || die "No Java or Kotlin sources in $SRC"
if [ ${#KOTLIN[@]} -gt 0 ]; then
  command -v kotlinc >/dev/null || die "kotlinc is needed to build Kotlin plugins"
  kotlinc -nowarn -no-reflect -jvm-target 17 -cp "$CP" -d "$OUT/classes" "${KOTLIN[@]}" "${JAVA[@]}"
  LIBS+=("$(dirname "$(dirname "$(realpath "$(command -v kotlinc)")")")/lib/kotlin-stdlib.jar")
fi
if [ ${#JAVA[@]} -gt 0 ]; then
  javac -Xlint:-options -proc:none -source 17 -target 17 -cp "$CP" -d "$OUT/classes" "${JAVA[@]}"
fi

mapfile -t CLASSES < <(find "$OUT/classes" -name '*.class')
"$BT/d8" --lib "$SDK" --classpath "$OUT/api.jar" --min-api 34 --release --output "$OUT/dex" "${CLASSES[@]}" "${LIBS[@]}"
python3 -I "$ROOT/scripts/cover/add-dex.py" "$OUT/res.apk" "$OUT/dex" "$OUT/unsigned.apk"
sign_apk "$OUT/unsigned.apk" "$APK"
echo "$APK"
