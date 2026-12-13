import { useTranslations } from "next-intl";
import { useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";
import { extraBooks } from "./catalog";
import { installedBooks } from "./downloads";

const storageKey = "aywabayan.tafsir";
interface Selection {
  books: number[];
  only: boolean;
}

function restore(): Selection {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) ?? "null");
    if (Array.isArray(saved?.books) && saved.books.every(Number.isInteger)) {
      return { books: [...new Set<number>(saved.books)], only: saved.only === true };
    }
  } catch {
    // Browsers with storage disabled still support in-session selection.
  }
  return { books: [1], only: false };
}

export function useTafsir(catalog: Catalog) {
  const t = useTranslations("Study");
  const [selection, setSelection] = useState<Selection>({ books: [1], only: false });
  const [installed, setInstalled] = useState<number[]>([]);
  const [storageFailed, setStorageFailed] = useState(false);
  useEffect(() => {
    setSelection(restore());
    const refresh = () => installedBooks().then(setInstalled, () => setStorageFailed(true));
    refresh();
    window.addEventListener("tafsir-change", refresh);
    return () => window.removeEventListener("tafsir-change", refresh);
  }, []);
  function choose(books: number[], only: boolean) {
    setSelection({ books, only });
    try {
      localStorage.setItem(storageKey, JSON.stringify({ books, only }));
    } catch {
      setStorageFailed(true);
    }
  }
  const available = [
    ...catalog.books,
    ...extraBooks
      .filter(({ book }) => installed.includes(book))
      .map(({ book, title }) => ({ book, name: t(title) })),
    { book: 0, name: t("irabAyah") },
    { book: -1, name: t("nozool") },
  ];
  const selected = selection.books.flatMap((id) => available.filter(({ book }) => book === id));
  const name = selected[0]?.name ?? t("picker");
  return {
    available,
    selected,
    choose,
    storageFailed,
    installed,
    only: selection.only,
    title: selection.only
      ? t("quran")
      : selected.length > 1
        ? t("titleMore", { name, count: formatNumber(selected.length - 1) })
        : name,
  };
}

export type Tafsir = ReturnType<typeof useTafsir>;
