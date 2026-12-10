#!/bin/sh
# Runs the checks that the changes of this branch can affect, and nothing else: the local counterpart of the
# path filters of .github/workflows/ci.yml, which this script mirrors (keep the two in step). CI still runs
# every job a pull request touches; this is for checking a change before calling it done.
#
#   pnpm check:changed                     changes since the merge base with origin/main, committed or not
#   pnpm check:changed --base <ref>        compare with another branch or commit
#   pnpm check:changed --e2e               also the Playwright tests, when the web app is affected
#   pnpm check:changed --no-ios            skip the iOS simulator tests and the Xcode build (slow)
#   pnpm check:changed --dry-run           print the commands without running them
#
# A check whose tool is not installed (a JDK for Gradle, ruff, swiftlint, actionlint, zizmor, Xcode off macOS)
# is reported as skipped, not failed: CI runs it. The exit status is 1 when any check that ran failed.
set -u

base=origin/main
e2e=false
ios_enabled=true
dry_run=false

while [ $# -gt 0 ]; do
  case $1 in
    --base)
      [ $# -ge 2 ] || { echo "--base needs a ref" >&2; exit 2; }
      base=$2
      shift 2
      ;;
    --e2e) e2e=true; shift ;;
    --no-ios) ios_enabled=false; shift ;;
    --dry-run) dry_run=true; shift ;;
    -h | --help)
      sed -n '2,13p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *) echo "Unknown option: $1 (see --help)" >&2; exit 2 ;;
  esac
done

root=$(git rev-parse --show-toplevel) || exit 2
cd "$root" || exit 2

merge_base=$(git merge-base HEAD "$base" 2>/dev/null) || {
  echo "Cannot find the merge base of HEAD and $base. Fetch it first (git fetch origin) or pass --base <ref>." >&2
  exit 2
}

# Committed, staged and unstaged changes since the merge base, plus untracked files that are not ignored.
# --no-renames lists both paths of a moved file, as the CI filter does. core.quotePath=false prints non-ASCII
# (Arabic) file names as they are instead of quoted octal escapes, which the patterns below would not match.
changed=$({
  git -c core.quotePath=false diff --no-renames --name-only "$merge_base"
  git -c core.quotePath=false ls-files --others --exclude-standard
} | sort -u)

if [ -z "$changed" ]; then
  echo "No changes since $base ($merge_base)."
  exit 0
fi

# True when a changed path matches one of the extended regular expressions given.
touches() {
  printf '%s\n' "$changed" | grep -E -q "$@"
}

# The filters of the "changes" job in ci.yml, in the same order.
workflow='^\.github/workflows/ci\.yml$'
gradle='^gradle/|^build-logic/|\.gradle\.kts$|^gradle\.properties$|^gradlew(\.bat)?$'

web=false; kotlin=false; ios=false; tools=false; swift=false; workflows=false
touches -e "$workflow" -e "$gradle" -e '^apps/web/' -e '^packages/' -e '^shared/core/' \
  -e '^[^/]*\.jsonc?$' -e '^pnpm-lock\.yaml$' -e '^pnpm-workspace\.yaml$' -e '^\.node-version$' -e '^\.npmrc$' && web=true
touches -e "$workflow" -e "$gradle" -e '^shared/' -e '^apps/android/' -e '^\.editorconfig$' -e '^config/' \
  -e '^tools/quran-data/schema/' && kotlin=true
touches -e "$workflow" -e "$gradle" -e '^shared/' -e '^apps/ios/' && ios=true
touches -e "$workflow" -e '^tools/quran-data/' -e '^ruff\.toml$' && tools=true
touches -e "$workflow" -e '^apps/ios/' -e '^\.swiftlint\.yml$' && swift=true
touches -e '^\.github/' && workflows=true

# The version CI pins for a linter it downloads (RUFF_VERSION, ZIZMOR_VERSION in ci.yml), or nothing.
ci_version() {
  sed -n "s/^  $1: \"\([^\"]*\)\".*$/\1/p" .github/workflows/ci.yml
}

# Gradle needs a JDK; the web checks need one too, because they build @aywabayan/core with Gradle (the same
# test as the lefthook jobs).
has_java() {
  [ -n "${JAVA_HOME:-}" ] || java -version >/dev/null 2>&1
}

passed=""; failed=""; skipped=""

# run <label> <command...>
run() {
  label=$1
  shift
  echo
  echo "==> $label: $*"
  if [ "$dry_run" = true ]; then
    return
  fi
  if "$@"; then
    passed="$passed\n  $label"
  else
    failed="$failed\n  $label"
  fi
}

skip() {
  echo
  echo "--> skipped $1: $2"
  skipped="$skipped\n  $1 ($2)"
}

echo "Changes since $base ($(git rev-parse --short "$merge_base")):"
printf '%s\n' "$changed" | sed 's/^/  /'
echo
echo "Affected: web=$web kotlin=$kotlin ios=$ios tools=$tools swift=$swift workflows=$workflows"

run "public files" sh tools/check-public-files.sh

if [ "$web" = true ]; then
  if [ ! -d node_modules ]; then
    skip "web" "no node_modules, run pnpm install"
  else
    run "biome" pnpm lint
    run "sherif" pnpm check:deps
    if has_java; then
      # These build @aywabayan/core with Gradle first; Turborepo replays packages that did not change.
      run "build" pnpm build
      run "typecheck" pnpm typecheck
      run "web unit tests" pnpm test
      if [ "$e2e" = true ]; then
        run "playwright" pnpm e2e
      fi
    else
      skip "web build, typecheck and tests" "no JDK, needed to build @aywabayan/core"
    fi
    run "knip" pnpm knip
  fi
fi

if [ "$kotlin" = true ]; then
  # The same tasks as the kotlin job, in one Gradle run. Modules whose inputs did not change are up to date
  # or come from the build cache, so only what the change can affect does real work.
  if has_java; then
    run "kotlin" ./gradlew spotlessCheck detekt jvmTest jsTest testAndroidHostTest :apps:android:assembleDebug lint \
      --continue
  else
    skip "kotlin" "no JDK"
  fi
fi

if [ "$ios" = true ]; then
  if [ "$ios_enabled" = false ]; then
    skip "ios" "--no-ios"
  elif [ "$(uname -s)" != Darwin ] || ! command -v xcodebuild >/dev/null 2>&1; then
    skip "ios" "needs macOS with Xcode"
  elif ! has_java; then
    skip "ios" "no JDK"
  else
    run "ios unit tests" ./gradlew iosSimulatorArm64Test --continue
    # A generic destination needs no simulator. ARCHS=arm64: the shared modules have no x86_64 simulator target.
    run "xcode build" xcodebuild -quiet -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
      -destination 'generic/platform=iOS Simulator' ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build
  fi
fi

if [ "$tools" = true ]; then
  # The version CI pins, through uvx, so that local and CI results agree; an installed ruff otherwise.
  ruff_version=$(ci_version RUFF_VERSION)
  if [ -n "$ruff_version" ] && command -v uvx >/dev/null 2>&1; then
    run "ruff check" uvx "ruff@$ruff_version" check
    run "ruff format" uvx "ruff@$ruff_version" format --check --diff
  elif command -v ruff >/dev/null 2>&1; then
    run "ruff check" ruff check
    run "ruff format" ruff format --check --diff
  else
    skip "ruff" "neither uvx nor ruff installed"
  fi
  run "pack builder tests" python3 -I tools/quran-data/test_build_data.py
fi

if [ "$swift" = true ]; then
  if command -v swiftlint >/dev/null 2>&1; then
    run "swiftlint" swiftlint lint --strict --quiet
  else
    skip "swiftlint" "not installed"
  fi
fi

if [ "$workflows" = true ]; then
  if command -v actionlint >/dev/null 2>&1; then
    run "actionlint" actionlint
  else
    skip "actionlint" "not installed"
  fi
  # --offline: the online audits need a GitHub token; CI runs them.
  zizmor_version=$(ci_version ZIZMOR_VERSION)
  if [ -n "$zizmor_version" ] && command -v uvx >/dev/null 2>&1; then
    run "zizmor" uvx "zizmor@$zizmor_version" --offline .github
  elif command -v zizmor >/dev/null 2>&1; then
    run "zizmor" zizmor --offline .github
  else
    skip "zizmor" "neither zizmor nor uvx installed"
  fi
fi

if [ "$dry_run" = true ]; then
  exit 0
fi

echo
echo "Summary"
[ -n "$passed" ] && printf "passed:%b\n" "$passed"
[ -n "$skipped" ] && printf "skipped:%b\n" "$skipped"
if [ -n "$failed" ]; then
  printf "FAILED:%b\n" "$failed"
  exit 1
fi
exit 0
