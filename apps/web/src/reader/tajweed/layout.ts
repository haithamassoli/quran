/**
 * The tajweed mushaf without the browser: the native index of the QCF 4 page fonts, the pairing of its glyph runs
 * with the pack's word boxes, and the colours written into a font's palette. Ported from the native app
 * (`reader/TajweedPage.kt`, `reader/TajweedRule.kt`, `reader/rendering/TajweedRun.kt`) so that both draw the same
 * page; tools/quran-data/README.md ("Native tajweed index") describes the index.
 *
 * QCF 4 reuses the same character codes for different words on every page, so a font only means something with
 * the line breaks of its own row, and a font whose SHA-256 differs from the row is never used.
 */
import type { ReaderPage } from "../types";

/** The first glyph of every page font; the following glyphs count up from it, markers and pause signs included. */
export const FIRST_GLYPH = 0xfc41;
const LINES = 15;

/** One row of the index: a page, its font's SHA-256, the byte offset of its first CPAL colour and its lines. */
export interface TajweedRow {
  page: number;
  digest: string;
  palette: number;
  /** Per line, the glyph runs of the ayahs on it in reading order; an empty line keeps the pack's art. */
  lines: string[][];
}

/**
 * Reads one row: `page sha256 offset runs`, where runs holds 15 comma-separated lines. A number takes that many
 * successive glyphs, each `+` skips the ayah marker the reader draws itself, and `0` keeps the original line.
 */
export function parseRow(row: string): TajweedRow {
  const fields = row.trim().split(" ");
  const [page, digest, palette, runs] = [
    Number(fields[0]),
    fields[1] ?? "",
    Number(fields[2]),
    fields[3] ?? "",
  ];
  if (
    fields.length !== 4 ||
    !Number.isInteger(page) ||
    page < 1 ||
    page > 604 ||
    !/^[0-9a-f]{64}$/.test(digest) ||
    !Number.isInteger(palette) ||
    palette < 0
  )
    throw new Error(`Malformed tajweed row: ${row.slice(0, 40)}`);
  let glyph = FIRST_GLYPH;
  const lines = runs.split(",").map((line) =>
    line.split("+").flatMap((count, index) => {
      // A plus consumes the font's marker. The reader draws the number or bookmark in that gap.
      if (index > 0) glyph++;
      if (count === "" || count === "0") return [];
      const length = Number(count);
      if (!Number.isInteger(length) || length < 1) throw new Error(`Malformed run on page ${page}`);
      let text = "";
      for (let i = 0; i < length; i++) text += String.fromCharCode(glyph++);
      return [text];
    }),
  );
  if (lines.length !== LINES) throw new Error(`Page ${page} has ${lines.length} lines`);
  return { page, digest, palette, lines };
}

/** The row of `page` in the index, or in a part of it. */
export function findRow(index: string, page: number): TajweedRow {
  return parseRow(index.split("\n").find((row) => row.startsWith(`${page} `)) ?? "");
}

/** One ayah's glyphs on one line, between the outer edges of its words (fractions of the line from the left). */
export interface TajweedRun {
  key: number;
  glyphs: string;
  left: number;
  right: number;
}

/**
 * Pairs each line's runs with the ayahs on it, in reading order, as the native layout does. Each run spans its
 * ayah's words rather than the whole line, so the words cannot drift over the markers between them. A line whose
 * runs and ayahs do not match means the index and the pack disagree: the whole page then stays ordinary.
 */
export function layoutRuns(page: ReaderPage, row: TajweedRow): TajweedRun[][] {
  return row.lines.map((runs, index) => {
    if (!runs.length) return [];
    const line = index + 1;
    const groups = new Map<number, { left: number; right: number }>();
    // The pack lists a line's words in reading order (pack.ts), which is the order of the runs.
    for (const word of page.words) {
      if (word.line !== line) continue;
      const key = word.surah * 1000 + word.ayah;
      const group = groups.get(key);
      if (group) {
        group.left = Math.min(group.left, word.left);
        group.right = Math.max(group.right, word.right);
      } else groups.set(key, { left: word.left, right: word.right });
    }
    if (groups.size !== runs.length)
      throw new Error(`Page ${page.page} line ${line}: ${runs.length} runs, ${groups.size} ayahs`);
    return [...groups].map(([key, box], i) => ({ key, glyphs: runs[i] ?? "", ...box }));
  });
}

/**
 * The eight rules of the colour key in the native order, with their colours on a light and on a dark page and the
 * CPAL slots QCF 4 gives them. The black page uses the dark colours.
 */
export const rules = [
  { madd: true, name: "normal", light: "#997000", dark: "#ffd266", slots: [5] },
  { madd: true, name: "permitted", light: "#d45a00", dark: "#ff984b", slots: [4] },
  { madd: true, name: "connected", light: "#e00026", dark: "#ff80a4", slots: [9] },
  { madd: true, name: "necessary", light: "#8c0033", dark: "#ff5050", slots: [3] },
  { madd: false, name: "ghunnah", light: "#008339", dark: "#4ad783", slots: [6] },
  { madd: false, name: "qalqalah", light: "#0085ae", dark: "#40dfff", slots: [8] },
  { madd: false, name: "heavy", light: "#4145cc", dark: "#91a3ff", slots: [7] },
  { madd: false, name: "silent", light: "#797979", dark: "#9d9d9d", slots: [1, 2, 15] },
] as const;

/**
 * What the page colours: every rule, or the one the reader studies, with the other letters in the ink of the page
 * (native `TajweedFocus`, whose ids these are). `madds` is the four madds together.
 */
export const focuses = ["all", "madds", ...rules.map((rule) => rule.name)] as const;
export type Focus = (typeof focuses)[number];

export const toFocus = (stored: string | null | undefined): Focus =>
  focuses.find((focus) => focus === stored) ?? "all";

/** The rules that keep their colour. */
export const rulesOf = (focus: Focus) =>
  rules.filter((rule) => focus === "all" || (focus === "madds" ? rule.madd : rule.name === focus));

// The plain letters and their outlines take the page's ink, and so do parts of four words the fonts keep in a black of
// their own (13, «وَٱلنَّسْلَ» on page 32), which a dark page would hide.
const INK_SLOTS = [0, 13, 14];
const SLOTS = 16;

function rgb(hex: string) {
  const match = /^#([0-9a-f]{6})$/i.exec(hex);
  if (!match?.[1]) throw new Error(`Not a colour: ${hex}`);
  const value = Number.parseInt(match[1], 16);
  return [(value >> 16) & 255, (value >> 8) & 255, value & 255] as const;
}

/**
 * Writes the theme's colours into the default palette of a verified font, in memory, like the native app. CPAL
 * stores each colour as blue, green, red, alpha; the offset comes from the index, which was reviewed with the font.
 * The rules out of [focus] take the ink.
 */
export function applyPalette(
  bytes: Uint8Array,
  offset: number,
  night: boolean,
  ink: string,
  focus: Focus = "all",
) {
  if (offset + SLOTS * 4 > bytes.length) throw new Error("Palette outside the font");
  const paint = (slot: number, hex: string) => {
    const [r, g, b] = rgb(hex);
    bytes.set([b, g, r, 255], offset + slot * 4);
  };
  for (const slot of INK_SLOTS) paint(slot, ink);
  const coloured = rulesOf(focus);
  for (const rule of rules) {
    const colour = !coloured.includes(rule) ? ink : night ? rule.dark : rule.light;
    for (const slot of rule.slots) paint(slot, colour);
  }
}

/**
 * Takes the colour layers out of a verified page font, in memory, so that it draws its glyphs as plain text in the
 * CSS `color`: the ordinary page in every theme from one face. QCF 4's page fonts are COLR version 0 over complete
 * outlines in `glyf`, so without their `COLR` table they still hold every letter and diacritic. Renaming the table's
 * tag to `COLr` hides it from every font engine (an unknown table is ignored) and keeps the table directory sorted,
 * as strict font sanitizers want; the bytes of the tables themselves do not change.
 */
export function hideColour(bytes: Uint8Array) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const count = bytes.length >= 12 ? view.getUint16(4) : 0;
  for (let i = 0; i < count && 12 + 16 * i + 4 <= bytes.length; i++) {
    const record = 12 + 16 * i;
    if (String.fromCharCode(...bytes.subarray(record, record + 4)) !== "COLR") continue;
    bytes[record + 3] = "r".charCodeAt(0);
    return;
  }
  // A font without the table is not the reviewed one: drawing it in plain ink would hide nothing it should.
  throw new Error("No COLR table to hide");
}

/**
 * The ascent and the ascent plus descent of a font in em, from its `hhea` table: what a browser that cannot report
 * a font's box to a canvas (`fontBoundingBoxAscent`) uses to place the baseline.
 */
export function fontMetrics(bytes: Uint8Array) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const tables = new Map<string, number>();
  for (let i = 0; i < view.getUint16(4); i++) {
    const record = 12 + 16 * i;
    tables.set(
      String.fromCharCode(...bytes.subarray(record, record + 4)),
      view.getUint32(record + 8),
    );
  }
  const head = tables.get("head");
  const hhea = tables.get("hhea");
  if (head === undefined || hhea === undefined) throw new Error("No head or hhea table");
  const em = view.getUint16(head + 18);
  const ascent = view.getInt16(hhea + 4) / em;
  return { ascent, height: ascent - view.getInt16(hhea + 6) / em };
}

/** Lower-case hexadecimal SHA-256, as the index writes it. */
export async function sha256(bytes: ArrayBuffer) {
  const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
  return Array.from(digest, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

/**
 * Full lines of QCF 4 span about 16.25 em of the text measure, the line image inset by 2.7 % on each side like the
 * header (native `PageGeometry.lineTextWidth`): the size in `cqw` of the page width, the same on short lines.
 */
export const FONT_CQW = ((1 - 2 * 0.027) * 100) / 16.25;
/**
 * The baseline sits at 63 % of the 1440 × 232 line image, whose middle the reader puts at the middle of the row:
 * its distance below the middle, in `cqw`.
 */
export const BASELINE_CQW = (0.63 - 0.5) * ((232 / 1440) * 100);

/** How much a run of natural width `width` (in em) is stretched to fill its ayah's words, as native scales it. */
export function stretch(run: { left: number; right: number }, width: number) {
  return ((run.right - run.left) * 100) / Math.max(width * FONT_CQW, 0.01);
}
