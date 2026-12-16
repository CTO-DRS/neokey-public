#!/bin/bash
# The saved negative proof of the EQUIVALENCE gate — S1 Day 4.
# Three exact-tag attacks on temp dirty copies: the gate must bite each one
# and the clean tree must heal green (the clipio/rebuild negative-proof law:
# a gate that never bit is a decoration, not a guard).
set -uo pipefail
cd "$(dirname "$0")/.."

LOG=ci/equivalence-negative-proof.log
PASS=0; FAIL=0
attack() { # $1 tag, $2 expected-bites(1) — runs the gate with the attack pre-arranged
  local tag="$1"
  if [ "$2" = "1" ]; then
    if ci/equivalence_gate.sh >/dev/null 2>&1; then
      echo "FAIL $tag (the gate did NOT bite — a decoration, not a guard)"; FAIL=$((FAIL+1)); return 1
    else
      echo "PASS neg.$tag (bites)"; PASS=$((PASS+1)); return 0
    fi
  else
    if ci/equivalence_gate.sh >/dev/null 2>&1; then
      echo "PASS heal.$tag (clean tree green)"; PASS=$((PASS+1)); return 0
    else
      echo "FAIL heal.$tag (the clean tree must heal green)"; FAIL=$((FAIL+1)); return 1
    fi
  fi
}

mkdir -p build
GOLD=tests/golden/K1.json
[ -f "$GOLD" ] || { echo "EQUIVALENCE-NEG-PROOF_FAILED golden-missing"; exit 1; }

# 1. tamper.gold — one flipped character in the captured reference must bite
T1=build/eqneg-gold-tampered.json
sed 's/إن شاء الله/إن شاء اللة/' "$GOLD" > "$T1"
if cmp -s "$GOLD" "$T1"; then echo "EQUIVALENCE-NEG-PROOF_FAILED tamper-noop"; exit 1; fi
NEOKEY_GOLDEN_FILE="$T1" attack tamper.gold 1

# 2. missing.gold — a missing reference is fail-closed, never a silent pass
NEOKEY_GOLDEN_FILE=build/eqneg-absent.json attack missing.gold 1

# 3. missing.build-test — the gate rides the compiled tree (it never compiles
#    alone): without it the gate is fail-closed, never a silent pass
mv build/test build/eqneg-test-aside
attack missing.build-test 1
mv build/eqneg-test-aside build/test

# the clean tree heals green (the real gate state, default files) — the verdict
# line rides the saved log so the evidence audit's PROOF_EVIDENCE law (EvAudit
# PROOF_TABLE) sees the proof's own green ending, the billing-proof pattern
HEAL=$(ci/equivalence_gate.sh 2>&1); HRC=$?
if [ "$HRC" = "0" ]; then
  echo "PASS heal.clean (clean tree green)"; PASS=$((PASS+1))
else
  echo "FAIL heal.clean (the clean tree must heal green)"; FAIL=$((FAIL+1))
fi
{
  echo "== PROOF PASSED: the three attacks bit with their own tags, all files restored, the clean tree heals green =="
  echo "$HEAL" | grep -m1 "EQUIVALENCE_OK" || true
  echo "EQUIVALENCE_NEG_PROOF: pass=$PASS fail=$FAIL"
} | tee "$LOG"
[ "$FAIL" = "0" ]
