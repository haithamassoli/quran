import { createTranslator } from "next-intl";
import { loadMessages } from "@/i18n/full";
import { ReminderBook } from "@/lib/quran/reminders";
import { keptText } from "../kept-text";
import { subscribeTo } from "../stored";
import { isOn, type Settings } from "./model";
import { remindersKey, sentKey } from "./present";
import { reminderText } from "./words";

export const translator = async () =>
  createTranslator({ locale: "ar", messages: await loadMessages() });

let coming: Promise<ReminderBook> | undefined;
/** The planner of shared/core, with the cities, which come from the server the first time and from here offline. */
export function loadBook(): Promise<ReminderBook> {
  coming ??= Promise.all([keptText("/api/prayer-cities", (text) => text), translator()]).then(
    ([cities, t]) => new ReminderBook(cities, reminderText(t)),
  );
  // The next one to ask tries again.
  coming.catch(() => {
    coming = undefined;
  });
  return coming;
}

/** Only where the browser keeps nothing: the choices last as long as the page. */
let unkept = "";

/** The settings as text, which stays the same until they change. */
export function storedReminders(): string {
  try {
    return localStorage.getItem(remindersKey) ?? unkept;
  } catch {
    return unkept;
  }
}
export const subscribeReminders = subscribeTo(remindersKey);

export const readReminders = (book: ReminderBook, text = storedReminders()): Settings =>
  JSON.parse(book.read(text));

/**
 * Applies [changes] to the settings as they are stored now, whichever tab wrote them last. False when the browser could
 * not keep them.
 */
export function saveReminders(book: ReminderBook, changes: Partial<Settings>): boolean {
  const next = { ...readReminders(book), ...changes };
  unkept = JSON.stringify(next);
  let saved = true;
  try {
    localStorage.setItem(remindersKey, unkept);
    // From now on every visit looks after them (reader.tsx). Turned off, the plan takes it away once it is undone.
    if (isOn(next) && localStorage.getItem(sentKey) === null) localStorage.setItem(sentKey, "{}");
  } catch {
    saved = false;
  }
  window.dispatchEvent(new Event(remindersKey));
  return saved;
}
