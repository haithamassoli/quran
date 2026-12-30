import { useTranslations } from "next-intl";
import { setAside } from "./aside";
import { currentTab } from "./backup/tabs";
import { dayNumber } from "./days";
import { notify } from "./notice";

/** A record in the hands of shared/core: a change gives another book and leaves this one as it was. */
interface Book<B> {
  after(command: string, today: number): B;
  stored(): string;
}

/**
 * The record of «حفظي» or of «وردي» in the browser, under a [key] of its own. The text is read again before each change,
 * so that two tabs add up, and a text no version could read is copied aside before anything is written in its place.
 * Until there is a record the reader has what [begin] makes of the [source], which may change meanwhile.
 */
export function recordStore<B extends Book<B>, Source = undefined>(
  key: string,
  read: (text: string) => B | null | undefined,
  begin: (from?: Source) => B,
  source?: () => Source | undefined,
) {
  /** The book in hand and the text it was read from: another text in the store means another tab wrote since. */
  let held: { book: B; text: string | null; from?: Source; begun?: boolean } | undefined;
  /**
   * The last text this tab read a book from or stored one as. Not [held]'s, which can be one that no version could read,
   * with a book beside it that could not be stored.
   */
  let readable: string | undefined;

  function latest(): B {
    let text: string | null;
    try {
      text = localStorage.getItem(key);
    } catch {
      // Storage disabled: the record lasts as long as the page.
      held ??= { book: begin(), text: null, begun: true };
      return held.book;
    }
    const from = source?.();
    // Only what a record would begin with follows its source: one that could not be stored is the reader's own.
    if (held && held.text === text && (text !== null || !held.begun || held.from === from))
      return held.book;
    const stored = text === null ? null : read(text);
    held = { book: stored ?? begin(from), text, from, begun: !stored };
    if (stored && text !== null) readable = text;
    return held.book;
  }

  /**
   * Never over a text no version could read: a later one may. Reading years of a record takes longer than the change
   * before which this is asked, so the very text that is known to be [readable] is not read again; any other is.
   */
  function keepUnreadable() {
    const text = localStorage.getItem(key);
    if (text !== null && text !== readable && !read(text)) setAside(key, "record");
  }

  return {
    latest,
    /** The record, once the reader has one: `undefined` while there is only what it would begin with. */
    kept() {
      const book = latest();
      return held?.begun ? undefined : book;
    },
    keepUnreadable,
    /** Applies [commands] to the record as it is stored now, whoever wrote it last. False when it could not be kept. */
    send(...commands: object[]) {
      const today = dayNumber();
      let saved = true;
      let book = latest();
      for (const command of commands) book = book.after(JSON.stringify(command), today);
      try {
        if (!currentTab()) return false;
        keepUnreadable();
        const text = book.stored();
        localStorage.setItem(key, text);
        held = { book, text };
        readable = text;
      } catch {
        // The page goes on with it; the stored one stays as it was.
        held = { book, text: held?.text ?? null };
        saved = false;
      }
      window.dispatchEvent(new Event(key));
      return saved;
    },
  };
}

/** [keep], telling the reader when it could not be kept. */
export function useKept<T extends unknown[]>(keep: (...what: T) => boolean) {
  const t = useTranslations("Navigation");
  return (...what: T) => {
    const saved = keep(...what);
    if (!saved) notify(t("storageError"));
    return saved;
  };
}
