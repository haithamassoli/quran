import { normalizeArabic, queryPlace } from "@/lib/quran";
import type { Ayah } from "./types";

export interface SearchEntry extends Ayah {
  normalized: string;
}

function asciiDigits(text: string) {
  return text.replace(/[٠-٩۰-۹]/g, (digit) => String(digit.charCodeAt(0) & 15));
}

// A place, a page number and a Latin name work without fetching ayah results.
export function parseSearchQuery(query: string) {
  const text = asciiDigits(query.trim());
  const number = Number(text);
  const page = /^\d{1,4}$/.test(text) && number >= 1 && number <= 604 ? number : undefined;
  const place = queryPlace(query);
  const needsText = !page && !place && /\p{Script=Arabic}/u.test(text);
  return { text, page, place, needsText };
}

// Use the same rules for an installed mushaf and for a search on the server. A place named in full is no text to look
// for: of an ayah there is that one, as the reader's links ask for it (reader.tsx `locate`).
export function searchAyahs(index: SearchEntry[], query: string, offset: number) {
  const term = asciiDigits(normalizeArabic(query));
  if (!term) return { ayahs: [], total: 0 };
  const place = queryPlace(query);
  const matches = index.filter((row) =>
    place
      ? place.kind === "ayah" && row.surah === place.surah && row.ayah === place.ayah
      : row.normalized.includes(term),
  );
  return {
    ayahs: matches.slice(offset, offset + 200).map(({ normalized: _, ...ayah }) => ayah),
    total: matches.length,
  };
}
