import { readData } from "../data";
import type { Ayah } from "../types";
import { readInstalled } from "./downloads";

/** One tafsir's passages on a page, by ayah key. */
export type BookText = Record<number, string>;

/** Whether [book] is one of the pack's; the numbers above theirs are those of the downloaded ones. So in boot.tsx. */
export const bundled = (book: number) => book <= 6;

/**
 * A tafsir's text for a page: a bundled book from the reader's data, a downloaded one from this device, which fails
 * when it is not installed.
 */
export function loadBook(
  id: number,
  page: { page: number; ayahs: Pick<Ayah, "surah" | "ayah" | "key">[] },
  signal?: AbortSignal,
) {
  return bundled(id)
    ? readData<BookText>(`tafsir/${id}/${page.page}`, signal)
    : readInstalled(id, page);
}
