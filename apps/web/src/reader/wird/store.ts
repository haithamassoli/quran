import { useMemo, useSyncExternalStore } from "react";
import { emptyWird, readWird, type WirdBook, wirdOutlookOf } from "@/lib/quran";
import { useToday } from "../days";
import { recordStore, useKept } from "../record";
import type { Agenda, Command, KhatmaView, On, Outlook, PlanCommand, WirdRecord } from "./model";
import { subscribeWird, wirdKey } from "./present";

/** The record of «وردي» in the browser, kept as the record of memorization is (record.ts). */
const store = recordStore(wirdKey, readWird, emptyWird);
export const keepUnreadableWird = store.keepUnreadable;
export const sendWird: (...commands: Command[]) => boolean = store.send;
/** The book as it is now, for what happens outside a render. */
export const wirdBook = store.latest;

export const onDay = (book: WirdBook, day: number, today: number): On =>
  JSON.parse(book.on(day, today));
/** All the wirds of [day], and those that wait for another. */
export const agendaOf = (book: WirdBook, day: number, today: number): Agenda =>
  JSON.parse(book.agenda(day, today));
const khatmaOn = (book: WirdBook, today: number): KhatmaView | null =>
  JSON.parse(book.khatma(today) ?? "null");

/** What [command] would come to, from the record it would make. */
export const outlookOf = (book: WirdBook, command: PlanCommand, today: number): Outlook | null =>
  JSON.parse(wirdOutlookOf(book, JSON.stringify(command), today) ?? "null");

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

/**
 * How today stands, and nothing else: what stays on the screen while the reader reads is worked out again at each write
 * of the count, and [useWird] goes through all the years of the record for it.
 */
export function useWirdToday(): On {
  const local = useToday();
  const book = useSyncExternalStore(subscribeWird, wirdBook, emptyWird);
  return useMemo(() => {
    const today = book.today(local);
    return onDay(book, today, today);
  }, [book, local]);
}
