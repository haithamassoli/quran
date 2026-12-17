/**
 * The coloured page fonts of the tajweed mushaf in the browser, as native `TajweedPages` and `TajweedFonts` do:
 * the index row of a page, its QCF 4 font verified against the row's SHA-256, recoloured for the theme and
 * registered with the FontFace API, then measured once so each run can be stretched over its words.
 *
 * The font host answers with `Access-Control-Allow-Origin: *` and immutable caching, so the fonts are fetched
 * from it directly. Verified fonts and the index go to a Cache Storage of their own, so a page read once works
 * offline without the reader's offline download; a cached font that no longer matches is fetched again, and a
 * font that still does not match is never used (fail closed: the ordinary page stays).
 */
import { applyPalette, FIRST_GLYPH, findRow, fontMetrics, sha256, type TajweedRow } from "./layout";

const fontUrl = (page: number) =>
  `https://verses.quran.foundation/fonts/quran/hafs/v4/colrv1/ttf/p${page}.ttf`;
const indexUrl = "/api/tajweed";
const cacheName = "aywabayan-tajweed-v1";
// The three pages on screen in a spread or a scroll, their neighbours, and the last few the reader turned away from.
const CAPACITY = 12;

/** A theme's colours: `night` picks the dark rule colours, `ink` the plain letters. */
export interface Theme {
  night: boolean;
  ink: string;
}

/** A page's registered font and what the layout needs from it, the widths in em of its runs per line. */
export interface ColouredPage {
  row: TajweedRow;
  family: string;
  widths: number[][];
  /** The font's ascent and its ascent plus descent, in em: the baseline sits `ascent` below a box this high. */
  ascent: number;
  height: number;
}

/** COLRv1 draws the rules in layers; a browser without it would show plain letters, so it keeps the pack's page. */
export function supportsColour() {
  return typeof CSS !== "undefined" && CSS.supports("font-tech(color-COLRv1)");
}

function open() {
  return typeof caches === "undefined"
    ? Promise.resolve(undefined)
    : caches.open(cacheName).catch(() => undefined);
}

let index: Promise<string> | undefined;
/** The index from the network, so a deployment's reviewed fonts apply at once, or the last copy offline. */
function readIndex() {
  index ??= (async () => {
    const cache = await open();
    try {
      const response = await fetch(indexUrl);
      if (!response.ok) throw new Error(`Tajweed index: ${response.status}`);
      const text = await response.text();
      cache?.put(indexUrl, new Response(text)).catch(() => {});
      return text;
    } catch (error) {
      const saved = await cache?.match(indexUrl).catch(() => undefined);
      if (saved) return saved.text();
      throw error;
    }
  })().catch((error) => {
    index = undefined;
    throw error;
  });
  return index;
}

async function verifiedFont(row: TajweedRow, signal: AbortSignal) {
  const url = fontUrl(row.page);
  const cache = await open();
  const saved = await cache?.match(url).catch(() => undefined);
  if (saved) {
    const bytes = await saved.arrayBuffer();
    if ((await sha256(bytes)) === row.digest) return bytes;
  }
  const response = await fetch(url, {
    mode: "cors",
    signal: AbortSignal.any([signal, AbortSignal.timeout(20_000)]),
  });
  if (!response.ok) throw new Error(`QCF download failed: ${response.status}`);
  const bytes = await response.arrayBuffer();
  if ((await sha256(bytes)) !== row.digest)
    throw new Error(`Unexpected QCF font for page ${row.page}`);
  // No room left: the verified page still serves this visit.
  cache?.put(url, new Response(bytes, { headers: { "Content-Type": "font/ttf" } })).catch(() => {});
  return bytes;
}

/** The em widths a browser lays the runs out at, and the font's vertical metrics, from the registered face. */
function measure(row: TajweedRow, family: string, bytes: Uint8Array) {
  const context = document.createElement("canvas").getContext("2d");
  if (!context) throw new Error("No canvas to measure the tajweed font");
  const size = 100;
  context.font = `${size}px "${family}"`;
  if (!document.fonts.check(context.font)) throw new Error(`${family} is not ready`);
  context.direction = "rtl";
  const widths = row.lines.map((runs) =>
    runs.map((glyphs) => context.measureText(glyphs).width / size),
  );
  const box = context.measureText(String.fromCharCode(FIRST_GLYPH));
  const ascent = box.fontBoundingBoxAscent / size;
  const height = (box.fontBoundingBoxAscent + box.fontBoundingBoxDescent) / size;
  return Number.isFinite(ascent) && Number.isFinite(height) && height > 0
    ? { widths, ascent, height }
    : { widths, ...fontMetrics(bytes) };
}

interface Entry {
  promise?: Promise<ColouredPage>;
  value?: ColouredPage;
  face?: FontFace;
  /** Aborted when the entry is evicted: its download stops, and a font that loads after is never registered. */
  controller: AbortController;
}
const pages = new Map<string, Entry>();
const keyOf = (page: number, theme: Theme) =>
  `${page}-${theme.night ? "night" : "day"}-${theme.ink.replace("#", "")}`;

/** Page `page` in `theme` as loaded lately, without waiting: a page turned back to shows its colours at once. */
export function cachedPage(page: number, theme: Theme) {
  const key = keyOf(page, theme);
  const entry = pages.get(key);
  if (!entry?.value) return;
  // The most recently used last.
  pages.delete(key);
  pages.set(key, entry);
  return entry.value;
}

async function load(entry: Entry, page: number, theme: Theme, family: string) {
  const { signal } = entry.controller;
  const row = findRow(await readIndex(), page);
  signal.throwIfAborted();
  const bytes = new Uint8Array(await verifiedFont(row, signal));
  signal.throwIfAborted();
  applyPalette(bytes, row.palette, theme.night, theme.ink);
  const face = new FontFace(family, bytes);
  await face.load();
  // Evicted while it loaded: registered now, the face would stay in the document with nothing left to delete it.
  signal.throwIfAborted();
  document.fonts.add(face);
  entry.face = face;
  entry.value = { row, family, ...measure(row, family, bytes) };
  return entry.value;
}

/**
 * Loads page `page` in `theme`; a failure is forgotten, so the next call tries again. A load evicted before it ends,
 * by newer pages, rejects with an `AbortError`.
 */
export function loadColouredPage(page: number, theme: Theme): Promise<ColouredPage> {
  const key = keyOf(page, theme);
  const kept = pages.get(key)?.promise;
  if (kept) return kept;
  const entry: Entry = { controller: new AbortController() };
  const promise = load(entry, page, theme, `qcf4-${key}`);
  entry.promise = promise;
  promise.catch(() => {
    if (pages.get(key) === entry) pages.delete(key);
    if (entry.face) document.fonts.delete(entry.face);
  });
  pages.set(key, entry);
  while (pages.size > CAPACITY) {
    const [oldest, old] = pages.entries().next().value ?? [];
    if (!oldest || !old) break;
    pages.delete(oldest);
    old.controller.abort();
    if (old.face) document.fonts.delete(old.face);
  }
  return promise;
}
