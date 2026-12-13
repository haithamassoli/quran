import { normalizeArabic } from "@/lib/quran";
import type { Ayah } from "./types";

export interface SearchEntry extends Ayah {
  normalized: string;
}

// Use the same rules for an installed mushaf and for a search on the server.
export function searchAyahs(index: SearchEntry[], query: string, offset: number) {
  const term = normalizeArabic(query).replace(/[٠-٩۰-۹]/g, (d) => String(d.charCodeAt(0) & 15));
  if (!term) return { ayahs: [], total: 0 };
  const ref = /^(\d{1,3})\s*:\s*(\d{1,3})$/.exec(term);
  const matches = ref
    ? index.filter((row) => row.surah === Number(ref[1]) && row.ayah === Number(ref[2]))
    : index.filter((row) => row.normalized.includes(term));
  return {
    ayahs: matches.slice(offset, offset + 200).map(({ normalized: _, ...ayah }) => ayah),
    total: matches.length,
  };
}
