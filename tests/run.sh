#!/bin/bash
# Plain-JVM tests: clipboard logic (ClipRepoTest + ClipIOTest, 89 tests) + the
# Week-2 hot core (ArabicNorm/ArabicFixes/EmojiHints/EmojiSearch/Dictionary/Decor/Writer
# via CoreTests) — roadmap Phase 0 goal: 89 -> 200+ tests.
# Week 1: portable jar discovery + ECJ fallback (no JDK needed).
#
#   deps:  sqlite-jdbc-3.54.1.0.jar + slf4j-api-2.0.20.jar
#          (curl -sSfL -o sqlite-jdbc.jar https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.54.1.0/sqlite-jdbc-3.54.1.0.jar)
#   usage: tests/run.sh          (auto-finds jars in $NEOKEY_TOOLS, ./tools, /workspace/work)
set -euo pipefail
cd "$(dirname "$0")/.."

# ---- locate dependency jars ------------------------------------------------
find_jar() { # $1 = jar filename
  local d
  for d in "${NEOKEY_TOOLS:-}" ./tools /workspace/work "$HOME/.neokey/tools"; do
    [ -n "$d" ] && [ -f "$d/$1" ] && { echo "$d/$1"; return 0; }
  done
  return 1
}
SQLITE_JAR=$(find_jar sqlite-jdbc.jar) || { echo "ERROR: sqlite-jdbc.jar not found — put it in ./tools or set NEOKEY_TOOLS" >&2; exit 1; }
SLF4J_JAR=$(find_jar slf4j-api.jar)  || SLF4J_JAR=""
JAR=$SQLITE_JAR:${SLF4J_JAR:-$SQLITE_JAR}
[ -n "$SLF4J_JAR" ] && JAR=$SQLITE_JAR:$SLF4J_JAR
# week 31 (phase 6 W2): the signed-artifact classes need tools/apksig.jar (a
# documented download, docs/R8.md). Present -> they compile + their suite runs;
# absent -> an explicit skip line (the SIGNEDAPK gate hard-requires the jar
# anyway, so a pipeline run that matters always has it).
APKSIG_JAR=$(find_jar apksig.jar) || APKSIG_JAR=""
APKSIG_FILES=""; APKSIG_SUITE=""
if [ -n "$APKSIG_JAR" ]; then
  JAR="$JAR:$APKSIG_JAR"
  APKSIG_FILES=" $(find tests -name 'SignedApk*.java' | tr '\n' ' ')"
  APKSIG_SUITE="com.hark.neokey.SignedApkTest"
fi
# S1: the Kotlin sources ride the battery — their stdlib rides the runtime cp
# (the jar is the one extracted from the pinned compiler zip — docs/R8.md)
if [ -n "$(find src -name '*.kt')" ]; then
  KSTDLIB_JAR=$(find_jar kotlin-stdlib.jar) || { echo "ERROR: kotlin-stdlib.jar not found — extract tools/kotlinc/kotlinc/lib/kotlin-stdlib.jar into ./tools (docs/R8.md §tools)" >&2; exit 1; }
  JAR="$JAR:$KSTDLIB_JAR"
fi

# ---- measurement integrity (week 42 fix #2): the perf budgets in the vault
# suites (the KDF wall-time budget, the stamp/unseal throughput) measure
# PRODUCTION JIT throughput — an inherited JAVA_TOOL_OPTIONS (e.g. a
# TieredStopAtLevel override from the operator's shell or a CI wrapper)
# silently biases them (measured live: the KDF budget missed at 748ms vs 400
# under C1-only). The runner strips inherited JVM overrides so the budgets
# always measure what ships.
unset JAVA_TOOL_OPTIONS JDK_JAVA_OPTIONS

# ---- compile: Kotlin first (S1 — the tree builds through BOTH paths, §5.1) ----
# The .kt sources compile via kotlinc (the .java sources ride its input for
# resolution only — kotlinc emits classes for .kt alone); their classes land in
# build/test BEFORE javac so the remaining Java callers (ClipRepo/ClipIO/
# Correction2/SyncState/DialectAdapt/DialectCorrGate…) see the Kotlin objects.
# Post-conversion kotlinc is REQUIRED here: a tree that builds through only one
# path is a violation of the coexistence law, not a convenience.
rm -rf build/test && mkdir -p build/test
KT_FILES=$(find src -name '*.kt' | sort)
if [ -n "$KT_FILES" ]; then
  command -v kotlinc >/dev/null 2>&1 || { echo "ERROR: src carries .kt files but kotlinc is absent — install kotlin-compiler 2.5.0 per docs/R8.md §tools (the tree builds through BOTH paths; blueprint §5.1)" >&2; exit 1; }
  rm -rf build/stub && mkdir -p build/stub
  javac -nowarn -encoding UTF-8 -d build/stub $(find tests/stubs -name '*.java')
  kotlinc -nowarn -classpath "build/stub:$JAR" -d build/test $KT_FILES $(find src -name '*.java')
  # the Kotlin classes reference kotlin.* — the stdlib rides build/test ITSELF so
  # every gate that compiles or runs against build/test sees it unchanged
  unzip -qo tools/kotlin-stdlib.jar -d build/test
fi
SRC="src/com/hark/neokey/ClipItem.java src/com/hark/neokey/ClipRepo.java src/com/hark/neokey/ClipIO.java \
 src/com/hark/neokey/Dictionary.java \
 src/com/hark/neokey/EmojiSearch.java src/com/hark/neokey/Decor.java src/com/hark/neokey/Integrity.java src/com/hark/neokey/CrashReport.java src/com/hark/neokey/Feedback.java src/com/hark/neokey/Correction2.java src/com/hark/neokey/SendPreview.java \
 src/com/hark/neokey/NQF.java src/com/hark/neokey/NNet.java src/com/hark/neokey/Predictor.java \
 src/com/hark/neokey/RootEngine.java src/com/hark/neokey/TashkeelEngine.java src/com/hark/neokey/GrammarNudge.java src/com/hark/neokey/AdaptEngine.java src/com/hark/neokey/AirSeal.java src/com/hark/neokey/IntegrityCert.java src/com/hark/neokey/PanicWipe.java src/com/hark/neokey/ClarityMeter.java src/com/hark/neokey/GenThemes.java src/com/hark/neokey/AACBoard.java src/com/hark/neokey/DialectPack.java src/com/hark/neokey/ThemeChannel.java src/com/hark/neokey/SyncV2.java src/com/hark/neokey/StoreV2.java \
 src/com/hark/neokey/Dialect.java src/com/hark/neokey/Assistant.java src/com/hark/neokey/NetGate.java \
 src/com/hark/neokey/KeyGuard.java src/com/hark/neokey/EditorPrivacy.java src/com/hark/neokey/ClipboardEditor.java \
 src/com/hark/neokey/DialectAdapt.java src/com/hark/neokey/Motion.java \
 src/com/hark/neokey/SyncVault.java src/com/hark/neokey/SyncServerSim.java \
 src/com/hark/neokey/SyncState.java src/com/hark/neokey/SyncClient.java \
 src/com/hark/neokey/SyncRestTransport.java \
 src/com/hark/neokey/SpkiPins.java src/com/hark/neokey/PinnedTls.java \
 src/com/hark/neokey/ThemePack.java src/com/hark/neokey/Economy.java src/com/hark/neokey/ArabicNumberWords.java src/com/hark/neokey/ReadyDateTime.java src/com/hark/neokey/CaretContext.java src/com/hark/neokey/DigitTarget.java src/com/hark/neokey/EmojiPhrases.java \
 src/com/hark/neokey/SendScan.java \
 src/com/hark/neokey/RepeatOffer.java \
 src/com/hark/neokey/TextList.java \
 src/com/hark/neokey/QuickCmd.java src/com/hark/neokey/QuickCmdFile.java src/com/hark/neokey/ContextTools.java src/com/hark/neokey/PrecisionInput.java src/com/hark/neokey/StructuredDraft.java src/com/hark/neokey/WritingProvider.java src/com/hark/neokey/WriterRequest.java src/com/hark/neokey/TextSkills.java src/com/hark/neokey/ProductivityCounters.java \
 src/com/hark/neokey/NqfPort.java src/com/hark/neokey/CommunityDict.java \
 src/com/hark/neokey/StoreUi.java src/com/hark/neokey/PaymentProvider.java src/com/hark/neokey/DictSign.java \
 $(find tests -name '*.java' -not -name 'SignedApk*')$APKSIG_FILES"
if command -v javac >/dev/null 2>&1; then
  javac -nowarn -encoding UTF-8 -cp "build/test:$JAR" -d build/test $SRC
else
  ECJ_JAR=$(find_jar ecj.jar) || { echo "ERROR: no javac and no ecj.jar in ./tools" >&2; exit 1; }
  java -jar "$ECJ_JAR" -nowarn -source 8 -target 8 -encoding UTF-8 -cp "build/test:$JAR" -d build/test $SRC
fi

# ---- K1-completion (W134/G3): gates name sources that exist ------------------
# A converted class keeps its name and loses its old file: a gate that opens
# the source by path then reads nothing or crashes — and the stage list does
# not visit every standalone gate (measured: the capacity auditor still opened
# the Java Writer two commits after the file became Kotlin; the w55 / w71
# proofs attacked files the first K1 wave had already converted). The census
# rides the battery so every pipeline run and every drill sees it.
ci/source_ref_gate.sh

# ---- run: suite 1 (clipboard) + suite 2 (hot core) + suite 3 (dialect C1) + suite 4 (C2+D1 week 6) ----
java -cp build/test:$JAR com.hark.neokey.ClipRepoTest
java -cp build/test:$JAR com.hark.neokey.ClipNormSearchTest
java -cp build/test:$JAR com.hark.neokey.EngineHarness
java -cp build/test:$JAR com.hark.neokey.RootEngineTest
java -cp build/test:$JAR com.hark.neokey.TashkeelTest
java -cp build/test:$JAR com.hark.neokey.GrammarNudgeTest
java -cp build/test:$JAR com.hark.neokey.AdaptEngineTest
java -cp build/test:$JAR com.hark.neokey.StripAcceptTest
java -cp build/test:$JAR com.hark.neokey.AirSealTest
java -cp build/test:$JAR com.hark.neokey.OTPShieldTest
java -cp build/test:$JAR com.hark.neokey.IntegrityCertTest
java -cp build/test:$JAR com.hark.neokey.PanicWipeTest
java -cp build/test:$JAR com.hark.neokey.ClarityMeterTest
java -cp build/test:$JAR com.hark.neokey.GenThemesTest
java -cp build/test:$JAR com.hark.neokey.AACBoardTest
java -cp build/test:$JAR com.hark.neokey.NumSmartTest
java -cp build/test:$JAR com.hark.neokey.DialectPackTest
java -cp build/test:$JAR com.hark.neokey.DialectPackMergeTest
java -cp build/test:$JAR com.hark.neokey.ThemeChannelTest
java -cp build/test:$JAR com.hark.neokey.SyncV2Test
java -cp build/test:$JAR com.hark.neokey.StoreV2Test
java -cp build/test:$JAR com.hark.neokey.CoreTests
java -cp build/test:$JAR com.hark.neokey.DictionaryOrderTest
java -cp build/test:$JAR com.hark.neokey.DialectTest
java -cp build/test:$JAR com.hark.neokey.DialectToolsTest
java -cp build/test:$JAR com.hark.neokey.GestureFxTest
java -cp build/test:$JAR com.hark.neokey.ClipDigitsTest
java -cp build/test:$JAR com.hark.neokey.SendScanTest
java -cp build/test:$JAR com.hark.neokey.RepeatOfferTest
java -cp build/test:$JAR com.hark.neokey.GestureClassTest
java -cp build/test:$JAR com.hark.neokey.GestureClassParity
java -cp build/test:$JAR com.hark.neokey.TextListTest
java -cp build/test:$JAR com.hark.neokey.QuickCmdTest
java -cp build/test:$JAR com.hark.neokey.QuickCmdFileTest
java -cp build/test:$JAR com.hark.neokey.ContextToolsTest
java -cp build/test:$JAR com.hark.neokey.SelectionStatsTest
java -cp build/test:$JAR com.hark.neokey.SelectionStatsParity
java -cp build/test:$JAR com.hark.neokey.NumberDateToolsTest
java -cp build/test:$JAR com.hark.neokey.CaretContextTest
java -cp build/test:$JAR com.hark.neokey.PrecisionInputTest
java -cp build/test:$JAR com.hark.neokey.StructuredDraftTest
java -cp build/test:$JAR com.hark.neokey.WritingProviderTest
java -cp build/test:$JAR com.hark.neokey.LocalSuggestionAssistTest
java -cp build/test:$JAR com.hark.neokey.LocalAssistParity
java -cp build/test:$JAR com.hark.neokey.WriterRequestTest
java -cp build/test:$JAR com.hark.neokey.TextSkillsTest
java -cp build/test:$JAR com.hark.neokey.ProductivityCountersTest
java -cp build/test:$JAR com.hark.neokey.DialectAdaptTest
java -cp build/test:$JAR com.hark.neokey.DialectCorrGate   # W87: dialect-respecting correction
java -cp build/test:$JAR com.hark.neokey.SmartSwitchTest
java -cp build/test:$JAR com.hark.neokey.AssistantTest
java -cp build/test:$JAR com.hark.neokey.NetGateTest
java -cp build/test:$JAR com.hark.neokey.KeyGuardTest
java -cp build/test:$JAR com.hark.neokey.EditorPrivacyTest
java -cp build/test:$JAR com.hark.neokey.ClipboardEditorTest
java -cp build/test:$JAR com.hark.neokey.SyncVaultTest
java -cp build/test:$JAR com.hark.neokey.SyncClientTest
java -cp build/test:$JAR com.hark.neokey.ThemePackTest
java -cp build/test:$JAR com.hark.neokey.EconomyTest
java -cp build/test:$JAR com.hark.neokey.NqfPortTest
java -cp build/test:$JAR com.hark.neokey.CommunityDictTest
java -cp build/test:$JAR com.hark.neokey.StoreUiTest
java -cp build/test:$JAR com.hark.neokey.PaymentProviderTest
java -cp build/test:$JAR com.hark.neokey.PlayProviderTest
java -cp build/test:$JAR com.hark.neokey.TextToolsTest
java -cp build/test:$JAR com.hark.neokey.ClipTextTest
java -cp build/test:$JAR com.hark.neokey.EnginesTest
java -cp build/test:$JAR com.hark.neokey.FloatFxTest
java -cp build/test:$JAR com.hark.neokey.EmojiPhrasesTest
java -cp build/test:$JAR com.hark.neokey.SyncServerPackTest
java -cp build/test:$JAR com.hark.neokey.PreflightTest
java -cp build/test:$JAR com.hark.neokey.RebuildDrillTest
java -cp build/test:$JAR com.hark.neokey.EvAuditTest
java -cp build/test:$JAR com.hark.neokey.OpVerifyTest
java -cp build/test:$JAR com.hark.neokey.PubSyncTest
java -cp build/test:$JAR com.hark.neokey.DictSignTest
java -cp build/test:$JAR com.hark.neokey.EntitlementTest
java -cp build/test:$JAR com.hark.neokey.SyncServerContractTest
java -cp build/test:$JAR com.hark.neokey.SpkiPinsTest
java -cp build/test:$JAR com.hark.neokey.ProvisionTest
java -cp build/test:$JAR com.hark.neokey.UploadBundleTest
java -cp build/test:$JAR com.hark.neokey.ImeEngineStateTest   # S1 Day 9: the closed service state machine (pure JVM model)
if [ -n "${APKSIG_SUITE:-}" ]; then
  java -cp build/test:$JAR $APKSIG_SUITE
else
  echo "SKIP SignedApkTest (tools/apksig.jar absent — see docs/R8.md; the SIGNEDAPK gate requires it)"
fi
# audit F6 (2026-11-15): the per-suite RESULT lines include embedded gate
# checks; the documented tally (tests 2600/0) counts tests only —
# both measures must show zero failed. Reached only on a full green run.
# F9 (2026-11-16): this note must NOT carry the literal «RESULT » — EvAudit's
# log-shape law collects every log line containing it and demands the strict
# «RESULT N passed, M failed» shape (the drill's inner evaudit refused
# log.result_line until this reword — the F6 note itself was the poison).
echo "BATTERY_END note: the sums above include embedded gate checks — the documented tally (tests 2600/0) counts tests only; zero failed is the bar on both measures."
