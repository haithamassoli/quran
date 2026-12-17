/**
 * Reads the reader's data from /api/mushaf, or from the installed mushaf (offline.tsx) for the search index and
 * searches. The search itself is a split point (features.ts): it normalizes with the Kotlin core, which nothing on
 * the reader's first load needs, so it loads only for a search over an installed mushaf.
 */
import { loadSearchAyahs } from "./features";
import type { SearchEntry } from "./search";

export const offlineCache = "aywabayan-reader-v1";
let index: SearchEntry[] | undefined;
export function clearIndex() {
  index = undefined;
}

export async function readData<T>(path: string, signal?: AbortSignal): Promise<T> {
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
  const response = await fetch(`/api/mushaf/${path}`, { signal });
  if (!response.ok) throw new Error(String(response.status));
  return response.json();
}
