import { useEffect, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { currentTab } from "../backup/tabs";
import type { Catalog } from "../types";
import { extraBooks } from "./catalog";
import { installedBooks } from "./tafsir-db";

/**
 * The chosen tafsirs, in the reader's order, stored as `{ books }`. An older version also stored `only: true` for
 * «نص القرآن», the Quran text without its tafsirs; the text mushaf has replaced it, so the reader opens such a
 * tafsir mode as the text mushaf once ([takeQuranOnly]) and the books chosen behind it stay chosen.
 */
const storageKey = "aywabayan.tafsir";

function restore(): number[] {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) ?? "null");
    if (Array.isArray(saved?.books) && saved.books.every(Number.isInteger)) {
      return [...new Set<number>(saved.books)];
    }
  } catch {
    // Browsers with storage disabled still support in-session selection.
  }
  return [1];
}

// Read once per visit, so that the answer stays the same however often the reader asks while it starts.
let quranOnly: boolean | undefined;

/**
 * Whether the tafsir mode was left showing the Quran text alone, the choice the text mushaf replaced: `true` once for
 * such a selection, which loses its `only` here, so that the reader opens the text mushaf in its place.
 */
export function takeQuranOnly() {
  if (quranOnly !== undefined) return quranOnly;
  quranOnly = false;
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) ?? "null");
    if (saved?.only === true) {
      quranOnly = true;
      if (!currentTab()) return quranOnly;
      localStorage.setItem(storageKey, JSON.stringify({ books: restore() }));
    }
  } catch {
    // Without storage there is no old choice to carry over.
  }
  return quranOnly;
}

/**
 * The name of any tafsir by its id, installed or not: a mark on a book the reader has since deleted still says which
 * one it was.
 */
export function useBookName(catalog: Catalog) {
  const t = useFirstTranslations("Study");
  return (book: number) => {
    if (book === 0) return t("irabAyah");
    if (book === -1) return t("nozool");
    const extra = extraBooks.find((item) => item.book === book);
    return extra ? t(extra.title) : (catalog.books.find((item) => item.book === book)?.name ?? "");
  };
}

/**
 * The tafsirs on this device and those chosen. `available` is in no order for a list to show: that order comes from the
 * Kotlin core, half of all the code a first visit loaded while this file asked for it. What lists the tafsirs sorts
 * them (shelves.ts `sortShelved`), in code that opens later.
 *
 * @param lent the one book a link asked to read by, shown in place of the reader's own until they choose.
 */
export function useTafsir(catalog: Catalog, lent?: number) {
  const t = useFirstTranslations("Study");
  const [selection, setSelection] = useState([1]);
  const [borrowed, borrow] = useState(lent);
  const [installed, setInstalled] = useState<number[]>([]);
  // Whether the downloaded books are known yet: until IndexedDB answers, `installed` is empty, which does not mean
  // that a book a mark asks for is gone. A later refresh (a download, a deletion) keeps the books known meanwhile.
  const [lookup, setLookup] = useState<"loading" | "loaded" | "failed">("loading");
  const [storageFailed, setStorageFailed] = useState(false);
  useEffect(() => {
    setSelection(restore());
    const refresh = () =>
      installedBooks().then(
        (books) => {
          setInstalled(books);
          setLookup("loaded");
        },
        () => {
          setStorageFailed(true);
          setLookup((current) => (current === "loading" ? "failed" : current));
        },
      );
    refresh();
    window.addEventListener("tafsir-change", refresh);
    return () => window.removeEventListener("tafsir-change", refresh);
  }, []);
  function choose(books: number[]) {
    borrow(undefined);
    setSelection(books);
    try {
      if (!currentTab()) return;
      localStorage.setItem(storageKey, JSON.stringify({ books }));
    } catch {
      setStorageFailed(true);
    }
  }
  const available: { book: number; name: string; author?: string }[] = [
    ...catalog.books,
    ...extraBooks
      .filter(({ book }) => installed.includes(book))
      .map(({ book, title }) => ({ book, name: t(title) })),
    { book: 0, name: t("irabAyah") },
    { book: -1, name: t("nozool") },
  ];
  const pick = (books: number[]) =>
    books.flatMap((id) => available.filter(({ book }) => book === id));
  // A borrowed book that is not on this device leaves the reader's own.
  const lentBooks = borrowed === undefined ? [] : pick([borrowed]);
  const selected = lentBooks.length ? lentBooks : pick(selection);
  const name = selected[0]?.name ?? t("picker");
  return {
    available,
    selected,
    choose,
    storageFailed,
    installed,
    lookup,
    title:
      selected.length > 1
        ? t("titleMore", { name, count: formatNumber(selected.length - 1) })
        : name,
  };
}

export type Tafsir = ReturnType<typeof useTafsir>;
