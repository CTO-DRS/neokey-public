#!/bin/bash
# KOTLINGATE — S1 Day 2 (blueprint §17.1 Day 2 + §13.3 measurement):
#   1. kotlinc compiles the .kt tree against android.jar at the catalog-pinned
#      jvmTarget (libs.versions.toml: 21 — D8-acceptance proven live);
#   2. D8 9.5.33 dexes the MIXED tree (javac --release 8 classes + Kotlin classes
#      + kotlin-stdlib) with --min-api 21 — the manual path proves it accepts the mix;
#   3. the mixed dex size is printed against the measured Java-only baseline
#      (JAVA_ONLY_D8_DEX_BYTES — the S0 measurement with THIS exact recipe:
#       aapt2 real-R gen + javac --release 8 + D8, before the K1 conversion).
#   The production manual chain stays Kotlin-off by default in S1 (NEOKEY_KOTLIN=1
#   opts in) — the ceiling lever 610k→900KB is an OWNER decision (Day 5 request in
#   NOTES.md + ci/capacity_ledger.tsv), never a silent byte movement.
#   tools: kotlinc 2.5.0 + kotlin-stdlib.jar + tools/android.jar + tools/r8.jar
#          (download lines in docs/R8.md §tools)
set -euo pipefail
cd "$(dirname "$0")/.."
command -v kotlinc >/dev/null || { echo "KOTLINGATE_FAILED kotlinc-absent (install per docs/R8.md §tools)" >&2; exit 1; }
[ -f tools/android.jar ] || { echo "KOTLINGATE_FAILED android.jar-missing (docs/R8.md)" >&2; exit 1; }
[ -f tools/r8.jar ] || { echo "KOTLINGATE_FAILED r8.jar-missing (docs/R8.md)" >&2; exit 1; }
KSTDLIB="${KOTLIN_STDLIB:-tools/kotlin-stdlib.jar}"
[ -f "$KSTDLIB" ] || { echo "KOTLINGATE_FAILED kotlin-stdlib-missing ($KSTDLIB — docs/R8.md)" >&2; exit 1; }
AJAR=tools/android.jar
T="${KOTLIN_JVM_TARGET:-21}"

rm -rf build/kotlingate && mkdir -p build/kotlingate/gen build/kotlingate/classes build/kotlingate/dex
tools/aapt2 compile --dir res -o build/kotlingate/res.zip
tools/aapt2 link -I "$AJAR" --manifest AndroidManifest.xml -o build/kotlingate/base.apk -A assets \
  --java build/kotlingate/gen build/kotlingate/res.zip --min-sdk-version 21 --target-sdk-version 36

# Kotlin FIRST (its classes feed the javac classpath — the remaining Java callers
# reference ClipNorm/ClipText/SmartSwitch/Exceptions/ArabicFixes, now Kotlin objects).
# The .java sources ride kotlinc's input for RESOLUTION only (kotlinc emits classes
# for .kt alone — the mixed-source mode).
kotlinc -nowarn -classpath "$AJAR" -jvm-target "$T" -d build/kotlingate/classes \
  $(find src -name '*.kt') $(find src -name '*.java')
javac -nowarn -Xlint:-options --release 8 -encoding UTF-8 -classpath "$AJAR:build/kotlingate/classes" \
  -d build/kotlingate/classes $(find src build/kotlingate/gen -name '*.java')

java -cp tools/r8.jar com.android.tools.r8.D8 --release --min-api 21 --lib "$AJAR" \
  --output build/kotlingate/dex $(find build/kotlingate/classes -name '*.class') "$KSTDLIB"
MIXED=$(stat -c%s build/kotlingate/dex/classes.dex)
BASE="${JAVA_ONLY_D8_DEX_BYTES:-892012}"
echo "KOTLINGATE_OK jvmTarget=$T mixed_dex=$MIXED java_only_dex=$BASE kotlin_cost=$((MIXED - BASE))"
echo "KOTLINGATE dex floor measured — the Day-5 ceiling request (NOTES.md + ci/capacity_ledger.tsv) carries these measured bytes"
