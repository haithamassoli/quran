/**
 * Numbers use Arabic-Indic digits, as the mushaf does. The numbering system is pinned explicitly because the
 * default for the bare `ar` locale differs between ICU versions, which would make server-rendered and
 * browser-rendered numbers disagree.
 */
const formatter = new Intl.NumberFormat("ar-u-nu-arab");

export function formatNumber(value: number): string {
  return formatter.format(value);
}

/** What a message that agrees with a number and shows it takes: `{count, plural, … few {{formatted} آيات}}`. */
export const counted = (count: number) => ({ count, formatted: formatNumber(count) });
