#!/bin/sh
# Fails when the git index holds a file that must never be published from this public repository: the
# proprietary data-pack inputs and outputs of tools/quran-data (databases, APKs, realm files, fonts, the
# research folders) or any unexpectedly large file. Run by CI and by the lefthook pre-commit hook; it reads the
# index, so it also sees files that are staged but not committed yet.
#
#   sh tools/check-public-files.sh
set -eu

# Files larger than this are refused unless they are listed in ALLOWED_LARGE. The Android baseline profiles are
# a few MB of generated class and method names, no pack content (README, "Measuring performance").
MAX_BYTES=1048576
ALLOWED_LARGE='^(gradle/wrapper/gradle-wrapper\.jar|pnpm-lock\.yaml|apps/android/src/release/generated/baselineProfiles/(baseline|startup)-prof\.txt) \('

status=0

forbidden=$(git ls-files | grep -E -i '\.(db|db-journal|db-wal|sqlite|sqlite3|realm|apk|aab|ttf|otf)$|^(surahapp-re|ayahapp-re)/|(^|/)quran-data/(lines|ornaments|fonts)/' || true)
if [ -n "$forbidden" ]; then
  echo "These files must not be committed (proprietary data-pack material, see tools/quran-data/README.md):"
  echo "$forbidden"
  status=1
fi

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
