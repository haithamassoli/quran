/**
 * The QCF 4 page fonts in the browser, as native `TajweedPages` and `TajweedFonts` load them: the index row of a
 * page, its font verified against the row's SHA-256, prepared in memory, registered with the FontFace API and
 * measured once, so that each run of glyphs can be stretched over its ayah's words (tajweed/layout.ts).
 *
 * One download serves two faces of a page. The ordinary page (`loadPlainPage`) draws the font with its colour
 * layers hidden (`hideColour`): every glyph in the CSS `color`, so one face serves every theme. The tajweed mushaf
 * (tajweed/fonts.ts) writes the theme's rule colours into its palette instead. Both ask `verifiedFont`, which
 * shares a download in flight, keeps the verified bytes in Cache Storage and reads them from there afterwards: a
 * page's font crosses the network once even when both modes draw it.
 *
 * The font host answers with `Access-Control-Allow-Origin: *` and immutable caching, so the fonts are fetched from
 * it directly; the page's own script (boot.tsx) may have started the first page's rows and font already, and its
 * responses are taken over here. Verified fonts and the index go to a Cache Storage of their own, so a page
 * read once works offline without the reader's offline download. A cached font that no longer matches is fetched
 * again, past the browser's own cache if need be, and a font that still does not match is never used (fail closed:
 * the line images stay).
 */
import { takeEarly } from "./data";
import {
  FIRST_GLYPH,
  findRow,
  fontMetrics,
  hideColour,
  inkReader,
  type RunInk,
  sha256,
  type TajweedRow,
} from "./tajweed/layout";
import { PART_PAGES, tajweedPart } from "./tajweed/parts";

// boot.tsx fetches the opening page's font from the same address.
const fontUrl = (page: number) =>
  `https://verses.quran.foundation/fonts/quran/hafs/v4/colrv1/ttf/p${page}.ttf`;
// The whole index in one file, as earlier versions kept it: the rows of the pages read then, still wanted offline.
const wholeIndexUrl = "/api/tajweed";
// boot.tsx looks for the opening page's font under this name too.
export const cacheName = "aywabayan-tajweed-v1";

/** A page's registered font and what the layout needs from it, the ink of its runs per line. */
export interface QcfPage {
  row: TajweedRow;
  family: string;
  inks: RunInk[][];
  /** The font's ascent and its ascent plus descent, in em: the baseline sits `ascent` below a box this high. */
  ascent: number;
  height: number;
}

function open() {
  return typeof caches === "undefined"
    ? Promise.resolve(undefined)
    : caches.open(cacheName).catch(() => undefined);
}

/**
 * [index], when it holds the row of every page in the part with [page], to its end: kept, it answers for all of them.
 * A last row cut inside its runs still reads as a row, one that would leave words of the page undrawn.
 */
function whole(index: string, page: number) {
  if (!index.endsWith("\n")) throw new Error("Tajweed index cut short");
  const first = page - ((page - 1) % PART_PAGES);
  for (let n = first; n < first + PART_PAGES && n <= 604; n++) findRow(index, n);
  return index;
}

/**
 * The part of the index with the row of [page], from the network, so that a deployment's reviewed fonts apply by the
 * next visit (`rowsResponse`), or the last copy offline. An answer that is something else, a login page of the
 * network's say, or cut short, is not kept.
 */
async function readPart(part: string, page: number) {
  const url = `/api/${part}`;
  const cache = await open();
  try {
    const early = takeEarly(part);
    const response = await (early ? early.catch(() => fetch(url)) : fetch(url));
    if (!response.ok) throw new Error(`Tajweed index: ${response.status}`);
    const text = whole(await response.text(), page);
    cache?.put(url, new Response(text)).catch(() => {});
    return text;
  } catch (error) {
    const saved = await cache
      ?.match(url)
      .then((kept) => kept ?? cache.match(wholeIndexUrl))
      .catch(() => undefined);
    if (saved) return whole(await saved.text(), page);
    throw error;
  }
}

/** The parts of the index asked for on this visit, by name; one that failed leaves, so the next page asks again. */
const parts = new Map<string, Promise<string>>();
/**
 * Whether the last answer for the index was no index. A connection that failed (a `TypeError`) says nothing about the
 * next answer, and after one that dropped the row and the font are asked for side by side again.
 */
let indexBroken = false;
async function readRow(page: number) {
  const name = tajweedPart(page);
  let part = parts.get(name);
  if (!part) {
    part = readPart(name, page);
    part.then(
      () => {
        indexBroken = false;
      },
      (error) => {
        indexBroken = !(error instanceof TypeError);
        parts.delete(name);
      },
    );
    parts.set(name, part);
  }
  return findRow(await part, page);
}

/** A page's font whose bytes are those that its row of the index names, and that row. */
interface Verified {
  row: TajweedRow;
  bytes: ArrayBuffer;
}

/**
 * Asks for the row of [page] and its font side by side: the font's address needs only the page's number, and the row
 * only checks what came, before anything is kept or handed on. Without a row there is no font.
 */
async function download(
  page: number,
  signal: AbortSignal,
  priority: RequestPriority,
): Promise<Verified> {
  const rowed = readRow(page);
  // Awaited below, once there is something to check.
  rowed.catch(() => {});
  const url = fontUrl(page);
  const cache = await open();
  const saved = await cache?.match(url).catch(() => undefined);
  if (saved) {
    const [row, bytes] = await Promise.all([rowed, saved.arrayBuffer()]);
    if ((await sha256(bytes)) === row.digest) return { row, bytes };
  }
  // One font may be asked for in vain when the index is broken, not one for every page until it is whole again.
  if (indexBroken) await rowed;
  signal.throwIfAborted();
  const request = (cache: RequestCache) =>
    fetch(url, {
      mode: "cors",
      priority,
      cache,
      signal: AbortSignal.any([signal, AbortSignal.timeout(20_000)]),
    });
  const read = (response: Response) => {
    if (!response.ok) throw new Error(`QCF download failed: ${response.status}`);
    return response.arrayBuffer();
  };
  const fetched = async () => {
    const early = takeEarly(`font/${page}`);
    const response = early && (await early.catch(() => undefined));
    return read(response?.ok ? response : await request("default"));
  };
  // An index that fails is told at once: the page then needs the connection for its line images.
  let [row, bytes] = await Promise.all([rowed, fetched()]);
  if ((await sha256(bytes)) !== row.digest) {
    // The host calls its fonts immutable for a year, yet corrects one now and then: the browser may have answered
    // with the font from before the correction, and would go on doing so.
    bytes = await read(await request("reload"));
    if ((await sha256(bytes)) !== row.digest)
      throw new Error(`Unexpected QCF font for page ${page}`);
  }
  // No room left: the verified page still serves this visit.
  cache?.put(url, new Response(bytes, { headers: { "Content-Type": "font/ttf" } })).catch(() => {});
  return { row, bytes };
}

interface Download {
  promise: Promise<Verified>;
  controller: AbortController;
  users: number;
}
const downloads = new Map<number, Download>();

/**
 * The verified bytes of [page]'s font, as a copy of its own for the caller to prepare, with the row they were checked
 * against. Callers that ask while it downloads share the download; it stops once every one of them has given up
 * ([signal]), or once it has failed, a font on its way without its row included.
 */
function verifiedFont(page: number, signal: AbortSignal, priority: RequestPriority) {
  let shared = downloads.get(page);
  if (!shared) {
    const controller = new AbortController();
    const created: Download = {
      controller,
      users: 0,
      promise: download(page, controller.signal, priority),
    };
    // Settled, the bytes live on in Cache Storage (or the HTTP cache), not in memory.
    const forget = () => {
      if (downloads.get(page) === created) downloads.delete(page);
    };
    created.promise.then(forget, () => {
      forget();
      controller.abort();
    });
    downloads.set(page, created);
    shared = created;
  }
  const current = shared;
  current.users++;
  return new Promise<{ row: TajweedRow; bytes: Uint8Array<ArrayBuffer> }>((resolve, reject) => {
    const leave = () => {
      signal.removeEventListener("abort", abort);
      current.users--;
    };
    function abort() {
      leave();
      if (!current.users) {
        current.controller.abort();
        if (downloads.get(page) === current) downloads.delete(page);
      }
      reject(signal.reason);
    }
    if (signal.aborted) return abort();
    signal.addEventListener("abort", abort, { once: true });
    current.promise.then(
      ({ row, bytes }) => {
        leave();
        resolve({ row, bytes: new Uint8Array(bytes.slice(0)) });
      },
      (error) => {
        leave();
        reject(error);
      },
    );
  });
}

/** The ink of the runs, and the vertical metrics a browser lays the registered face out with. */
function measure(row: TajweedRow, family: string, bytes: Uint8Array) {
  const inkOf = inkReader(bytes);
  const inks = row.lines.map((runs) => runs.map(inkOf));
  const context = document.createElement("canvas").getContext("2d");
  if (!context) throw new Error("No canvas to measure the QCF font");
  const size = 100;
  context.font = `${size}px "${family}"`;
  if (!document.fonts.check(context.font)) throw new Error(`${family} is not ready`);
  const box = context.measureText(String.fromCharCode(FIRST_GLYPH));
  const ascent = box.fontBoundingBoxAscent / size;
  const height = (box.fontBoundingBoxAscent + box.fontBoundingBoxDescent) / size;
  return Number.isFinite(ascent) && Number.isFinite(height) && height > 0
    ? { inks, ascent, height }
    : { inks, ...fontMetrics(bytes) };
}

interface Entry {
  promise?: Promise<QcfPage>;
  value?: QcfPage;
  face?: FontFace;
  /** Aborted when the entry is evicted: its download stops, and a font that loads after is never registered. */
  controller: AbortController;
  /** The pages on screen that draw with it: an entry they hold is never evicted, its face never deleted. */
  holds: number;
}

/**
 * Registered page faces, at most [capacity] of them that nothing holds, the most recently used last. A page asked
 * for twice shares one load; a failure is forgotten, so the next call tries again; a load evicted before it ends,
 * by newer pages, rejects with an `AbortError`.
 */
export function pageFaces(capacity: number) {
  const entries = new Map<string, Entry>();
  const drop = (entry: Entry) => {
    entry.controller.abort();
    if (entry.face) document.fonts.delete(entry.face);
  };
  function trim() {
    for (const [key, entry] of entries) {
      if (entries.size <= capacity) break;
      if (entry.holds) continue;
      entries.delete(key);
      drop(entry);
    }
  }
  async function build(
    entry: Entry,
    page: number,
    family: string,
    prepare: (bytes: Uint8Array, row: TajweedRow) => void,
    priority: RequestPriority,
  ) {
    const { signal } = entry.controller;
    const { row, bytes } = await verifiedFont(page, signal, priority);
    signal.throwIfAborted();
    prepare(bytes, row);
    const face = new FontFace(family, bytes);
    await face.load();
    // Evicted while it loaded: registered now, the face would stay in the document with nothing left to delete it.
    signal.throwIfAborted();
    document.fonts.add(face);
    entry.face = face;
    entry.value = { row, family, ...measure(row, family, bytes) };
    return entry.value;
  }
  return {
    /** The face of [key] as loaded lately, without waiting: a page turned back to draws at once. */
    cached(key: string) {
      const entry = entries.get(key);
      if (!entry?.value) return;
      entries.delete(key);
      entries.set(key, entry);
      return entry.value;
    },
    load(
      key: string,
      page: number,
      family: string,
      prepare: (bytes: Uint8Array, row: TajweedRow) => void,
      priority: RequestPriority = "auto",
    ): Promise<QcfPage> {
      const kept = entries.get(key);
      if (kept?.promise) {
        entries.delete(key);
        entries.set(key, kept);
        return kept.promise;
      }
      const entry: Entry = { controller: new AbortController(), holds: 0 };
      const promise = build(entry, page, family, prepare, priority);
      entry.promise = promise;
      promise.catch(() => {
        if (entries.get(key) === entry) entries.delete(key);
        if (entry.face) document.fonts.delete(entry.face);
      });
      entries.set(key, entry);
      trim();
      return promise;
    },
    /** Keeps [key]'s face while a page on screen draws with it; the returned function lets it go. */
    hold(key: string) {
      const entry = entries.get(key);
      if (!entry) return () => {};
      entry.holds++;
      return () => {
        entry.holds--;
        trim();
      };
    },
  };
}

// The pages a spread or a scroll keeps mounted (the current one and two on each side), held while they show, the
// next ones warmed ahead, and the last few the reader turned away from.
const plain = pageFaces(16);
const plainKey = (page: number) => `${page}`;

/** Page `page`'s font for the ordinary page: its glyphs in the text colour, the same face in every theme. */
export function loadPlainPage(page: number, priority: RequestPriority = "auto") {
  return plain.load(plainKey(page), page, `qcf4-${page}-plain`, hideColour, priority);
}

/** Page `page`'s plain font if it is registered, without waiting. */
export function cachedPlainPage(page: number) {
  return plain.cached(plainKey(page));
}

/** Keeps page `page`'s plain font registered while it is on screen. */
export function holdPlainPage(page: number) {
  return plain.hold(plainKey(page));
}

/**
 * Whether page `page`'s font is at hand without the network: registered already, or kept in Cache Storage. A page
 * of the installed mushaf draws its embedded line images unless it is; reading online keeps its fonts there.
 */
export async function plainFontKept(page: number) {
  if (cachedPlainPage(page)) return true;
  const cache = await open();
  return Boolean(await cache?.match(fontUrl(page)).catch(() => undefined));
}
