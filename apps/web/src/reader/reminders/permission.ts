/**
 * Whether this browser lets the reminders come, and whether any is waiting for it. Without the Kotlin core: the
 * directory of Settings says it before the section, which brings that code, opens.
 */
import { useSyncExternalStore } from "react";
import { subscribeTo } from "../stored";
import { isOn } from "./model";
import { pushSupported, remindersKey, remindersOffered } from "./present";

/** Whether the reminders can come: `install` where they only do for a site on the Home Screen. */
export type AccessState = NotificationPermission | "install" | "unsupported";

const changed = "aywabayan.reminders.access";

/** Safari on an iPhone or an iPad has pushes for a site on the Home Screen alone. An iPad says it is a Mac. */
const onApplePhone = () =>
  /iPhone|iPad|iPod/.test(navigator.userAgent) ||
  (navigator.userAgent.includes("Macintosh") && navigator.maxTouchPoints > 1);

export function access(): AccessState {
  if (pushSupported()) return Notification.permission;
  const installed = matchMedia("(display-mode: standalone)").matches;
  return onApplePhone() && !installed ? "install" : "unsupported";
}

/** Calls back when the permission may have changed: here, in the browser's own settings, or in another window. */
export function subscribeAccess(notify: () => void) {
  window.addEventListener(changed, notify);
  // The settings of the browser are another window.
  window.addEventListener("focus", notify);
  document.addEventListener("visibilitychange", notify);
  let status: PermissionStatus | undefined;
  let over = false;
  navigator.permissions?.query({ name: "notifications" }).then(
    (found) => {
      if (over) return;
      status = found;
      found.addEventListener("change", notify);
    },
    () => {},
  );
  return () => {
    over = true;
    window.removeEventListener(changed, notify);
    window.removeEventListener("focus", notify);
    document.removeEventListener("visibilitychange", notify);
    status?.removeEventListener("change", notify);
  };
}

export const useAccess = () =>
  useSyncExternalStore(subscribeAccess, access, () => "default" as const);

/** Asks for the permission, in the press that needs it. The plan follows once it is given (plan.ts). */
export async function askAccess() {
  const answer = await Notification.requestPermission();
  window.dispatchEvent(new Event(changed));
  return answer;
}

/** A reminder is on, and the browser holds it back until the reader allows it. */
function heldBack() {
  if (!remindersOffered) return false;
  try {
    const stored = localStorage.getItem(remindersKey);
    // As saved (store.ts), it has every field.
    if (stored === null || !isOn(JSON.parse(stored))) return false;
  } catch {
    return false;
  }
  const now = access();
  return now === "default" || now === "denied";
}

const subscribeReminders = subscribeTo(remindersKey);
function subscribeHeldBack(notify: () => void) {
  const stops = [subscribeReminders(notify), subscribeAccess(notify)];
  return () => {
    for (const stop of stops) stop();
  };
}

export const useHeldBack = () => useSyncExternalStore(subscribeHeldBack, heldBack, () => false);
