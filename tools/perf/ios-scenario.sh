#!/bin/sh
# Builds the iOS app in Release, runs one fixed reading scenario on a simulator and records its memory, so a
# change can be measured before and after on the same simulator, pack and scenario (tools/perf/README.md).
#
#   sh tools/perf/ios-scenario.sh <UDID> <out dir>
#
# <UDID> is a simulator that is already booted, normally one leased with `simpilot acquire`; the script never
# boots, erases or shuts one down. The scenario:
#
#   1. launch the app from scratch, wait for the reader and leave the tafsir mode or the text mushaf if the last
#      session left it in one;
#   2. open page 300 through search, as a reader does and as every earlier measurement did;
#   3. 20 fast swipes from left to right, the next page each time (page 1 is at the right);
#   4. 10 s idle; with MEMORY_WARNING=1, a simulated memory warning and another 10 s idle. With AWAY=1 as well,
#      the settings open before the warning, so the reader's pages are no longer on screen.
#
# tools/perf/ios-footprint.sh samples the app throughout. <out dir> gets its footprint.csv and summary.txt,
# marks.csv with the footprint at the end of each step, and the build and agent-device logs. The last line is a
# PERF line with the peak and final footprint. Frame times are not measured: a simulator renders through the Mac's
# GPU, so they would say nothing about a phone.
#
# The script logs what it reads through accessibility labels only, never a full snapshot, so its logs hold no pack
# text; keep <out dir> outside the repository all the same.
#
# Environment:
#   QURAN_PACK_DIR   the quran-data folder to bundle (default: build/quran-pack/quran-data of this checkout)
#   SKIP_BUILD=1     reuse the app of the last Release build in build/ios-derived-release
#   MEMORY_WARNING=1 add step 4's memory warning
#   AWAY=1           send it from the settings
#   AGENT_DEVICE     the agent-device command bound to the simulator, when a harness gives you one (default:
#                    agent-device --session perf-ios-<UDID> --platform ios --udid <UDID>)
set -eu

if [ $# -lt 2 ]; then
  echo "usage: $0 <UDID> <out dir>" >&2
  exit 2
fi
udid=$1
out=$2
root=$(cd "$(dirname "$0")/../.." && pwd)
bundle=com.haithamassoli.aywabayan
derived="$root/build/ios-derived-release"
app="$derived/Build/Products/Release-iphonesimulator/AyWaBayan.app"
pack=${QURAN_PACK_DIR:-$root/build/quran-pack/quran-data}
# A session per simulator: an agent-device session stays bound to the device it first opened.
ad=${AGENT_DEVICE:-agent-device --session perf-ios-$udid --platform ios --udid $udid}
start_page=300
swipes=20

mkdir -p "$out"
out=$(cd "$out" && pwd)
log="$out/agent-device.log"
: >"$log"

if ! xcrun simctl list devices booted | grep -q "$udid"; then
  echo "error: simulator $udid is not booted; lease one with simpilot acquire" >&2
  exit 1
fi
if [ ! -f "$pack/manifest.json" ]; then
  echo "error: no data pack at $pack (set QURAN_PACK_DIR to a quran-data folder)" >&2
  exit 1
fi

# Runs one agent-device command, keeping its output in the log.
run() {
  echo "+ $*" >>"$log"
  # shellcheck disable=SC2086 # $ad is a command with its arguments, split on purpose.
  $ad "$@" >>"$log" 2>&1
}

# Prints the output of one agent-device command (and logs it).
query() {
  echo "+ $*" >>"$log"
  # shellcheck disable=SC2086 # as in run().
  result=$($ad "$@" 2>&1) || true
  printf '%s\n' "$result" >>"$log"
  printf '%s\n' "$result"
}

app_pid() {
  xcrun simctl spawn "$udid" launchctl list 2>/dev/null |
    awk -v id="UIKitApplication:${bundle}[" 'index($3, id) == 1 && $1 ~ /^[0-9]+$/ { print $1; exit }'
}

# Records the app's current footprint under a step name.
mark() {
  bytes=$(footprint -f bytes --noCategories --pid "$(app_pid)" 2>/dev/null | awk '/phys_footprint:/ { print $2 }')
  bytes=${bytes:-0}
  echo "$1,$bytes" >>"$out/marks.csv"
  echo "step $1: $((bytes / 1048576)) MiB" >&2
}

# A tap in the middle of the page shows the bars, or hides them when they show; the bars hide by themselves too.
# Returns once [selector] is on screen, tapping when it is not.
with_bars() {
  for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20; do
    run wait "$1" 1500 && return 0
    # A fresh install opens on the tour: «تخطَّ» jumps to its last page, whose button opens the mushaf.
    if run wait 'label="تخطَّ"' 200; then
      run press 'label="تخطَّ"'
    elif run wait 'label="افتح المصحف"' 200; then
      run press 'label="افتح المصحف"'
    else
      run press "$center_x" "$center_y" || true
    fi
  done
  return 1
}

# The page the reader is on, from the toolbar's page and surah button: its label starts «الصفحة ٣٠٠، ». The label holds
# the surah too, so no selector finds it: the snapshot is searched here, and not logged, as it holds the ayahs.
current_page() {
  with_bars 'role=button label="البحث"' || return 0
  # shellcheck disable=SC2086 # as in run().
  $ad snapshot -i 2>/dev/null | python3 -c '
import re, sys
found = re.search("الصفحة ([٠-٩]+)، ", sys.stdin.read())
print(int(found.group(1)) if found else "")'
}

if [ "${SKIP_BUILD:-0}" != 1 ]; then
  echo "building Release (log: $out/xcodebuild.log)" >&2
  # ARCHS=arm64: the Kotlin framework has no x86_64 simulator slice, and Release builds every architecture.
  xcodebuild -project "$root/apps/ios/iosApp.xcodeproj" -scheme iosApp -configuration Release \
    -destination "id=$udid" -derivedDataPath "$derived" ARCHS=arm64 CODE_SIGNING_ALLOWED=NO \
    QURAN_PACK_DIR="$pack" build >"$out/xcodebuild.log" 2>&1 || {
    tail -30 "$out/xcodebuild.log" >&2
    exit 1
  }
fi
[ -d "$app/quran-data" ] || {
  echo "error: $app has no quran-data folder; rebuild without SKIP_BUILD" >&2
  exit 1
}
xcrun simctl install "$udid" "$app"

# 1. A cold launch: --relaunch ends a running copy first.
echo "launching" >&2
run open "$bundle" --relaunch
echo "step,phys_footprint_bytes" >"$out/marks.csv"
sh "$root/tools/perf/ios-footprint.sh" "$udid" "$bundle" "$out" >"$out/footprint.log" 2>&1 &
sampler=$!
trap 'kill -TERM "$sampler" 2>/dev/null || true; run close || true' EXIT

# The window's size in points, from the root element, for the taps and swipes.
size=$(query get attrs 'label="آي وبيان"' |
  awk -F'[:,]' '/"width"/ { gsub(/ /, "", $2); w = $2 } /"height"/ { gsub(/ /, "", $2); h = $2 } END { print w, h }')
# shellcheck disable=SC2086 # "<width> <height>", split on purpose.
set -- $size
width=$1
height=$2
center_x=$((width / 2))
center_y=$((height / 2))

# The reader is up once its bars show «البحث»; the pack gate has no such button.
with_bars 'role=button label="البحث"' || {
  echo "error: the reader did not show (see $log)" >&2
  exit 1
}
# The mode button (only an icon in tafsir mode) opens a menu with one row per mode. The pages of text, the tafsir
# mode and the text mushaf, are left for the mushaf pages this scenario measures.
for mode in "وضع التفسير" "المصحف النصي"; do
  if run wait "role=button label=\"$mode\"" 500; then
    echo "leaving $mode" >&2
    run press "role=button label=\"$mode\""
    run wait 'label="المصحف"' 3000
    run press 'label="المصحف"'
    break
  fi
done
mark launched

# 2. The start page through search.
# The field by its accessibility label: its placeholder after what it is for (strings_search.xml, search_field).
search_field='label="البحث: سورة، أو البقرة ٢٥٥، أو كلمة، أو صفحة"'
# The bars may start hiding between the wait and the tap, so a tap that opened no field is tried again.
opened=0
for _ in 1 2 3 4 5; do
  with_bars 'role=button label="البحث"' || break
  run press 'role=button label="البحث"' || continue
  if run wait "$search_field" 3000; then
    opened=1
    break
  fi
done
if [ "$opened" != 1 ]; then
  echo "error: the search field did not open (see $log)" >&2
  exit 1
fi
# Compose reads the field back as something other than its text, which agent-device reports as a failed entry; whether
# the page opened is what tells.
run fill "$search_field" "$start_page" || true
run keyboard enter
sleep 2
page=$(current_page)
if [ "$page" != "$start_page" ]; then
  echo "error: search opened page '$page', not $start_page (see $log)" >&2
  exit 1
fi
mark "page$start_page"

# 3. Fast swipes, left to right across the middle of the page.
run swipe $((width / 10)) "$center_y" $((width * 9 / 10)) "$center_y" --count "$swipes" --pause-ms 50
mark swiped

# 4. Idle, then optionally a memory warning.
sleep 10
mark idle
if [ "${MEMORY_WARNING:-0}" = 1 ]; then
  if [ "${AWAY:-0}" = 1 ]; then
    with_bars 'role=button label="الإعدادات"' && run press 'role=button label="الإعدادات"'
    sleep 5
    # The reader's search button is gone once the settings cover it.
    if run wait 'role=button label="البحث"' 1000; then
      echo "error: the settings did not open (see $log)" >&2
      exit 1
    fi
    mark away
  fi
  xcrun swift "$root/tools/perf/ios-memory-warning.swift" "$udid" >&2
  sleep 10
  mark afterMemoryWarning
  if ! xcrun simctl spawn "$udid" log show --last 1m \
    --predicate 'eventMessage CONTAINS "Received memory warning"' 2>/dev/null | grep -q "AyWaBayan"; then
    echo "warning: the app logged no memory warning; the afterMemoryWarning step is not one" >&2
  fi
fi

kill -TERM "$sampler"
wait "$sampler" || true
trap - EXIT
# Back from the settings (AWAY=1) to the reader, whose toolbar tells the page.
if [ "${MEMORY_WARNING:-0}" = 1 ] && [ "${AWAY:-0}" = 1 ]; then
  run press 'role=button label="رجوع"' || true
  sleep 2
fi
# After the measured steps, so the taps it may need do not count: a swipe that did not turn a page shows here.
echo "reached page $(current_page) after $swipes swipes from $start_page" | tee "$out/pages.txt" >&2
# Let go of the simulator, so the next run (or the next agent) can open its own session on it.
run close || true
cat "$out/summary.txt"
