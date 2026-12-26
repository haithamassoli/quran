import type { SimilarBook } from "@/lib/quran";

/**
 * What the server has of the scholars' table (app/api/similar), on its own so that it can name the parts and tell which
 * ayahs have a card without the rest of the reader.
 */
export const similarParts = ["places", "table", "cards"] as const;
export type SimilarPart = (typeof similarParts)[number];
export const similarUrl = (part: SimilarPart) => `/api/similar/${part}`;

/** Whether the ayah at [index] in the whole Quran has a card. Without a text for the excerpts, none is made. */
export const hasCard = (book: SimilarBook, index: number) =>
  book.cards(index, null, () => null).length > 0;
