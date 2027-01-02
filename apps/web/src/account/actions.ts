/**
 * The account while the reader is open, a split point (features.ts): when to sync, and what signing in and out does.
 * Loaded for a reader who signed in, or opens the section of the account.
 *
 * The data is synced when the reader opens, when the page comes back into view or online, a while after a change, when
 * the page is hidden or closed with a change still to send, and when the reader asks. What fails is tried again by
 * itself, ever more rarely; the section says so, and nothing else does.
 */
import { annotationsKey, forgetAnnotations } from "@/reader/annotations/store";
import { stateKey } from "@/reader/aside";
import { currentTab, replaceData } from "@/reader/backup/tabs";
import { snapshot, undoKey } from "@/reader/backup/undo";
import { hifzKey } from "@/reader/hifz/present";
import { favoriteKeys } from "@/reader/listening/favorites";
import { savedKey, slotsKey } from "@/reader/navigation/library";
import { pageKey, pageTimeKey } from "@/reader/place";
import { practiceKey, readPractice } from "@/reader/practice/settings";
import { wirdKey } from "@/reader/wird/present";
import { accountKey, type Return, reopenKey } from "./present";
import {
  AccountError,
  closeSession,
  currentAccount,
  deleteAccount,
  joinAccount,
  keepAccount,
  openSession,
  subscribeAccount,
  troubleOf,
} from "./session";
import { Overtaken, owner, spaceNames, spaces } from "./spaces";
import { lastSync, noteSync, setStatus, status, syncedKey } from "./status";
import { exchange, sender, sendLast } from "./sync";

const second = 1000;
const minute = 60 * second;
/** A mark or a note reaches the other devices at once; the time read is written every half a minute. */
const soon = 4 * second;
const later = 3 * minute;
/** Turning to another tab and back is no reason to ask again. */
const rest = 15 * second;
const longest = 15 * minute;
const sentWithin = 2 * minute;

const changes: Record<string, number> = {
  [slotsKey]: soon,
  [savedKey]: soon,
  [annotationsKey]: soon,
  [hifzKey]: later,
  [wirdKey]: later,
  [practiceKey]: later,
  [pageKey]: later,
  [favoriteKeys.reciters]: later,
  [favoriteKeys.excerpts]: later,
};

let started = false;
/** Something was written here since the last run began. */
let changed = false;
let timer: ReturnType<typeof setTimeout> | undefined;
let due = Number.POSITIVE_INFINITY;
let failures = 0;
let last = 0;
let running: Promise<void> | undefined;

/**
 * The tab that synced last. A page that closes cannot wait for the lock of the sync, and two tabs that write the state
 * at once would each send a push of their own: so only the tab named here sends as it closes.
 */
const tabKey = "aywabayan.sync.tab";
const tab = crypto.randomUUID();
/**
 * Until the tab that was named before has sent, if it is closing just now, and what it stored is here. It sends nothing
 * once it took longer than [sentBy]; the rest is for a change in localStorage to reach the other tab, both ways.
 */
const named = 250;
const sentBy = 150;
/** The page is being closed or left. */
let leaving = false;

/** Runs after [delay] at the latest: a run asked for sooner is not put off by a change that can wait. */
function plan(delay: number, onlyWaiting = true) {
  const at = Date.now() + delay;
  if (at >= due) return;
  clearTimeout(timer);
  due = at;
  timer = setTimeout(() => {
    due = Number.POSITIVE_INFINITY;
    void sync({ onlyWaiting });
  }, delay);
}
function unplan() {
  clearTimeout(timer);
  due = Number.POSITIVE_INFINITY;
}

/** The reader who is signed in and whose data this is; the data of another account waits for their answer. */
function reader() {
  const account = currentAccount();
  if (!account?.token || !currentTab()) return undefined;
  const whose = owner();
  return whose === undefined || whose === account.user.id
    ? { user: account.user.id, session: account.token }
    : undefined;
}

/** One run at a time in this tab, and one tab at a time: a state read by two would be written by both. */
function sync(options: { onlyWaiting?: boolean; asked?: boolean } = {}): Promise<void> {
  running ??= run(options).finally(() => {
    running = undefined;
  });
  return running;
}

async function run({ onlyWaiting = false, asked = false }) {
  const who = reader();
  if (!who) return;
  // Only a newer version of the site can go on, and the reload that brings it starts over.
  if (status.snapshot().trouble === "outdated") return;
  unplan();
  if (!navigator.locks) return turn(who, onlyWaiting);
  await navigator.locks.request("aywabayan.sync", { ifAvailable: !asked }, async (lock) => {
    if (lock) return turn(who, onlyWaiting);
    // Another tab is at it, perhaps past what was written here.
    if (changed) plan(soon);
  });
}

async function turn({ user, session }: { user: string; session: string }, onlyWaiting: boolean) {
  const first = lastSync() === undefined;
  changed = false;
  last = Date.now();
  setStatus({ syncing: true });
  try {
    if (localStorage.getItem(tabKey) !== tab) {
      localStorage.setItem(tabKey, tab);
      await new Promise((seen) => setTimeout(seen, named));
    }
    const asked = await exchange(spaces, user, sender(session), onlyWaiting && !first);
    failures = 0;
    if (asked) noteSync(user);
    setStatus({ syncing: false, trouble: undefined, ...(first && { merged: true }) });
  } catch (error) {
    setStatus({ syncing: false });
    // The reader left the account or imported a file: whoever did that has set what comes next.
    if (error instanceof Overtaken || currentAccount()?.user.id !== user) return;
    changed = true;
    const trouble =
      error instanceof DOMException && error.name === "QuotaExceededError"
        ? "storage"
        : troubleOf(error);
    if (!(error instanceof AccountError)) console.error("The sync failed", error);
    setStatus({ trouble });
    if (trouble === "signed-out" || trouble === "outdated") return;
    failures++;
    if (!document.hidden) plan(Math.min(longest, 30 * second * 2 ** (failures - 1)), false);
  }
  if (changed && failures === 0) plan(soon);
}

/** «المزامنة الآن». */
export async function syncNow() {
  // A run under way may be past what the reader just wrote.
  await running;
  await sync({ asked: true });
}

function noteChange(event: Event) {
  if (!reader()) return;
  changed = true;
  const delay = changes[event.type];
  if (delay && failures === 0) plan(delay);
}

/** Sends what waits from a page that ends: a lock, a database or an answer would come too late. False when it cannot. */
function sentLast() {
  const began = performance.now();
  const who = reader();
  if (!who || status.snapshot().trouble || localStorage.getItem(tabKey) !== tab) return false;
  try {
    return sendLast(spaces, who.user, who.session, () => performance.now() - began < sentBy);
  } catch (error) {
    // It goes with the next sync, as what is not sent here does.
    console.error("Nothing was sent as the page closed", error);
    return false;
  }
}

function seen() {
  if (document.hidden) {
    if (changed && !running && !(leaving && sentLast())) void sync({ onlyWaiting: true });
    return;
  }
  // Also back from the browser's cache of pages: what was sent then has had no answer, and [changed] still says so.
  leaving = false;
  if (Date.now() - last > rest) void sync();
}

/**
 * A page that is closed or left is told so, and right after that it is hidden: by then the others that listen have
 * written what they still held, the time read above all. One that was hidden before sent then, and is told nothing more:
 * it may have been asleep since, and not know which tab is named.
 */
function ending() {
  leaving = true;
}

/** Keeps the data synced from here on, however often it is called, and finishes a sign-in that came [back]. */
export function startAccount(back?: Return) {
  if (!started) {
    started = true;
    for (const key of Object.keys(changes)) window.addEventListener(key, noteChange);
    document.addEventListener("visibilitychange", seen);
    window.addEventListener("pagehide", ending);
    window.addEventListener("online", () => void sync());
    // Someone signed in, here or in another tab; signed out, there is nobody to sync for.
    subscribeAccount(() => {
      if (!currentAccount()?.token) return unplan();
      failures = 0;
      if (status.snapshot().trouble !== "outdated") setStatus({ trouble: undefined });
      plan(0, false);
    });
    if (back?.by !== "in") void sync();
  }
  if (back?.by === "failed") setStatus({ refused: back.what });
  if (back?.by === "in") void enter(back.token);
  if (back?.by === "link") void join(back);
}

async function join({ token, to }: { token: string; to: string }) {
  setStatus({ joining: true });
  try {
    await joinAccount(token, to);
  } catch (error) {
    setStatus({ refused: troubleOf(error) === "taken" ? "taken" : "linking" });
  }
  setStatus({ joining: false });
}

async function enter(token: string) {
  if (status.snapshot().entering) return;
  setStatus({ entering: true });
  try {
    await openSession(token);
  } catch {
    setStatus({ refused: "sign-in" });
    // Someone may have been signed in already, and still is.
    void sync();
  }
  setStatus({ entering: false });
}

/** «إضافتها إلى هذا الحساب»: the data here is met with the account as if it had never been in another. */
export async function adoptData() {
  await forgetStates();
  // The screens ask [owner] again.
  window.dispatchEvent(new Event(accountKey));
}

/** What is forgotten with an account: the data stays, and says nothing of it any more. */
async function forgetStates() {
  await forgetAnnotations();
  for (const space of spaceNames) localStorage.removeItem(stateKey(space));
  localStorage.removeItem(syncedKey);
}

/**
 * Takes the reader's data out of this browser and reloads every tab, which would otherwise write back what it has in
 * memory. The options stay, and so do the downloads: they are the device's. The copy an import can be undone with goes,
 * and so does what could not be read: both hold the same reader's notes.
 */
function eraseData(then?: () => void, first?: () => Promise<void>) {
  return replaceData(async () => {
    await forgetAnnotations(true);
    await snapshot("readwrite", (store) => store.delete(undoKey));
    const practice = localStorage.getItem(practiceKey);
    if (practice) {
      const { items, reports, plan, pages, comparisons, ...options } =
        readPractice(practice).preferences;
      localStorage.setItem(practiceKey, JSON.stringify({ ...options, marks: {} }));
    }
    const erased = [slotsKey, savedKey, hifzKey, wirdKey, pageKey, pageTimeKey, syncedKey, tabKey];
    // The stars of the radio stay, as on the phones: the account does not have them and could not bring them back.
    const { reciters, excerpts } = favoriteKeys;
    erased.push("aywabayan.history", ...spaceNames.map(stateKey), reciters, excerpts);
    for (const key of erased) localStorage.removeItem(key);
    for (const key of Object.keys(localStorage))
      if (/^(aywabayan|listening-favorite)[.-].*\.unreadable/.test(key))
        localStorage.removeItem(key);
    then?.();
  }, first);
}

/** «استخدام بيانات الحساب وحدها»: the account then fills the browser as it fills a new device. */
export async function fillFromAccount() {
  sessionStorage.setItem(reopenKey, "1");
  await eraseData();
}

/**
 * Sends what is not in the account yet, before the data here goes. False when that could not be done in [sentWithin]: on a
 * slow line it may take far longer than a dialog can wait, and goes on after it.
 */
async function allSent() {
  if (!reader()) return false;
  const ended = await Promise.race([
    syncNow().then(() => true),
    new Promise<false>((late) => setTimeout(late, sentWithin, false)),
  ]);
  return ended && !changed && status.snapshot().trouble === undefined;
}

class Unsent extends Error {}

/** Another tab may have written since the last sync. The annotations first: the rest is read at once, and then erased. */
async function nothingWaits() {
  const user = currentAccount()?.user.id ?? "";
  for (const space of spaces.toSorted(
    (a, b) => +(b.name === "passages") - +(a.name === "passages"),
  ))
    if (await space.waits(user)) throw new Unsent();
}

/**
 * Leaves the account. Its data stays here, and is still that account's when the same reader comes back; or it goes with
 * [erase]. False when it would be lost with that, for the account does not have all of it: nothing has happened then,
 * unless the reader said to lose it (`anyway`).
 */
export async function signOut(erase?: "sent" | "anyway") {
  if (erase === "sent" && !(await allSent())) return false;
  const token = currentAccount()?.token;
  function leave() {
    keepAccount(undefined);
    setStatus({ merged: false, trouble: undefined });
    void closeSession(token);
  }
  // Before the page reloads, and only once the data is gone.
  if (!erase) leave();
  else {
    try {
      await eraseData(leave, erase === "sent" ? nothingWaits : undefined);
    } catch (error) {
      if (error instanceof Unsent) return false;
      throw error;
    }
  }
  return true;
}

/** Deletes the account and its data on the server; what is here stays, as the data of a reader without an account. */
export async function leaveForGood() {
  const token = currentAccount()?.token;
  if (!token) throw new AccountError("signed-out");
  await deleteAccount(token);
  keepAccount(undefined);
  setStatus({ merged: false, trouble: undefined });
  await forgetStates();
}
