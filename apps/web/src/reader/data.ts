/**
 * Reads the reader's data from /api/mushaf, or from the installed mushaf (offline.tsx) for the search index, searches
 * and texts, which public/sw.js leaves to this file. The search itself is a split point (features.ts): it normalizes
 * with the Kotlin core, which nothing on the reader's first load needs, so it loads only for a search over an installed
 * mushaf.
 */
import { loadSearchAyahs } from "./features";
import type { SearchEntry } from "./search";

declare global {
  interface Window {
    /** The requests boot.tsx started before the reader's code ran, by path. */
    __readerBoot?: Record<string, Promise<Response> | undefined>;
  }
}

/**
 * The response boot.tsx already asked for, once: a body can be read only once, and a later read must be fresh. A
 * page's path stays behind, empty, so that the script does not ask for a page the reader already has. Besides what
 * [readData] reads, the script asks for the first page's part of the tajweed index (`tajweed/N`) and its font
 * (`font/N`), which qcf.ts takes over; `lines/N` is the font's answer once more, or a rejection when it was late
 * and the script asked for the page's line images as well (pages.tsx).
 */
export function takeEarly(path: string) {
  const boot = typeof window === "undefined" ? undefined : window.__readerBoot;
  if (!boot) return undefined;
  const early = boot[path];
  if (path === "catalog" || path.startsWith("page/")) boot[path] = undefined;
  else delete boot[path];
  return early;
}

// boot.tsx and public/sw.js name it too.
export const offlineCache = "aywabayan-reader-v1";
let index: SearchEntry[] | undefined;
export function clearIndex() {
  index = undefined;
}

/** What the installed mushaf has at [path]; nothing without one. */
async function installed(path: string) {
  if (!("caches" in window)) return undefined;
  return caches.match(`/api/mushaf/${path}`, { cacheName: offlineCache }).catch(() => undefined);
}

/** The index of the installed mushaf, kept once it was read. */
async function installedIndex() {
  const saved = index ? undefined : await installed("lookup");
  if (saved) index = await saved.json();
  return index;
}

async function get<T>(path: string, signal?: AbortSignal, priority?: RequestPriority): Promise<T> {
  const url = `/api/mushaf/${path}`;
  const early = takeEarly(path);
  const response = await (early
    ? early.catch(() => fetch(url, { signal, priority }))
    : fetch(url, { signal, priority }));
  if (!response.ok) throw new Error(String(response.status));
  return response.json();
}

// The texts of the whole mushaf (`texts/…`): several features need the same one, and to read every ayah takes a phone a
// moment. And the similar passages of a page (`similar/…`), which the sheet of an ayah asks for before they are opened.
// Each is asked for once a visit.
const texts = new Map<string, Promise<unknown>>();

/**
 * [priority] `low` for a page warmed ahead of the reader (pages.tsx `prefetchPage`). The [signal] of who asks for
 * `texts/…` or `similar/…` ends nothing: others may wait for the same answer.
 */
export async function readData<T>(
  path: string,
  signal?: AbortSignal,
  priority: RequestPriority = "auto",
): Promise<T> {
  const search = path.startsWith("search?");
  if (search || path === "lookup" || path === "texts/ayahs") {
    const index = await installedIndex();
    if (index && !search) return index as T;
    if (index) {
      const params = new URLSearchParams(path.slice(7));
      const searchAyahs = await loadSearchAyahs();
      return searchAyahs(index, params.get("q") ?? "", Number(params.get("offset") ?? 0)) as T;
    }
  }
  if (!/^(?:texts|similar)\//.test(path)) return get(path, signal, priority);
  let answer = texts.get(path);
  if (!answer) {
    answer = installed(path).then((saved) => (saved ? saved.json() : get(path)));
    texts.set(path, answer);
    answer.catch(() => texts.delete(path));
  }
  return answer as Promise<T>;
}
