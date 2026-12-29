/**
 * Keeps the reminders of this browser going (docs/features/reminders.md). A site cannot wake itself, so the plan has two
 * halves: what each reminder says stays here, in a cache that public/sw.js reads, and the server gets the times alone,
 * to push at each of them. Both are made anew when the reader comes back, or changes what they are about.
 */

import { server } from "@/account/present";
import type { ReminderBook } from "@/lib/quran/reminders";
import { currentServiceWorker } from "@/lib/service-worker";
import { dayNumber } from "../days";
import { hifzBook, subscribeHifz } from "../hifz/store";
import { createStore } from "../store";
import { subscribeWird } from "../wird/present";
import { wirdBook } from "../wird/store";
import { followLocation } from "./location";
import { type Event, isOn, type Known, type Settings } from "./model";
import { access, subscribeAccess } from "./permission";
import { pushKey, pushSupported, sentKey } from "./present";
import { loadBook, readReminders, subscribeReminders, translator } from "./store";
import { wirdAlerts } from "./words";

/** The cache and the names in it are those of public/sw.js. */
const cacheName = "aywabayan-reminders-v1";
const planPath = "/reminders/plan";
const clockPath = "/reminders/clock";

const dayMillis = 24 * 60 * 60 * 1000;
/** As far as iOS plans, and past the month that the page promises. */
const daysAhead = 40;
/** As many as the server takes but one, the notice that they ended: 32 adhkar a day and all the rest fit. */
const most = 2499;
/** Several taps in a row are one plan. */
const quiet = 1500;

/** Whether the server has the times. What failed is tried again when the connection or the reader is back. */
export const delivery = createStore<"idle" | "failed" | "refused">("idle");
/** The browser has pushes but takes none, as Brave does until its reader allows Google's service. */
class Refused extends Error {}

/** What the server has of this browser. */
interface Sent {
  endpoint?: string;
  day?: number;
  times?: number[];
}
const readSent = (): Sent | undefined =>
  JSON.parse(localStorage.getItem(sentKey) ?? "null") ?? undefined;

/** Answers with the time of the server. */
async function tell(endpoint: string, times: number[]): Promise<number> {
  const response = await fetch(`${server?.cloud}/api/mutation`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ path: "push:plan", format: "json", args: { endpoint, times } }),
    // The reader may be leaving: a wird is finished, and the page closed.
    keepalive: true,
  });
  const { status, value } = response.ok ? await response.json() : {};
  if (status !== "success") throw new Error("Not planned");
  return value;
}

const bytes = (text: string) =>
  Uint8Array.from(atob(text.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0));

async function subscribe(): Promise<PushSubscription> {
  const key = bytes(pushKey ?? "");
  const registration = await navigator.serviceWorker.getRegistration();
  const had = await registration?.pushManager.getSubscription();
  if (had) {
    const its = new Uint8Array(had.options.applicationServerKey ?? new ArrayBuffer(0));
    if (its.length === key.length && its.every((byte, i) => byte === key[i])) return had;
    // Of an older key, which the server cannot sign for any more.
    await had.unsubscribe();
  }
  // A worker of before the reminders would show nothing.
  await currentServiceWorker(AbortSignal.timeout(60_000));
  const { pushManager } = await navigator.serviceWorker.ready;
  try {
    return await pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: key });
  } catch (error) {
    throw navigator.onLine ? new Refused("No subscription", { cause: error }) : error;
  }
}

/** The settings with what the records say of the coming days, which the planner cannot read. */
function knowing(settings: Settings, t: Awaited<ReturnType<typeof translator>>): Settings & Known {
  const today = dayNumber();
  const wirds = wirdBook();
  const portion = JSON.parse(hifzBook().reminds());
  return {
    ...settings,
    portionDays: portion.days,
    portionDoneDay: portion.doneDay,
    wirdDays: settings.wird ? wirdAlerts(JSON.parse(wirds.asks(today, daysAhead)), t) : [],
    quietUntil: wirds.quietUntil(today) ?? null,
  };
}

/** Every reminder to come, and after the last of them a word that there are no more until the reader is back. */
async function planned(book: ReminderBook, settings: Settings) {
  const t = await translator();
  const now = Date.now();
  const known = JSON.stringify(knowing(settings, t));
  const events: Event[] = JSON.parse(book.events(known, now, daysAhead, most));
  const plan = events.map(({ atMillis, title, body, kind }) => ({
    at: atMillis,
    title,
    body,
    kind,
  }));
  const last = plan.at(-1)?.at ?? 0;
  // A khatma that ends sooner than the plan has nothing more to remind of.
  const cut = plan.length === most || last > now + (daysAhead - 8) * dayMillis;
  if (cut)
    plan.push({
      at: last + 5 * 60_000,
      title: t("Reminders.text.ended"),
      body: t("Reminders.text.endedBody"),
      kind: "dhikr",
    });
  return { plan: { events: plan, stale: t("Reminders.text.stale") }, cut };
}

async function stop() {
  const sent = readSent();
  if (!sent) return;
  await caches.delete(cacheName);
  const registration = await navigator.serviceWorker.getRegistration();
  // Unsubscribed first: a server that cannot be told now learns of it from the push service at the next time.
  await (await registration?.pushManager.getSubscription())?.unsubscribe();
  localStorage.removeItem(sentKey);
  if (sent.endpoint) await tell(sent.endpoint, []).catch(() => {});
}

/** Whether this page has told the server. One that gave the browser up says so to nobody: each visit tells it again. */
let told = false;

async function make() {
  const book = await loadBook();
  const settings = readReminders(book);
  if (!isOn(settings)) return stop();
  if (Notification.permission !== "granted") return;
  const { plan, cut } = await planned(book, settings);
  // First, so that no push finds the plan of before.
  const cache = await caches.open(cacheName);
  await cache.put(planPath, new Response(JSON.stringify(plan)));
  const { endpoint } = await subscribe();
  const times = [...new Set(plan.events.map(({ at }) => at))];
  const day = dayNumber();
  const sent = readSent();
  const left = sent?.times?.filter((at) => at > Date.now());
  // Within the day the plan loses the times that passed, and a full one gets as many at its end, which can wait.
  const known = cut ? left?.slice(0, -1) : left;
  const same =
    told &&
    sent?.endpoint === endpoint &&
    sent.day === day &&
    known &&
    known.length > 0 === times.length > 0 &&
    (cut || known.length === times.length) &&
    known.every((at, i) => at === times[i]);
  if (same) return;
  if (sent?.endpoint && sent.endpoint !== endpoint) await tell(sent.endpoint, []).catch(() => {});
  // Not known to be there until the server says so.
  localStorage.setItem(sentKey, JSON.stringify({ endpoint }));
  const asked = Date.now();
  const clock = await tell(endpoint, times);
  await cache.put(clockPath, new Response(JSON.stringify(clock - (asked + Date.now()) / 2)));
  localStorage.setItem(sentKey, JSON.stringify({ endpoint, day, times }));
  told = true;
}

/** Makes the plan anew, one tab at a time. */
export async function renew() {
  if (!pushSupported()) return;
  try {
    await (navigator.locks ? navigator.locks.request("aywabayan.reminders", make) : make());
    if (delivery.snapshot() !== "idle") delivery.update("idle");
  } catch (error) {
    console.error("The reminders could not be planned", error);
    delivery.update(error instanceof Refused ? "refused" : "failed");
  }
}

let kept = false;
/** Renews the plan now, and from here on whenever what it is made of changes. */
export function keepReminders() {
  if (kept || !pushSupported()) return;
  kept = true;
  let timer = 0;
  let day = dayNumber();
  const run = () => {
    clearTimeout(timer);
    timer = 0;
    day = dayNumber();
    void renew();
  };
  const soon = () => {
    clearTimeout(timer);
    timer = window.setTimeout(run, quiet);
  };
  for (const subscribe of [subscribeReminders, subscribeWird, subscribeHifz]) subscribe(soon);
  let allowed = access() === "granted";
  subscribeAccess(() => {
    const before = allowed;
    allowed = access() === "granted";
    if (allowed && !before) run();
  });
  window.addEventListener("online", () => delivery.snapshot() !== "idle" && run());
  document.addEventListener("visibilitychange", () => {
    // Nothing may run any more once the reader has left.
    if (document.hidden) {
      if (timer) run();
    } else if (day !== dayNumber() || delivery.snapshot() !== "idle") run();
  });
  run();
  loadBook().then(followLocation, () => {});
}
