#!/bin/sh
# Check staged file sizes in CI and before each commit.
#
#   sh tools/check-public-files.sh
set -eu

# Files larger than this are refused unless they are listed in ALLOWED_LARGE. The Android baseline profiles are
# a few MB of generated class and method names (docs/operations/performance.md); similar.tsv is the scholars' table of
# similar passages, text the apps ship (tools/quran-data/README.md).
MAX_BYTES=1048576
ALLOWED_LARGE='^(gradle/wrapper/gradle-wrapper\.jar|pnpm-lock\.yaml|apps/android/src/release/generated/baselineProfiles/(baseline|startup)-prof\.txt|shared/ui/src/commonMain/composeResources/files/search/similar\.tsv) \('

status=0

large=$(git ls-files --format='%(objectname) %(path)' |
  git cat-file --batch-check='%(objectsize) %(rest)' |
  awk -v max="$MAX_BYTES" '$1 > max { size = $1; sub(/^[0-9]+ /, ""); print $0 " (" size " bytes)" }' |
  grep -E -v "$ALLOWED_LARGE" || true)
if [ -n "$large" ]; then
  echo "These files are larger than $MAX_BYTES bytes; allow them in tools/check-public-files.sh if they belong here:"
  echo "$large"
  status=1
fi

exit $status
