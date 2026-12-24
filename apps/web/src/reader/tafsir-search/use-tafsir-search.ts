import { useEffect, useRef, useState } from "react";
import { type Found, nothingYet, searchTafsirs } from "./session";

/** Two letters of Arabic at least: a number, a reference or a Latin name asks nothing of a tafsir. */
function asksTafsirs(text: string) {
  return (text.match(/(?=\p{L})\p{Script=Arabic}/gu)?.length ?? 0) > 1;
}

/**
 * The search in the tafsirs for [text], in the six books and the [installed] ones (undefined while they are looked
 * up), or in the chosen [books]. While a narrower search is read the last results stay; `status` says so.
 */
export function useTafsirSearch({
  text,
  installed,
  books,
  surah,
  widened,
}: {
  text: string;
  installed: number[] | undefined;
  books: number[];
  surah: number;
  widened: boolean;
}) {
  const enabled = asksTafsirs(text);
  const [found, setFound] = useState<Found>(nothingYet);
  const [attempt, setAttempt] = useState(0);
  const more = useRef<() => void>(undefined);
  // Lists that say the same are the same search.
  const chosen = books.join(",");
  const here = installed?.join(",");
  // biome-ignore lint/correctness/useExhaustiveDependencies: [attempt] asks the same question again.
  useEffect(() => {
    if (!enabled || here === undefined) return;
    const ids = (list: string) => (list ? list.split(",").map(Number) : []);
    const controller = new AbortController();
    const timer = setTimeout(() => {
      setFound((last) => ({ ...last, status: "loading" }));
      more.current = searchTafsirs(
        { text, books: chosen ? ids(chosen) : undefined, surah, widened },
        ids(here),
        // A search that could not ask for the subjects leaves the ones known.
        (next) => setFound((last) => ({ ...next, topics: next.topics ?? last.topics })),
        controller.signal,
      );
    }, 150);
    return () => {
      clearTimeout(timer);
      controller.abort();
      more.current = undefined;
    };
  }, [enabled, text, here, chosen, surah, widened, attempt]);
  return {
    enabled,
    found,
    readMore: () => more.current?.(),
    retry: () => setAttempt((value) => value + 1),
  };
}
