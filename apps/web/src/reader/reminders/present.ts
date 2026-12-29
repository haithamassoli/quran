import { server } from "@/account/present";

/**
 * What the reader knows of the reminders before any of their code loads (features.ts `loadReminders`): whether this
 * site can send them, whether the reader has any here, and whether the page was opened by one.
 */

/** The public key the site's server signs its pushes with; its private half is in packages/backend. */
export const pushKey = process.env.NEXT_PUBLIC_VAPID_PUBLIC_KEY || undefined;
/** Without a server to wake the browser there are no reminders, and Settings has no section for them. */
export const remindersOffered = server !== undefined && pushKey !== undefined;

/** Only the production build has a service worker, and a push needs one. */
export const pushSupported = () =>
  process.env.NODE_ENV === "production" &&
  "serviceWorker" in navigator &&
  "PushManager" in window &&
  "Notification" in window;

/** The settings, as the phones store theirs. */
export const remindersKey = "aywabayan.reminders";
/** What the server was told last (plan.ts). It is there while any reminder is on, and only then. */
export const sentKey = "aywabayan.reminders.sent";

export function hasReminders() {
  try {
    return remindersOffered && localStorage.getItem(sentKey) !== null;
  } catch {
    return false;
  }
}

/** Where a notification leads: public/sw.js writes these names into the address, or sends them to an open reader. */
const doors = ["wird", "hifz", "reminders"] as const;
export type Door = (typeof doors)[number];
export const isDoor = (name: unknown): name is Door => doors.some((door) => door === name);

let taken: Door | undefined;

/** Reads what a notification opened the page for, and takes it out of the address: a reload is an ordinary visit. */
export function takeDoor(): Door | undefined {
  const address = new URL(location.href);
  const name = address.searchParams.get("open");
  if (!isDoor(name)) return taken;
  address.searchParams.delete("open");
  history.replaceState(null, "", address.pathname + address.search + address.hash);
  taken = name;
  return taken;
}

/** The door was opened: opening the reader again in this tab is an ordinary visit. */
export function forgetDoor() {
  taken = undefined;
}
