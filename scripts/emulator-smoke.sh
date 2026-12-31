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
    adb shell ime enable "$IME" >/dev/null 2>&1 && break
    sleep 2
done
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
fi
adb shell ime enable "$IME" >/dev/null || die "ime enable failed"
adb shell ime set "$IME" >/dev/null || die "ime set failed"
adb shell settings put secure default_input_method "$IME" >/dev/null
adb shell settings put secure show_ime_with_hard_keyboard 1 >/dev/null

note "opening the harness"
adb shell am start -W -n "$HARNESS" --es mode field --es kind text --es hint "Type here" >/dev/null || die "harness did not start"
sleep 4
dump 01-open
shot 01-open

tap_field 01-open || die "no text field on screen"
sleep 2
dump 02-keyboard
shot 02-keyboard
adb shell dumpsys input_method > "$OUT/input_method.txt" 2>/dev/null || true
grep -q "$PKG" "$OUT/input_method.txt" || die "the keyboard is not the active input method"

note "typing English"
adb shell input text "Hello%sworld%sfrom%sthe%semulator"
sleep 2
dump 03-english
shot 03-english
english=$(field_text 03-english)
note "field now: $english"
case "$english" in
    *Hello*world*) note "English landed" ;;
    *) die "English did not reach the field (got: $english)" ;;
esac

# Arabic: the layout's language key is the app's own, so find it by what it
# announces rather than by where it sits.
note "looking for the language key"
dump 04-language-key
key=$(python3 - "$OUT/04-language-key.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    raise SystemExit
for node in root.iter("node"):
    label = (node.get("content-desc") or "") + " " + (node.get("text") or "")
    if re.search(r"language|globe|عربي|Arabic", label, re.I):
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            break
PY
)
if [ -z "$key" ]; then
    echo "::warning::no language key on the keyboard, so Arabic was not typed"
else
    note "switching language at $key"
    adb shell input tap $key
    sleep 2
    dump 05-arabic-layout
    shot 05-arabic-layout
    letters=$(python3 - "$OUT/05-arabic-layout.xml" <<'PY'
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
            note "key $letter"
            adb shell input tap "$x" "$y"
            sleep 0.4
        done
        sleep 1
        dump 06-arabic-typed
        shot 06-arabic-typed
        arabic=$(field_text 06-arabic-typed)
        note "field now: $arabic"
        if printf '%s' "$arabic" | grep -qP '[\x{0621}-\x{064A}]'; then
            note "Arabic landed"
        else
            echo "::warning::no Arabic letters reached the field"
        fi
    fi
fi

note "done, artifacts in $OUT"
ls -la "$OUT"
