/**
 * Reads the reader's data from /api/mushaf, or from the installed mushaf (offline.tsx) for the search index and
 * searches. The search itself is a split point (features.ts): it normalizes with the Kotlin core, which nothing on
 * the reader's first load needs, so it loads only for a search over an installed mushaf.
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
 * page's path stays behind, empty, so that the script does not ask for a page the reader already has. Besides the
 * catalog and pages, the script asks for a part of the tajweed index (`tajweed/N`) and the first page's font (`font/N`), which
 * qcf.ts takes over.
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

/** [priority] `low` for a page warmed ahead of the reader (pages.tsx `prefetchPage`). */
export async function readData<T>(
  path: string,
  signal?: AbortSignal,
  priority: RequestPriority = "auto",
): Promise<T> {
  if ((path === "lookup" || path.startsWith("search?")) && "caches" in window) {
    if (!index) {
      const saved = await caches
        .match("/api/mushaf/lookup", { cacheName: offlineCache })
        .catch(() => null);
      if (saved) index = await saved.json();
    }
    if (index) {
      if (path === "lookup") return index as T;
      const params = new URLSearchParams(path.slice(7));
      const searchAyahs = await loadSearchAyahs();
      return searchAyahs(index, params.get("q") ?? "", Number(params.get("offset") ?? 0)) as T;
    }
  }
  const url = `/api/mushaf/${path}`;
  const early = takeEarly(path);
  const response = await (early
    ? early.catch(() => fetch(url, { signal, priority }))
    : fetch(url, { signal, priority }));
  if (!response.ok) throw new Error(String(response.status));
  return response.json();
}
