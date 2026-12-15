#!/bin/sh
# Runs the Android Macrobenchmarks (apps/benchmark) on the connected device or emulator and prints a summary of
# their results. The app is built with the data pack; the run leaves the app installed (connected tests
# otherwise uninstall it, and its saved state with it). It is the separate `.perf` app, so a store copy on the same
# phone is left alone. Emulator numbers compare two builds on the same emulator; they say nothing about a phone.
#
#   tools/perf/android-bench.sh <output dir> [test class ...]
#
#   <output dir>   outside the repository: results, Perfetto traces and summary.txt go there, one folder per run
#   test class     e.g. PagerBenchmark; all of them by default
#
# Environment:
#   ANDROID_SERIAL      the device, when more than one is connected (adb devices)
#   AYWABAYAN_PACK_DIR  the folder that holds quran-data/ (default: build/quran-pack of this checkout)
#   PERF_ITERATIONS     measured iterations per test instead of the tests' own (10); a low value checks the harness
set -eu

if [ $# -lt 1 ]; then
  sed -n '2,16p' "$0" | sed 's/^# \{0,1\}//'
  exit 2
fi

root=$(cd "$(dirname "$0")/../.." && pwd -P)
mkdir -p "$1"
out=$(cd "$1" && pwd -P)
shift
case "$out/" in
  "$root"/*)
    echo "The output dir must be outside the repository: $out" >&2
    exit 2
    ;;
esac

pack=${AYWABAYAN_PACK_DIR:-$root/build/quran-pack}
if [ ! -d "$pack/quran-data" ]; then
  echo "No data pack at $pack (set AYWABAYAN_PACK_DIR to the folder that holds quran-data/)" >&2
  exit 2
fi

results="$root/apps/benchmark/build/outputs/connected_android_test_additional_output"
status=0

# One Gradle run; its results are copied to $out/<name> before the next run replaces them.
run() {
  name=$1
  shift
  echo "== $name"
  rm -rf "$results"
  if ! "$root/gradlew" -p "$root" :apps:benchmark:connectedBenchmarkReleaseAndroidTest \
    "-Paywabayan.packDir=$pack" \
    -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true \
    ${PERF_ITERATIONS:+"-Pandroid.testInstrumentationRunnerArguments.perf.iterations=$PERF_ITERATIONS"} \
    "$@"; then
    echo "$name failed: $root/apps/benchmark/build/reports/androidTests/connected/benchmarkRelease/index.html" >&2
    status=1
  fi
  if [ -d "$results" ]; then
    rm -rf "${out:?}/$name"
    cp -R "$results" "$out/$name"
  fi
}

if [ $# -eq 0 ]; then
  run all
else
  for class in "$@"; do
    run "$class" "-Pandroid.testInstrumentationRunnerArguments.class=com.haithamassoli.aywabayan.benchmark.$class"
  done
fi

# The summary: frame percentiles of the jank tests, and median [min, max] of every other metric.
python3 -I - "$out" <<'EOF' | tee "$out/summary.txt"
import json
import pathlib
import sys

rows = []
for path in sorted(pathlib.Path(sys.argv[1]).rglob("*-benchmarkData.json")):
    for bench in json.loads(path.read_text())["benchmarks"]:
        test = f"{bench['className'].rsplit('.', 1)[-1]}.{bench['name']}"
        for metric, value in sorted(bench.get("sampledMetrics", {}).items()):
            rows.append((test, metric, f"P50 {value['P50']:.1f}  P90 {value['P90']:.1f}  P99 {value['P99']:.1f}"))
        for metric, value in sorted(bench.get("metrics", {}).items()):
            rows.append(
                (test, metric, f"{value['median']:.1f}  [{value['minimum']:.1f}, {value['maximum']:.1f}]")
            )

if not rows:
    print("No results.")
else:
    widths = [max(len(row[i]) for row in rows) for i in range(2)]
    for test, metric, numbers in rows:
        print(f"{test:<{widths[0]}}  {metric:<{widths[1]}}  {numbers}")
EOF

exit $status
