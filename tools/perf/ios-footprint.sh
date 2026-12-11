#!/bin/sh
# Samples the memory of an app running on an iOS simulator, once a second, and prints its peak and final
# physical footprint: the number iOS uses to decide when to kill an app (Xcode's memory gauge shows the same).
#
#   sh tools/perf/ios-footprint.sh <UDID> <bundle id> <out dir> [seconds]
#
# Without [seconds] it samples until the app exits or the script gets SIGINT/SIGTERM (ios-scenario.sh stops it
# that way); either way it ends with the summary. Output in <out dir>:
#
#   footprint.csv   t_s,phys_footprint_bytes,phys_footprint_peak_bytes, one row a second
#   summary.txt     the PERF line printed at the end, plus `vmmap --summary` of the final state
#
# A simulator app is a process of the host Mac, so the host's `footprint` reads it directly. phys_footprint_peak
# is the kernel's own high-water mark, so a spike between two samples still counts. Memory sizes from a
# simulator are usable for before/after comparisons; frame timings from one are not (tools/perf/README.md).
# Set VMMAP_EVERY=<n> to also save `vmmap --summary` every n seconds: vmmap suspends the app while it reads it,
# so it is off by default.
set -eu

if [ $# -lt 3 ]; then
  echo "usage: $0 <UDID> <bundle id> <out dir> [seconds]" >&2
  exit 2
fi
udid=$1
bundle=$2
out=$3
seconds=${4:-0}
vmmap_every=${VMMAP_EVERY:-0}

# The pid of the running app: launchd in the simulator lists it as UIKitApplication:<bundle id>[...].
app_pid() {
  xcrun simctl spawn "$udid" launchctl list 2>/dev/null |
    awk -v id="UIKitApplication:${bundle}[" 'index($3, id) == 1 && $1 ~ /^[0-9]+$/ { print $1; exit }'
}

pid=""
tries=0
while [ -z "$pid" ]; do
  pid=$(app_pid)
  [ -n "$pid" ] && break
  tries=$((tries + 1))
  if [ "$tries" -ge 30 ]; then
    echo "error: $bundle is not running on $udid (waited 30 s)" >&2
    exit 1
  fi
  sleep 1
done

mkdir -p "$out"
csv="$out/footprint.csv"
echo "t_s,phys_footprint_bytes,phys_footprint_peak_bytes" >"$csv"

# Prints "<phys_footprint> <phys_footprint_peak>" in bytes, or nothing once the process is gone.
sample() {
  footprint -f bytes --noCategories --pid "$pid" 2>/dev/null |
    awk '/phys_footprint:/ { f = $2 } /phys_footprint_peak:/ { p = $2 } END { if (f != "") print f, p }'
}

summarize() {
  trap - INT TERM
  [ -n "${pid:-}" ] && kill -0 "$pid" 2>/dev/null && vmmap --summary "$pid" >"$out/vmmap-final.txt" 2>&1 || true
  awk -F, -v pid="$pid" -v bundle="$bundle" '
    NR > 1 { n++; if ($2 > peak) peak = $2; if ($3 > kpeak) kpeak = $3; last = $2; t = $1 }
    END {
      mb = 1024 * 1024
      if (n == 0) { print "PERF footprint no samples (did the app exit?)"; exit 1 }
      printf "PERF footprint bundle=%s pid=%s samples=%d seconds=%d peakMib=%.1f kernelPeakMib=%.1f finalMib=%.1f\n",
        bundle, pid, n, t, peak / mb, kpeak / mb, last / mb
    }' "$csv" | tee "$out/summary.txt"
  if [ -f "$out/vmmap-final.txt" ]; then
    # The kernel's view, then the regions that hold most of a Compose app: malloc (Skia bitmaps among it) and
    # the GPU surfaces. The full table stays in vmmap-final.txt.
    grep -E "^(Physical footprint|IOSurface |IOAccelerator |Malloc Small |Malloc Large )" "$out/vmmap-final.txt" \
      >>"$out/summary.txt" || true
  fi
  exit 0
}
trap summarize INT TERM

echo "sampling $bundle (pid $pid) on $udid into $csv" >&2
start=$(date +%s)
while :; do
  now=$(date +%s)
  elapsed=$((now - start))
  values=$(sample)
  [ -z "$values" ] && break
  # shellcheck disable=SC2086 # values is "<footprint> <peak>", split on purpose.
  set -- $values
  echo "$elapsed,$1,$2" >>"$csv"
  if [ "$vmmap_every" -gt 0 ] && [ $((elapsed % vmmap_every)) -eq 0 ]; then
    vmmap --summary "$pid" >"$out/vmmap-$elapsed.txt" 2>&1 || true
  fi
  [ "$seconds" -gt 0 ] && [ "$elapsed" -ge "$seconds" ] && break
  # Sleep in the background and wait for it, so SIGTERM is handled at once instead of after the sleep.
  sleep 1 &
  wait $! || true
done
summarize
