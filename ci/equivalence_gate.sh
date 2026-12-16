#!/bin/bash
# EQUIVALENCE gate — S1 Day 4 (migration blueprint §5.3, the heart of the plan).
#
#   The live tree (Java + Kotlin mix) must reproduce, BYTE-EXACT, the outputs
#   captured from the pre-conversion Java tree (tests/golden/K1.json — the gold
#   is the old code, never the imagination). Any difference = the gate bites =
#   no merge (the R3 risk of the blueprint). The comparison is deterministic:
#   no timestamps, no locale, no HashMap-order in the capture — the same tree
#   must emit the same bytes.
#
#   Env (used by ci/equivalence-negative-proof.sh, default = the committed gold):
#     NEOKEY_GOLDEN_FILE   the golden reference file
#     NEOKEY_LIVE_FILE     where the live capture is written
#
#   Requires: tests/run.sh to have compiled the tree (build/test) — the gate
#   rides its compile, it never compiles alone.
set -euo pipefail
cd "$(dirname "$0")/.."

GOLD="${NEOKEY_GOLDEN_FILE:-tests/golden/K1.json}"
LIVE="${NEOKEY_LIVE_FILE:-build/equivalence-live.json}"

[ -f "$GOLD" ] || { echo "EQUIVALENCE_FAILED golden-missing ($GOLD — capture per tools/MakeGolden calls mode)" >&2; exit 1; }
[ -d build/test ] || { echo "EQUIVALENCE_FAILED no-build/test (run tests/run.sh first — the gate rides its compile)" >&2; exit 1; }
command -v java >/dev/null || { echo "EQUIVALENCE_FAILED no-java" >&2; exit 1; }

JAR="tools/sqlite-jdbc.jar"
[ -f tools/slf4j-api.jar ] && JAR="$JAR:tools/slf4j-api.jar"
[ -f tools/kotlin-stdlib.jar ] && JAR="$JAR:tools/kotlin-stdlib.jar"   # S1: the Kotlin classes ride the live tree

# the driver lives in tools/ under the app package (it reads the package-private
# K1 classes) — compile against the live tree
rm -f build/test/com/hark/neokey/MakeGolden.class
javac -nowarn -encoding UTF-8 -cp "build/test:$JAR" -d build/test tools/MakeGolden.java

java -cp "build/test:$JAR" com.hark.neokey.MakeGolden calls "$LIVE" >/dev/null

if cmp -s "$GOLD" "$LIVE"; then
  CASES=$(grep -o '"case-' "$LIVE" | wc -l | tr -d ' ')
  CLASSES=$(grep -cE '^    "[A-Za-z.]+": \{' "$LIVE" || true)
  echo "EQUIVALENCE_OK cases=$CASES classes=$CLASSES gold=$GOLD"
else
  echo "EQUIVALENCE_FAILED drift: the live tree differs from the golden captured from the pre-conversion Java tree" >&2
  diff "$GOLD" "$LIVE" | head -20 >&2 || true
  exit 1
fi
