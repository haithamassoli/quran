#!/bin/sh
# Fails when the UI code breaks one of the right-to-left rules of docs/internals/rtl.md that a pattern can recognise:
#
#   web (apps/web/src, packages/ui/src)  a physical Tailwind class (ml-*, pl-*, left-*, text-left, border-l,
#                                        rounded-r ...) where a logical one belongs (web rule 3)
#   Compose (shared/ui, not the tests)   TextAlign.Start or TextAlign.End (native rule 8) and softWrap = false
#                                        (native rule 9)
#
# Comment lines are not checked, so a comment can name the forbidden form. A line that needs one anyway gets a
# comment with "rtl-check: allow" and the reason, on the line itself or in the comment right above it. Run by CI
# and by the lefthook pre-commit hook; it reads the tracked files of the working tree.
#
#   sh tools/check-rtl.sh
set -eu

status=0

# Prints the lines of the tracked files under the given pathspecs that match the extended regular expression,
# leaving out comment lines and allowed lines. Arabic file names pass through unquoted (core.quotePath=false), and a
# file deleted but not staged yet, which git still lists, is left out: awk stops at a file it cannot open.
offending() {
  pattern=$1
  shift
  # Not in one pipe with the filter: the script has to stop when git fails, instead of finding nothing to check.
  files=$(git -c core.quotePath=false ls-files -- "$@")
  files=$(printf '%s\n' "$files" | while IFS= read -r file; do
    if [ -f "$file" ]; then printf '%s\n' "$file"; fi
  done)
  [ -n "$files" ] || return 0
  printf '%s\n' "$files" | tr '\n' '\0' | xargs -0 awk -v pattern="$pattern" '
    FNR == 1 { above = 0 }
    {
      marked = $0 ~ /rtl-check: allow/
      # A comment line only carries the marker on to the code below it, through a comment of several lines.
      if ($0 ~ /^[[:space:]]*(\/\/|\/\*|\*|\{\/\*)/) {
        above = above || marked
        next
      }
      if (!marked && !above && $0 ~ pattern) print FILENAME ":" FNR ":" $0
      above = 0
    }'
}

report() {
  if [ -n "$2" ]; then
    echo "$1 (docs/internals/rtl.md):"
    echo "$2"
    status=1
  fi
}

# A class starts after a quote, a space, a variant ("md:", "rtl:"), "!" or "{", may be negative ("-ml-2"), and
# either carries a value ("ml-2", "left-[3px]") or ends there ("border-l", "text-left").
before="(^|[[:space:]\"'\`:!{(,])-?"
after="(\$|[[:space:]\"'\`,;)}])"
with_value="(m[lr]|p[lr]|left|right|inset-[lr]|scroll-[mp][lr]|border-[lr]|rounded-[lr]|rounded-[tb][lr])-[0-9a-z[]"
bare="(border-[lr]|rounded-[lr]|rounded-[tb][lr]|text-left|text-right|float-left|float-right|clear-left|clear-right)"
web=$(offending "$before($with_value|$bare$after)" \
  'apps/web/src/*.ts' 'apps/web/src/*.tsx' 'apps/web/src/*.css' \
  'packages/ui/src/*.ts' 'packages/ui/src/*.tsx' 'packages/ui/src/*.css')
report "Physical Tailwind classes; use the logical ones (ms-*, ps-*, start-*, text-start, border-s, rounded-s ...)" "$web"

compose=':(glob)shared/ui/src/*Main/**/*.kt'
align=$(offending 'TextAlign[.](Start|End)([^A-Za-z0-9_]|$)' "$compose")
report "TextAlign.Start and TextAlign.End follow the paragraph direction; name a side with TextAlign.Left or TextAlign.Right" "$align"
nowrap=$(offending 'softWrap[[:space:]]*=[[:space:]]*false' "$compose")
report "softWrap = false clips right-to-left text at its start; use maxLines = 1 and fade the end (FadingText)" "$nowrap"

exit $status
