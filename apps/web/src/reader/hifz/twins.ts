import { useEffect, useMemo, useState } from "react";
import { keyOf, loadPlaces, type SimilarPlaces } from "../similar/table";
import type { Item } from "./model";
import { useMemorizedBook } from "./store";

/**
 * What a [lesson] that is being read resembles of what the reader memorized before it: the first ayah of it that does,
 * and every place like the lesson, by the web's numbers. Nothing until the table is here, or without it.
 */
export function useTwins(lesson: Item | undefined) {
  const book = useMemorizedBook();
  const [places, setPlaces] = useState<SimilarPlaces>();
  const asks = lesson !== undefined && book !== undefined;
  useEffect(() => {
    if (!asks) return;
    let current = true;
    loadPlaces().then(
      (places) => current && setPlaces(places),
      () => {},
    );
    return () => {
      current = false;
    };
  }, [asks]);
  const items = lesson && JSON.stringify([lesson]);
  return useMemo(() => {
    if (!items || !book || !places) return undefined;
    const twins = book.lessonTwins(places.book, items);
    const [ayah] = twins[0] ?? [];
    if (ayah === undefined) return undefined;
    const others = new Set(twins.flatMap(([, ...others]) => others));
    return { ayah: keyOf(ayah), others: Array.from(others, keyOf) };
  }, [items, book, places]);
}
