import { loadBook } from "../study/books";
import { segmented } from "../study/segments";
import { present } from "../study/text";
import { placeAnnotations } from "./selection";
import type { Annotation } from "./store";

/**
 * Whether an annotation is still found in its tafsir's text (`found`), is not any more (`changed`: «تغيّر النص»), or
 * cannot be told because the text is not here (`unknown`: a downloaded book deleted since, a page that did not load).
 * The collection asks for the rows it shows only, as they scroll into view; an answer is kept until the annotation
 * changes.
 */
export type Status = "found" | "changed" | "unknown";

const statuses = new Map<string, Status>();
const books = new Map<string, Promise<Record<number, string>>>();

const statusKey = (row: Annotation) => `${row.id}:${row.updatedAt}`;

export function knownStatus(row: Annotation) {
  return statuses.get(statusKey(row));
}

export async function annotationStatus(row: Annotation): Promise<Status> {
  const known = knownStatus(row);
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
    status = raw && placeAnnotations(segmented(raw), [row]).length ? "found" : "changed";
  } catch {
    status = "unknown";
  }
  if (status !== "unknown") statuses.set(statusKey(row), status);
  return status;
}
