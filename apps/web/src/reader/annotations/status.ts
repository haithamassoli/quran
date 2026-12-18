import { loadBook } from "../study/books";
import { segmented } from "../study/segments";
import { present } from "../study/text";
import { placeAnnotations } from "./selection";
import type { Annotation } from "./store";

/**
 * Whether an annotation is still drawn in its tafsir's text (`found`), is not any more (`changed`: «تغيّر النص»), or
 * cannot be told because the text is not here (`unknown`: a downloaded book deleted since, a page that did not load).
 * It is placed with the other annotations of its entry, as the reader places them (selection.ts `placeAnnotations`):
 * one the reader does not draw because an older one overlaps it is `changed` too, so the collection can delete it.
 * The collection asks for the rows it shows only, as they scroll into view; an answer is kept until an annotation of
 * the entry changes.
 */
export type Status = "found" | "changed" | "unknown";

const statuses = new Map<string, Status>();
const books = new Map<string, Promise<Record<number, string>>>();

/** [row] among the annotations of its [entry], as they are now. */
const statusKey = (row: Annotation, entry: readonly Annotation[]) =>
  `${row.book}:${row.id}:${entry.map((item) => `${item.id}@${item.updatedAt}`).join()}`;

export function knownStatus(row: Annotation, entry: readonly Annotation[]) {
  return statuses.get(statusKey(row, entry));
}

export async function annotationStatus(
  row: Annotation,
  entry: readonly Annotation[],
): Promise<Status> {
  const key = statusKey(row, entry);
  const known = statuses.get(key);
  if (known) return known;
  const where = `${row.book}:${row.page}:${row.key}`;
  let text = books.get(where);
  if (!text) {
    const ayah = { surah: Math.floor(row.key / 1000), ayah: row.key % 1000, key: row.key };
    text = loadBook(row.book, { page: row.page, ayahs: [ayah] });
    books.set(where, text);
    // A failed read is asked again next time: the network or the download may be back.
    text.catch(() => books.delete(where));
  }
  let status: Status;
  try {
    const raw = present((await text)[row.key]);
    const drawn =
      raw && placeAnnotations(segmented(raw), entry).some((item) => item.annotation.id === row.id);
    status = drawn ? "found" : "changed";
  } catch {
    status = "unknown";
  }
  if (status !== "unknown") statuses.set(key, status);
  return status;
}
