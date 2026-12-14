import { normalizeArabic } from "@/lib/quran";
import type { Ayah } from "./types";

export interface SearchEntry extends Ayah {
  normalized: string;
}

const ayahReference = /^(\d{1,3})\s*:\s*(\d{1,3})$/;

function asciiDigits(text: string) {
  return text.replace(/[٠-٩۰-۹]/g, (digit) => String(digit.charCodeAt(0) & 15));
}

// Page shortcuts and Latin names work without fetching ayah results.
export function parseSearchQuery(query: string) {
  const text = asciiDigits(query.trim());
  const number = Number(text);
  const page = /^\d{1,4}$/.test(text) && number >= 1 && number <= 604 ? number : undefined;
  const needsText = !page && (/\p{Script=Arabic}/u.test(text) || ayahReference.test(text));
  return { text, page, needsText };
}

// Use the same rules for an installed mushaf and for a search on the server.
export function searchAyahs(index: SearchEntry[], query: string, offset: number) {
  const term = asciiDigits(normalizeArabic(query));
  if (!term) return { ayahs: [], total: 0 };
  const ref = ayahReference.exec(term);
  const matches = ref
    ? index.filter((row) => row.surah === Number(ref[1]) && row.ayah === Number(ref[2]))
    : index.filter((row) => row.normalized.includes(term));
  return {
    ayahs: matches.slice(offset, offset + 200).map(({ normalized: _, ...ayah }) => ayah),
    total: matches.length,
  };
}
