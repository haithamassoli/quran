import { readData } from "../data";
import type { Ayah } from "../types";
import { readInstalled } from "./downloads";

/** One tafsir's passages on a page, by ayah key. */
export type BookText = Record<number, string>;

/**
 * A tafsir's text for a page: a bundled book from the reader's data, a downloaded one (above 6) from this device,
 * which fails when it is not installed.
 */
export function loadBook(
  id: number,
  page: { page: number; ayahs: Pick<Ayah, "surah" | "ayah" | "key">[] },
  signal?: AbortSignal,
) {
  return id > 6 ? readInstalled(id, page) : readData<BookText>(`tafsir/${id}/${page.page}`, signal);
}
