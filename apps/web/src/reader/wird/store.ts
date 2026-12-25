import { useTranslations } from "next-intl";
import { useMemo, useSyncExternalStore } from "react";
import { emptyWird, readWird, type WirdBook } from "@/lib/quran";
import { currentTab } from "../backup/tabs";
import { dayNumber, useToday } from "../days";
import { notify } from "../notice";
import type { Command, KhatmaView, On, WirdRecord } from "./model";
import { subscribeWird, wirdKey } from "./present";

/**
 * The record of «وردي» in the browser, as hifz/store.ts keeps the record of memorization: a key of its own, the text
 * re-read before each change so that two tabs add up, and a text no version could read copied aside before anything
 * is written in its place.
 */
export const unreadableKey = `${wirdKey}.unreadable`;

/** The book in hand and the text it was read from: another text in the store means another tab wrote since. */
let held: { book: WirdBook; text: string | null } | undefined;

function latest(): WirdBook {
  let text: string | null;
  try {
    text = localStorage.getItem(wirdKey);
  } catch {
    // Storage disabled: the record lasts as long as the page.
    held ??= { book: emptyWird(), text: null };
    return held.book;
  }
  if (held && held.text === text) return held.book;
  held = { book: (text === null ? null : readWird(text)) ?? emptyWird(), text };
  return held.book;
}

/** Never over a text no version could read: a later one may. */
export function keepUnreadableWird() {
  const text = localStorage.getItem(wirdKey);
  if (text === null || readWird(text)) return;
  const taken = localStorage.getItem(unreadableKey);
  if (taken === text) return;
  localStorage.setItem(taken === null ? unreadableKey : `${unreadableKey}.${Date.now()}`, text);
}

/** Applies [commands] to the record as it is stored now, whoever wrote it last. False when it could not be kept. */
export function sendWird(...commands: Command[]) {
  const today = dayNumber();
  let saved = true;
  let book = latest();
  for (const command of commands) book = book.after(JSON.stringify(command), today);
  try {
    if (!currentTab()) return false;
    keepUnreadableWird();
    const text = book.stored();
    localStorage.setItem(wirdKey, text);
    held = { book, text };
  } catch {
    // The page goes on with it; the stored one stays as it was.
    held = { book, text: held?.text ?? null };
    saved = false;
  }
  window.dispatchEvent(new Event(wirdKey));
  return saved;
}

/** The book as it is now, for what happens outside a render. */
export const wirdBook = latest;

/** [sendWird], telling the reader when it could not be kept. */
export function useSendWird() {
  const t = useTranslations("Navigation");
  return (...commands: Command[]) => {
    const saved = sendWird(...commands);
    if (!saved) notify(t("storageError"));
    return saved;
  };
}

/** Today as the record has it: a day lived twice on a trip is the later one. */
export const todayOf = (book: WirdBook, local = dayNumber()) => book.today(local);

export const onDay = (book: WirdBook, day: number, today: number): On =>
  JSON.parse(book.on(day, today));

/** [book] as the screens use it, worked out once for each change of the record or of the day. */
export function useWird() {
  const send = useSendWird();
  const local = useToday();
  const book = useSyncExternalStore(subscribeWird, latest, emptyWird);
  const shown = useMemo(() => {
    const today = book.today(local);
    const record = JSON.parse(book.record()) as WirdRecord;
    const khatma = book.khatma(today);
    return {
      today,
      record,
      on: onDay(book, today, today),
      khatma: khatma ? (JSON.parse(khatma) as KhatmaView) : null,
    };
  }, [book, local]);
  return { book, send, ...shown };
}
export type Wird = ReturnType<typeof useWird>;
