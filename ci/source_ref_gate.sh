#!/bin/bash
# Source-reference census (S1 K1-completion, W134/G3) — ci/source_ref_gate.sh
#
#   Every source file a LIVE gate names must exist in the tree.
#   A converted class keeps its name and loses its old file, so a gate that
#   opens the source by path then reads nothing or crashes — and the stage
#   list does not visit every standalone gate. Measured before this census
#   existed: the capacity auditor still opened the Java Writer two commits
#   after the file became Kotlin, and the w55 / w71 proofs attacked Java files
#   that the FIRST K1 wave (96d557f) had already converted.
#
#   census: every source-path literal in ci/*.sh, tests/*.sh and
#           tests/**/*.java (the surfaces that guard the tree).
#             • a full path (with a directory part) must exist as written
#             • a bare class-file name is prose shorthand — it is not an
#               openable path: it resolves when the class file exists under
#               the source root in ANY language
#           Provenance records stay out on purpose: asset comments, ledger
#           rows, archived mappings, docs and the historical derivation tools.
#   Verdict: SRCREF_OK refs=<n> stale=0 (exit 0)
#            SRCREF_FAILED stale <file>:<line> -> <dead path> (exit 1)
#
#   The pattern is assembled at run time so that this file carries no literal
#   the census could trip on. Proof: ci/srcref-negative-proof.sh.
set -uo pipefail
cd "$(dirname "$0")/.."

EXT='(java|kt)'
PAT="src/[A-Za-z0-9_/.-]+\\.${EXT}"
refs=0
stale=0
while IFS=: read -r f n hit; do
  refs=$((refs + 1))
  [ -f "$hit" ] && continue
  base=${hit##*/}
  if [[ "$hit" =~ ^src/[^/]+$ ]] && [ -n "$(find src -name "$base" -print -quit 2>/dev/null)" ]; then
    continue   # prose shorthand: the class file exists in some language
  fi
  echo "SRCREF_FAILED stale $f:$n -> $hit"
  stale=$((stale + 1))
done < <(grep -rnoE "$PAT" --include='*.sh' --include='*.java' ci tests)

[ "$refs" -gt 0 ] || { echo "SRCREF_FAILED empty — the census found no source reference at all"; exit 1; }
[ "$stale" -eq 0 ] || exit 1
echo "SRCREF_OK refs=$refs stale=0"
