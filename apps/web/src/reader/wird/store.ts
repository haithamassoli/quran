import { useMemo, useSyncExternalStore } from "react";
import { emptyWird, readWird, type WirdBook } from "@/lib/quran";
import { useToday } from "../days";
import { recordStore, useKept } from "../record";
import type { Command, KhatmaView, On, WirdRecord } from "./model";
import { subscribeWird, wirdKey } from "./present";

/** The record of «وردي» in the browser, kept as the record of memorization is (record.ts). */
const store = recordStore(wirdKey, readWird, emptyWird);
export const keepUnreadableWird = store.keepUnreadable;
export const sendWird: (...commands: Command[]) => boolean = store.send;
/** The book as it is now, for what happens outside a render. */
export const wirdBook = store.latest;

export const onDay = (book: WirdBook, day: number, today: number): On =>
  JSON.parse(book.on(day, today));
export const khatmaOn = (book: WirdBook, today: number): KhatmaView | null =>
  JSON.parse(book.khatma(today) ?? "null");

/** A khatma for a reader who is not asked how: the whole mushaf in thirty days from [today]. */
export const newKhatma = (today: number): Command => ({
  type: "khatma",
  plan: { end: today + 29 },
  from: today,
  at: 1,
});

/** [book] as the screens use it, worked out once for each change of the record or of the day. */
export function useWird() {
  const send = useKept(sendWird);
  const local = useToday();
  const book = useSyncExternalStore(subscribeWird, wirdBook, emptyWird);
  const shown = useMemo(() => {
    // As the record has it: a day lived twice on a trip is the later one.
    const today = book.today(local);
    return {
      today,
      record: JSON.parse(book.record()) as WirdRecord,
      on: onDay(book, today, today),
      khatma: khatmaOn(book, today),
    };
  }, [book, local]);
  return { book, send, ...shown };
}
export type Wird = ReturnType<typeof useWird>;
