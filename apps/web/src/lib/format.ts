/**
 * Numbers use Arabic-Indic digits, as the mushaf does. The numbering system is pinned explicitly because the
 * default for the bare `ar` locale differs between ICU versions, which would make server-rendered and
 * browser-rendered numbers disagree.
 */
const formatter = new Intl.NumberFormat("ar-u-nu-arab");

export function formatNumber(value: number): string {
  return formatter.format(value);
}
