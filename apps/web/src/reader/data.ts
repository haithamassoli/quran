import type { SearchEntry } from "./search";
import { searchAyahs } from "./search";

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
      return searchAyahs(index, params.get("q") ?? "", Number(params.get("offset") ?? 0)) as T;
    }
  }
  const response = await fetch(`/api/mushaf/${path}`, { signal });
  if (!response.ok) throw new Error(String(response.status));
  return response.json();
}
