#!/usr/bin/env bash
# Smoke-tests a built APK on a running Android emulator (x86_64 API 35
# google_apis image, which translates the arm64-v8a code the APK carries).
#
#   bash scripts/emulator-smoke.sh <apk-dir> [output-dir]
#
# Installs the APK, makes WM Keyboard the current keyboard, opens settings
# search (a screen with a focused text field), taps a few keys on the keyboard,
# checks that the field text changed and writes screenshots and logs to the
# output directory (default `emulator-shots`). Exits non-zero when a step fails,
# so the workflow job goes red; screenshots taken before the failure stay behind
# for the artifact.

set -uo pipefail

APK_DIR=${1:?usage: emulator-smoke.sh <apk-dir> [output-dir]}
OUT=${2:-emulator-shots}
PKG=com.wasimaster.wmkeyboard
IME="$PKG/.ime.WMKeyboardService"

mkdir -p "$OUT"

log() { printf '\n== %s ==\n' "$*"; }

shot() {
    adb exec-out screencap -p > "$OUT/$1.png" || echo "screencap failed: $1" >&2
}

# Writes the crash buffer, window list and the app's log lines, for debugging
# a failure.
save_logs() {
    adb logcat -d -b crash -v threadtime > "$OUT/$1-crash.txt" 2>/dev/null || true
    adb logcat -d -v threadtime 2>/dev/null | grep -E "AndroidRuntime|FATAL EXCEPTION|$PKG|wmkeyboard" > "$OUT/$1-logcat.txt" || true
    adb shell dumpsys window windows > "$OUT/$1-window.txt" 2>/dev/null || true
}

trap 'status=$?; if [ "$status" -ne 0 ]; then shot 99-failure; save_logs 99-failure; fi' EXIT

# Prints the XML of the current screen (empty when the dump fails).
ui_xml() {
    adb shell uiautomator dump /sdcard/wm-ui.xml >/dev/null 2>&1 || true
    adb exec-out cat /sdcard/wm-ui.xml 2>/dev/null || true
}

# Taps the centre of the first node whose text or content-desc equals $1.
# Returns 1 when no such node is on screen.
tap_text() {
    local center
    center=$(ui_xml | python3 -c '
import re, sys
want = sys.argv[1]
xml = sys.stdin.read()
for m in re.finditer(r"<node\b[^>]*>", xml):
    tag = m.group(0)
    for attr in ("text", "content-desc"):
        v = re.search(attr + r"=\"([^\"]*)\"", tag)
        if v and v.group(1) == want:
            b = re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", tag)
            if b:
                x1, y1, x2, y2 = map(int, b.groups())
                print((x1 + x2) // 2, (y1 + y2) // 2)
                sys.exit(0)
sys.exit(1)
' "$1" 2>/dev/null) || return 1
    adb shell input tap $center
}

# Taps the centre of the first EditText-like node on screen. Used when the
# keyboard did not come up by itself.
tap_edit_text() {
    local center
    center=$(ui_xml | python3 -c '
import re, sys
xml = sys.stdin.read()
for m in re.finditer(r"<node\b[^>]*>", xml):
    tag = m.group(0)
    cls = re.search(r"class=\"([^\"]*)\"", tag)
    if cls and "EditText" in cls.group(1):
        b = re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", tag)
        if b:
            x1, y1, x2, y2 = map(int, b.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            sys.exit(0)
sys.exit(1)
' 2>/dev/null) || return 1
    adb shell input tap $center
}

# Prints the text of the focused text field (empty while the field is empty).
# Returns 1 when no text field node is on screen, so an empty result from a
# failed dump is not mistaken for an empty field.
field_text() {
    local xml
    xml=$(ui_xml)
    [ -n "$xml" ] || return 1
    printf '%s' "$xml" | python3 -c '
import html, re, sys
xml = sys.stdin.read()
fields = []
focused_other = None
for m in re.finditer(r"<node\b[^>]*>", xml):
    tag = m.group(0)
    cls = re.search(r"class=\"([^\"]*)\"", tag)
    focused = re.search(r"focused=\"([^\"]*)\"", tag)
    t = re.search(r"text=\"([^\"]*)\"", tag)
    text = html.unescape(t.group(1)) if t else ""
    if cls and "EditText" in cls.group(1):
        fields.append((focused and focused.group(1) == "true", text))
    elif focused and focused.group(1) == "true" and text and focused_other is None:
        focused_other = text
for is_focused, text in fields:
    if is_focused:
        print(text)
        sys.exit(0)
if fields:
    print(fields[0][1])
    sys.exit(0)
if focused_other is not None:
    print(focused_other)
    sys.exit(0)
sys.exit(1)
' 2>/dev/null
}

# Waits up to 10 s for the text field text to settle and prints it.
read_field_text() {
    local i value
    for i in 1 2 3 4 5; do
        if value=$(field_text); then
            printf '%s\n' "$value"
            return 0
        fi
        sleep 2
    done
    return 1
}

# Prints "left top right bottom" of the area the keyboard covers while it is
# shown. On Android 15 the window list has no mFrame: the window prints a
# Frames line and the touchable region, and the touchable region is the part
# the keyboard draws (the frame itself also spans the strip above it).
keyboard_bounds() {
    adb shell dumpsys window windows 2>/dev/null | python3 -c '
import re, sys
text = sys.stdin.read()
for block in re.split(r"\n(?=\s*Window #)", text):
    lines = block.splitlines()
    head = lines[0] if lines else ""
    if "InputMethod" not in head and "WMKeyboardService" not in head:
        continue
    if "isVisible=false" in block or "isOnScreen=false" in block:
        continue
    f = re.search(r"touchable region=SkRegion\(\((\d+),(\d+),(\d+),(\d+)\)", block)
    if not f:
        f = re.search(r"Frames:.*?frame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block)
    if not f:
        f = re.search(r"mFrame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block)
    if not f:
        f = re.search(r"mFrame=Rect\((-?\d+),\s*(-?\d+)\s*-\s*(-?\d+),\s*(-?\d+)\)", block)
    if f:
        l, t, r, b = map(int, f.groups())
        if r > l and b > t:
            print(l, t, r, b)
            sys.exit(0)
sys.exit(1)
' 2>/dev/null
}

# Waits up to 60 s for the keyboard window, then prints its bounds.
wait_keyboard() {
    local i bounds
    for i in $(seq 1 30); do
        if bounds=$(keyboard_bounds); then
            printf '%s\n' "$bounds"
            return 0
        fi
        sleep 2
    done
    return 1
}

# Waits up to 120 s for the app to take focus.
wait_focus() {
    local i
    for i in $(seq 1 60); do
        if adb shell dumpsys window 2>/dev/null \
            | grep -E "mCurrentFocus|mFocusedApp" | grep -q "$PKG"; then
            return 0
        fi
        sleep 2
    done
    return 1
}

log "Installing the APK"
APK=$(ls "$APK_DIR"/*.apk 2>/dev/null | head -n 1)
if [ -z "$APK" ]; then
    echo "No APK found in $APK_DIR" >&2
    exit 1
fi
adb install -r -g "$APK"

log "Enabling WM Keyboard as the current keyboard"
adb shell ime enable "$IME" | tee "$OUT/ime-enable.txt"
adb shell ime set "$IME" | tee "$OUT/ime-set.txt"
adb shell ime list -s | tee "$OUT/ime-list.txt"

log "Keeping the screen awake and unlocking it"
adb shell svc power stayon true >/dev/null 2>&1 || true
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
sleep 2

log "Launching the app"
adb logcat -c || true
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
wait_focus || echo "The app did not take focus in time" >&2
sleep 4
shot 00-launch
save_logs 00-launch

# The wizard has "Skip" on every page but the last, which has "Finish".
log "Leaving the onboarding wizard"
for i in 1 2 3 4 5 6 7 8; do
    if tap_text "Skip" || tap_text "Finish"; then
        sleep 3
    else
        # An empty dump is often a transient failure on a slow emulator, not
        # proof the button is gone: look again after a pause before giving up.
        sleep 2
        if tap_text "Skip" || tap_text "Finish"; then
            sleep 3
        else
            break
        fi
    fi
done
sleep 2

log "Opening Settings search, which holds a focused text field"
adb shell am start -a android.intent.action.VIEW -d "wmkeyboard://settings/search"
sleep 4
shot 01-search

if ! bounds=$(wait_keyboard); then
    log "The keyboard did not come up by itself; tapping the text field"
    tap_edit_text || true
    sleep 2
    if ! bounds=$(wait_keyboard); then
        echo "The keyboard did not come up" >&2
        exit 1
    fi
fi
read -r L T R B <<<"$bounds"
echo "Keyboard window bounds: $L $T $R $B" | tee "$OUT/keyboard-bounds.txt"

shot 02-keyboard

log "Reading the search field before typing"
if ! before_text=$(read_field_text); then
    before_text=""
fi
printf '%s\n' "$before_text" > "$OUT/text-before.txt"

log "Tapping keys on the keyboard"
W=$((R - L))
H=$((B - T))
# Fractions of the keyboard area: the top strip holds four buttons, then the
# number row, the q row, the a row, the z row and the space row. Y 360 is the
# middle of the q row, 520 the a row and 830 the space bar; the X values are
# key centres on both letter rows (550 and 650 on the q row, 400 and 700 on
# the a row). Each pair is x, y in thousandths of the area.
tap_key() {
    local x=$(( L + (W * $1) / 1000 ))
    local y=$(( T + (H * $2) / 1000 ))
    adb shell input tap "$x" "$y"
}
for key in "550 360" "400 520" "700 520" "700 520" "650 360"; do
    tap_key $key
    sleep 1
done
tap_key 500 830
sleep 2
tap_key 400 520
sleep 2
shot 03-typed

log "Checking that the keys typed text into the search field"
if ! after_text=$(read_field_text); then
    echo "Could not read the search field text after tapping keys" >&2
    exit 1
fi
printf '%s\n' "$after_text" > "$OUT/typed-text.txt"
echo "Search field text after tapping keys: '$after_text'"
if [ -z "${after_text//[[:space:]]/}" ]; then
    echo "The search field is still empty after tapping keys: no text was typed" >&2
    exit 1
fi
if [ "$after_text" = "$before_text" ]; then
    echo "The search field text did not change after tapping keys" >&2
    exit 1
fi
if [ "${#after_text}" -lt 3 ]; then
    echo "The search field has too little text after tapping keys: '$after_text'" >&2
    exit 1
fi

log "Checking that the app is still running and did not crash"
adb shell dumpsys window windows > "$OUT/window.txt" 2>/dev/null || true
adb shell dumpsys input_method > "$OUT/input-method.txt" 2>/dev/null || true
adb logcat -d -b crash -v threadtime > "$OUT/logcat-crash.txt" 2>/dev/null || true

PID=$(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')
if [ -z "$PID" ]; then
    echo "The app process is not running" >&2
    exit 1
fi
echo "App pid: $PID" | tee "$OUT/pid.txt"

if grep -q "Process: $PKG" "$OUT/logcat-crash.txt"; then
    echo "Found a crash of $PKG in the crash log" >&2
    exit 1
fi

if grep -qi "keeps stopping" "$OUT/window.txt"; then
    echo "The system shows an 'app keeps stopping' dialog for $PKG" >&2
    exit 1
fi

log "Done. Screenshots and logs are in $OUT"
