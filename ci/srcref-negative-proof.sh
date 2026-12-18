#!/bin/bash
# Negative proof for the source-reference census and the Kotlin writer law
# (S1 K1-completion, W134/G3) — ci/srcref-negative-proof.sh
#
#   Three attacks on the committed tree, each biting its EXACT tag through the
#   REAL gate surface, each followed by a byte-exact restore (cmp clean) and a
#   green re-run of the gate that was attacked:
#     srcref.stale.script  — a gate script re-pointed at a converted class's
#                            dead Java path must bite
#                            [SRCREF_FAILED stale ci/otp_gate.sh]
#     srcref.stale.test    — the same kind of dead path inside a battery test
#                            must bite
#                            [SRCREF_FAILED stale tests/com/hark/neokey/CapacityLedger.java]
#     writer.regrow.kotlin — a two-dimensional template literal regrown in the
#                            Kotlin Writer (without the sample phrase the old
#                            literal clause knows) must bite
#                            [CAPACITYLEDGER_FAILED source.writer.interpreter]
#                            through ci/capacity_gate.sh — it rebuilds the dex,
#                            about a minute per run
#   The dead paths are assembled at run time: this file is itself census'd.
#   Proof: PROOF PASSED srcref 3/3 (exit 0) / PROOF FAILED (exit 1).
#   usage: ci/srcref-negative-proof.sh [srcref.stale.script|srcref.stale.test|writer.regrow.kotlin|heal|all]
set -uo pipefail
cd "$(dirname "$0")/.."
ATK="${1:-all}"
G=ci/otp_gate.sh
T=tests/com/hark/neokey/CapacityLedger.java
W=src/com/hark/neokey/Writer.kt
BK=build/srcref-proof-backup
FAILED=0
RUN=0

echo "== srcref negative proof — $(date -u +"%Y-%m-%dT%H:%M:%SZ") =="

# the backup is taken ONLY from a git-clean file: a tampered tree can never
# become the restore source (the W54 session lesson, now code)
save() {
  if git ls-files --error-unmatch "$1" >/dev/null 2>&1; then
    git diff --quiet -- "$1" || { echo "save refused: $1 is dirty — commit or heal the tree first"; exit 1; }
  fi
  mkdir -p "$BK" && cp "$1" "$BK/$(basename "$1")"
}
restore() { cp "$BK/$(basename "$1")" "$1" && cmp -s "$1" "$BK/$(basename "$1")" && echo "restored: $1 byte-exact (cmp clean)"; }

census() { ci/source_ref_gate.sh 2>&1; }
capgate() { R8_ANDROID_JAR="${R8_ANDROID_JAR:-tools/android.jar}" ci/capacity_gate.sh 2>&1; }

expect_fail() { # $1 label, $2 expected verdict substring, $3 gate command
  local out rc verdict
  out=$($3 2>&1); rc=$?
  verdict=$(echo "$out" | grep -m1 -E 'SRCREF_FAILED|CAPACITYLEDGER_FAILED' || echo "(no verdict line)")
  echo "rc=$rc"
  echo "verdict: $verdict"
  case "$verdict" in *"$2"*) echo "tag: OK";; *) echo "tag: WRONG (expected '$2')"; FAILED=1;; esac
  [ $rc -ne 0 ] || { echo "ATTACK DID NOT BITE ($1)"; FAILED=1; }
}
expect_heal() { # $1 gate command, $2 the green verdict substring
  local out rc
  out=$($1 2>&1); rc=$?
  echo "healed: rc=$rc $(echo "$out" | grep -m1 -E 'SRCREF_OK|CAPACITYGATE_OK' || echo MISSING)"
  [ $rc -eq 0 ] && echo "$out" | grep -q "$2" || { echo "RESTORE DID NOT HEAL"; FAILED=1; }
}

one() {
  RUN=$((RUN + 1))
  case "$1" in
    srcref.stale.script)
      local dead="src/com/hark/neokey/OTPShield.ja""va"
      echo ""
      echo "--- attack: srcref.stale.script (expect: SRCREF_FAILED stale $G)"
      save "$G"
      sed -i "s#src/com/hark/neokey/OTPShield\\.kt#$dead#" "$G"
      expect_fail srcref.stale.script "SRCREF_FAILED stale $G" census
      restore "$G"
      expect_heal census "SRCREF_OK" ;;
    srcref.stale.test)
      local dead="src/com/hark/neokey/Writer.ja""va"
      echo ""
      echo "--- attack: srcref.stale.test (expect: SRCREF_FAILED stale $T)"
      save "$T"
      sed -i "s#src/com/hark/neokey/Writer\\.kt#$dead#" "$T"
      expect_fail srcref.stale.test "SRCREF_FAILED stale $T" census
      restore "$T"
      expect_heal census "SRCREF_OK" ;;
    writer.regrow.kotlin)
      echo ""
      echo "--- attack: writer.regrow.kotlin (expect: CAPACITYLEDGER_FAILED source.writer.interpreter)"
      save "$W"
      python3 - "$W" <<'PYEOF'
import sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
# a member INSIDE the object: a top-level declaration before the imports is a
# syntax error (measured: the gate then stops at fresh_build, before the auditor)
anchor = "object Writer {\n"
assert anchor in s, "anchor not found"
s = s.replace(anchor, anchor + '    private val SRCPROOF_REGROWN = arrayOf(arrayOf("سطر أول", "سطر ثانٍ"))\n', 1)
open(p, "w", encoding="utf-8").write(s)
PYEOF
      expect_fail writer.regrow.kotlin "CAPACITYLEDGER_FAILED source.writer.interpreter" capgate
      restore "$W"
      expect_heal capgate "CAPACITYGATE_OK" ;;
    heal)
      echo ""
      echo "--- heal (the clean tree is green on both gates)"
      expect_heal census "SRCREF_OK"
      expect_heal capgate "CAPACITYGATE_OK" ;;
    *) echo "unknown attack $1"; exit 1 ;;
  esac
}

if [ "$ATK" = "all" ]; then
  for a in srcref.stale.script srcref.stale.test writer.regrow.kotlin; do one "$a"; done
else
  one "$ATK"
fi

rm -rf "$BK"
echo ""
if [ $FAILED -eq 0 ]; then
  echo "== PROOF PASSED srcref $RUN/$RUN — every attack bit its exact tag, every file healed byte-exact and both gates are green on the clean tree =="
else
  echo "== PROOF FAILED srcref — see above =="
  exit 1
fi
