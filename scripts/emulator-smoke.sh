#!/usr/bin/env bash
# Runs the keyboard on an emulator for the pull request check: installs the
# debug APK, makes the keyboard the default input method, types English and
# Arabic into the debug screenshot harness (DocsShotActivity, debug builds
# only), and keeps a screenshot and a UI dump of every step.
#
# Run from the repository root with an emulator already booted, which is what
# reactivecircus/android-emulator-runner does with this file as its script.
# Every artifact lands in $SMOKE_OUT (default: artifacts/emulator).
#
# What fails the job: the APK missing, the install failing, the keyboard not
# becoming the input method, or English not landing in the field. Arabic is
# best effort: the script reports what it managed with a ::warning:: and keeps
# going, because the language key's place in the layout is the app's business.
set -uo pipefail

PKG=com.wasimaster.wmkeyboard
IME=$PKG/$PKG.ime.WMKeyboardService
HARNESS=$PKG/.app.DocsShotActivity
OUT=${SMOKE_OUT:-artifacts/emulator}
mkdir -p "$OUT"

note() { echo "$(date +%H:%M:%S) $*"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true; note "screenshot $1"; }
dump() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1 || true
}
die() { note "FAILED: $*"; exit 1; }

# The field's text as the accessibility dump sees it, which is how the script
# knows a keystroke reached the app.
field_text() {
    python3 - "$OUT/$1.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    print("")
    raise SystemExit
for node in root.iter("node"):
    if node.get("class", "").endswith("EditText"):
        print(node.get("text", ""))
        break
PY
}

# Taps the middle of the first EditText in the dump.
tap_field() {
    local xy
    xy=$(python3 - "$OUT/$1.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    raise SystemExit
for node in root.iter("node"):
    if node.get("class", "").endswith("EditText"):
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
)
    [ -n "$xy" ] || return 1
    note "tapping the field at $xy"
    adb shell input tap $xy
    sleep 1
}

APK=$(find app/build/outputs/apk -name '*.apk' | head -1)
[ -n "$APK" ] || die "no APK under app/build/outputs/apk"
note "installing $APK"
adb install -r -t "$APK" >/dev/null || die "adb install failed"

note "making the keyboard the input method"
# A freshly installed IME is not always picked up by the emulator's input
# method service: on these images `ime list -a` keeps showing only the stock
# keyboard while the package manager already has our service (dumpsys proves
# it, see package.txt). `ime reset` makes the service rescan, and enable/set
# work from there. The secure settings are the fallback, because that is what
# the framework actually reads when it starts an input method.
adb shell ime reset >/dev/null 2>&1 || true
for _ in $(seq 1 20); do
    enable_out=$(adb shell ime enable "$IME" 2>&1) && break
    sleep 2
done
note "ime enable said: ${enable_out:-nothing}"
adb shell ime set "$IME" >/dev/null 2>&1 || true
if [ "$(adb shell settings get secure default_input_method | tr -d '\r')" != "$IME" ]; then
    note "ime enable/set did not take; writing the secure settings directly"
    current=$(adb shell settings get secure enabled_input_methods | tr -d '\r')
    adb shell settings put secure enabled_input_methods "$IME:${current:-com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME}" >/dev/null 2>&1 || true
    adb shell settings put secure default_input_method "$IME" >/dev/null 2>&1 || true
fi
if [ "$(adb shell settings get secure default_input_method | tr -d '\r')" != "$IME" ]; then
    note "the keyboard did not become the input method; what the device has:"
    adb shell pm list packages | grep -i wmkeyboard || note "the package is not installed"
    adb shell ime list -a || true
    adb shell dumpsys package "$PKG" > "$OUT/package.txt" 2>/dev/null || true
    note "services the package declares:"
    grep -A3 -i "inputmethod\|WMKeyboardService" "$OUT/package.txt" | head -40 || true
    die "the keyboard's IME did not become the input method"
fi
adb shell settings put secure show_ime_with_hard_keyboard 1 >/dev/null

note "opening the harness, Arabic first"
# The keyboard opens on the first enabled layout, and the harness puts a
# language's first layout at the front when it is started with the "lang"
# extra, so this phase types on the Arabic layout without hunting for a
# language key. Switching language on screen is not what this checks.
adb shell am start -W -n "$HARNESS" --es mode field --es kind text --es hint "Type here" --es lang ar >/dev/null || die "harness did not start"
sleep 6
dump 01-open
shot 01-open

tap_field 01-open || die "no text field on screen"
sleep 2
dump 02-keyboard
shot 02-keyboard
adb shell dumpsys input_method > "$OUT/input_method.txt" 2>/dev/null || true
grep -q "$PKG" "$OUT/input_method.txt" || die "the keyboard is not the active input method"

letters=$(python3 - "$OUT/02-keyboard.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    raise SystemExit
for node in root.iter("node"):
    label = (node.get("text") or node.get("content-desc") or "").strip()
    if len(label) == 1 and re.match(r"[\u0621-\u064A]", label):
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print(label, (x1 + x2) // 2, (y1 + y2) // 2)
PY
)
if [ -z "$letters" ]; then
    echo "::warning::the Arabic layout has no keys the dump can name, so Arabic was not typed"
else
    note "tapping Arabic keys"
    echo "$letters" | head -5 | while read -r letter x y; do
        adb shell input tap "$x" "$y"
        sleep 0.4
    done
    sleep 1
    dump 03-arabic-typed
    shot 03-arabic-typed
    arabic=$(field_text 03-arabic-typed)
    note "field now: $arabic"
    if printf '%s' "$arabic" | grep -qP '[\x{0621}-\x{064A}]'; then
        note "Arabic landed"
    else
        echo "::warning::no Arabic letters reached the field"
    fi
fi

note "typing English"
# What this phase proves: the field takes text. `adb shell input text` injects
# it straight into the field, so it does not go through the keyboard's layout,
# and the keyboard's keys are drawn on a canvas rather than published as
# accessibility nodes - which is also why the Arabic phase cannot tap them.
# A restart with the English layout at the front, so this phase types on the
# English keyboard rather than the Arabic one the first phase left on.
adb shell am start -S -W -n "$HARNESS" --es mode field --es kind text --es hint "Type here" --es lang en >/dev/null || die "harness did not restart"
sleep 5
dump 04-open
shot 04-open
tap_field 04-open || die "no text field on screen after restart"
sleep 2
adb shell input text "Hello%sworld%sfrom%sthe%semulator"
sleep 2
dump 05-english
shot 05-english
english=$(field_text 05-english)
note "field now: $english"
case "$english" in
    *Hello*world*) note "English landed" ;;
    *) die "English did not reach the field (got: $english)" ;;
esac

note "typing on the Arabic layout (instrumentation)"
# The emulator is only up inside this script, so the test runs here: the shell
# steps above cannot tap a key (the keys are drawn on a canvas), this test
# composes the keyboard and taps the real Arabic layout.
./gradlew :app:connectedIntlDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.wasimaster.wmkeyboard.ime.ui.ArabicLayoutTypingTest || die "the Arabic layout test failed"

note "done, artifacts in $OUT"
ls -la "$OUT"
