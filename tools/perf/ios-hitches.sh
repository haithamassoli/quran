#!/bin/sh
# Records Instruments' Animation Hitches on a physical iPhone while a fixed gesture runs in the Release app: the
# page slider scrubbed in three drags (as SliderBenchmark does on Android), or 20 page swipes. A simulator renders
# through the Mac's GPU, so hitches need a phone (tools/perf/README.md, "Phones").
#
#   sh tools/perf/ios-hitches.sh <device> <out dir> <scrub|swipe> [runs]
#
#   <device>   the phone, as xcrun devicectl list devices names it (its identifier or UDID)
#   <out dir>  outside the repository: one <scenario><n>.trace per run, with its log and a summary line
#   runs       how many recordings, 3 by default
#
# The app must be installed in Release on the phone, unlocked, with the reader open: the script opens it, shows
# the reader's bars (and for a scrub the card with the slider), finds the app's process from its bundle id
# (ios-hitches.py) and attaches the recording to it, so the app is not relaunched. Each run prints "PERF hitches ...":
# the number of hitches, their total and longest duration in ms, and for a scrub the slider's value at the end.
#
# Environment:
#   BUNDLE         the app's bundle id (default com.haithamassoli.aywabayan)
#   AGENT_DEVICE   the agent-device command bound to the phone (default: agent-device --session
#                  perf-hitches-<device> --platform ios --udid <device>). A phone may also need agent-device's
#                  runner signing settings in the environment (AGENT_DEVICE_IOS_TEAM_ID and the like).
#   TIME_LIMIT     length of each recording (default 16s)
#   CENTRE         "x y" in points of a tap on the page, which shows the bars (default 207 448: iPhone 11)
#   SWIPE          "x1 x2 y" in points of the page swipes (default "41 372 448": iPhone 11)
set -eu

if [ $# -lt 3 ]; then
  sed -n '2,24p' "$0" | sed 's/^# \{0,1\}//'
  exit 2
fi
device=$1
scenario=$3
runs=${4:-3}
case "$scenario" in
  scrub | swipe) ;;
  *)
    echo "error: the scenario is scrub or swipe, not $scenario" >&2
    exit 2
    ;;
esac
root=$(cd "$(dirname "$0")/../.." && pwd -P)
mkdir -p "$2"
out=$(cd "$2" && pwd -P)
case "$out/" in
  "$root"/*)
    echo "error: the output dir must be outside the repository: $out" >&2
    exit 2
    ;;
esac
helper="$root/tools/perf/ios-hitches.py"
bundle=${BUNDLE:-com.haithamassoli.aywabayan}
ad=${AGENT_DEVICE:-agent-device --session perf-hitches-$device --platform ios --udid $device}
limit=${TIME_LIMIT:-16s}
# shellcheck disable=SC2086 # word splitting of the coordinate lists is intended
set -- ${CENTRE:-207 448} ${SWIPE:-41 372 448}
centre_x=$1 centre_y=$2 swipe_a=$3 swipe_b=$4 swipe_y=$5
slider='label="الانتقال إلى صفحة"'

# The toolbar's page button, «الصفحة ٥٠، آل عمران», as a ref. It is there whenever the bars are.
page_button() {
  $ad snapshot -i 2>/dev/null | sed -n 's/^ *\(@e[0-9]*\) \[button\] "الصفحة .*/\1/p' | head -n 1
}

# A tap on the page shows the bars.
ensure_bars() {
  for _ in 1 2 3; do
    if [ -n "$(page_button)" ]; then return 0; fi
    $ad press "$centre_x" "$centre_y" >/dev/null 2>&1
    sleep 1
  done
  if [ -n "$(page_button)" ]; then return 0; fi
  echo "error: the reader's bars did not show" >&2
  return 1
}

# The slider is in a card over the toolbar, which the page button opens. It stays open from page to page.
ensure_slider() {
  for _ in 1 2 3; do
    if $ad get attrs "$slider" >/dev/null 2>&1; then return 0; fi
    ensure_bars
    $ad press "$(page_button)" >/dev/null 2>&1 || true
    sleep 1
  done
  if $ad get attrs "$slider" >/dev/null 2>&1; then return 0; fi
  echo "error: the page slider did not open" >&2
  return 1
}

# The swipes are measured without the card, which an earlier scrub leaves open. The button that opens it closes it.
close_slider() {
  if $ad get attrs "$slider" >/dev/null 2>&1; then
    $ad press "$(page_button)" >/dev/null 2>&1 || true
    sleep 1
  fi
}

# drag <from> <to>, in percent of the track.
drag() {
  ensure_slider
  # shellcheck disable=SC2046 # the three numbers are three arguments
  set -- $($ad get attrs "$slider" | python3 -I "$helper" drag "$1" "$2")
  $ad gesture pan "$1" "$2" "$3" 0 1500 >/dev/null
  sleep 1.2
}

# As SliderBenchmark: page 1 is at the right end, so to the end of the mushaf, back, then halfway.
scrub() {
  drag 80 20
  drag 20 80
  drag 80 50
}

swipe() {
  $ad swipe "$swipe_a" "$swipe_y" "$swipe_b" "$swipe_y" --count 10 --pause-ms 50 >/dev/null
  $ad swipe "$swipe_b" "$swipe_y" "$swipe_a" "$swipe_y" --count 10 --pause-ms 50 >/dev/null
}

run=1
while [ "$run" -le "$runs" ]; do
  name="$out/$scenario$run"
  $ad open "$bundle" >/dev/null
  sleep 2
  if [ "$scenario" = scrub ]; then
    ensure_slider
  else
    close_slider
    ensure_bars
  fi
  pid=$(python3 -I "$helper" pid "$device" "$bundle")
  xcrun xctrace record --template 'Animation Hitches' --device "$device" --attach "$pid" --time-limit "$limit" \
    --output "$name.trace" --no-prompt >"$name.txt" 2>&1 &
  recording=$!
  # Instruments needs a few seconds before it records.
  sleep 4
  if [ "$scenario" = scrub ]; then
    scrub
    $ad get attrs "$slider" 2>/dev/null | grep '"value"' >"$name.page" || true
  else
    swipe
  fi
  wait "$recording" || true
  python3 -I "$helper" summary "$name.trace"
  run=$((run + 1))
done
