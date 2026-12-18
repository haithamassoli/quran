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
 * the entry changes, or a downloaded book is added or deleted.
 */
export type Status = "found" | "changed" | "unknown";

const statuses = new Map<string, Status>();

/*
 * The texts read, a few at a time: a bundled book's response is a whole page (الطبري's page 36 is 235,000 characters),
 * so the rows of one page share it, and the least recently used goes when a ninth is read. A downloaded book is read
 * for the one ayah.
 */
const texts = new Map<string, Promise<Record<number, string>>>();
const TEXTS = 8;

const bundled = (book: number) => book <= 6;

function textOf(row: Annotation) {
  const where = bundled(row.book)
    ? `${row.book}:${row.page}`
    : `${row.book}:${row.page}:${row.key}`;
  let text = texts.get(where);
  if (text) texts.delete(where);
  else {
    const ayah = { surah: Math.floor(row.key / 1000), ayah: row.key % 1000, key: row.key };
    text = loadBook(row.book, { page: row.page, ayahs: [ayah] });
    // A failed read is asked again next time: the network or the download may be back.
    text.catch(() => {
      if (texts.get(where) === text) texts.delete(where);
    });
  }
  texts.set(where, text);
  for (const oldest of texts.keys()) {
    if (texts.size <= TEXTS) break;
    texts.delete(oldest);
  }
  return text;
}

// A downloaded book deleted or added again (study/manager.tsx): what was read of the downloaded books is read again.
if (typeof window !== "undefined")
  window.addEventListener("tafsir-change", () => {
    for (const map of [texts, statuses] as Map<string, unknown>[])
      for (const key of map.keys()) if (!bundled(Number(key.split(":")[0]))) map.delete(key);
  });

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
  let status: Status;
  try {
    const raw = present((await textOf(row))[row.key]);
    const drawn =
      raw && placeAnnotations(segmented(raw), entry).some((item) => item.annotation.id === row.id);
    status = drawn ? "found" : "changed";
  } catch {
    status = "unknown";
  }
  if (status !== "unknown") statuses.set(key, status);
  return status;
}
