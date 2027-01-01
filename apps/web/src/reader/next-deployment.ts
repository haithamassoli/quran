/**
 * What the reader and the service worker (public/sw.js `keepHome`) do about the next visit, and about the site having
 * moved on: a new deployment comes several times a day.
 *
 * The page says what code it runs. If the site still has that, the worker keeps the home page, for a next visit on a slow
 * network. If not, it answers with the files that the site has now, and the changed ones come here ahead, into the
 * browser's own cache: the next visit has nothing but its page to wait for. Nothing else is kept of them, and what does
 * not come is loaded by that visit, as it would have been.
 *
 * Once they are here the reader hears of it, with a button that loads the page again: it is there at once then. A page
 * stays open for days on a phone, so it asks again when its reader comes back to it. The message is no more than an
 * offer. The site changes more often than anyone wants to hear of it, so it comes once a day at the most, never over
 * something the reader is at, and one that finds no moment is not made up for: the next visit has the new site anyway.
 */
import { useEffect, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { notify } from "./notice";
import { loadAgain } from "./outdated";
import { rested } from "./rested";
import { recall, remember } from "./settings";

const HOUR_MS = 60 * 60_000;
/** After what hid the page has closed: as long as a tip waits (tip.tsx). */
const MOMENT_MS = 700;

const site = '[src^="/_next/static/"],link[rel="stylesheet"][href^="/_next/static/"]';

/**
 * The files of the site's code in this page. Those that came later than its HTML are among them, which does no harm: they
 * are of the same deployment, and another one always has a file that is in none before it (public/sw.js `codeOf`).
 */
const running = () =>
  Array.from(
    document.querySelectorAll(site),
    (file) => file.getAttribute("src") ?? file.getAttribute("href"),
  );

/**
 * Brings those of [files] that this page does not run, one at a time and only while the reader rests. Answers whether
 * there were any and all are here.
 */
async function bring(files: string[], left: AbortSignal) {
  const here = new Set(running());
  const changed = files.filter((path) => !here.has(path));
  for (const file of changed) {
    if (!(await rested(left))) return false;
    const response = await fetch(file, { priority: "low" });
    // Yet another deployment took it away. The next visit asks for what there is then.
    if (!response.ok) return false;
    await response.blob();
  }
  return changed.length > 0;
}

/** When the message was last shown, by any tab. */
const offeredKey = "reader-update-offered";
/** This page has shown it. */
let offered = false;
const mayOffer = () =>
  !offered && !(Math.abs(Date.now() - Number(recall(offeredKey))) < 24 * HOUR_MS);

/**
 * Has the next visit made ready, as far as this browser has the worker, and calls [ready] each time the files of a newer
 * deployment have come. Returns what ends it.
 */
export function prepareNextVisit(ready: () => void) {
  const worker = navigator.serviceWorker;
  if (!worker) return () => {};
  const left = new AbortController();
  const told = ({ data }: MessageEvent) => {
    if (!data?.newer) return;
    const work = () =>
      bring(data.newer, left.signal).then(
        (here) => here && ready(),
        () => {},
      );
    // Of two tabs the second finds in the cache what the first has brought.
    if (navigator.locks) navigator.locks.request("aywabayan-next-deployment", work).catch(() => {});
    else void work();
  };
  worker.addEventListener("message", told);
  let asked = Number.POSITIVE_INFINITY;
  const ask = () => {
    asked = Date.now();
    return worker.ready.then(({ active }) => {
      if (!left.signal.aborted) active?.postMessage({ runs: running() });
    });
  };
  // A question costs little and the files do not, and both are for the message alone here.
  const askAgain = () => {
    if (!document.hidden && Date.now() - asked > HOUR_MS && mayOffer()) void ask();
  };
  document.addEventListener("visibilitychange", askAgain, { signal: left.signal });
  // What the page itself still loads goes first.
  if (document.readyState === "complete") void ask();
  else window.addEventListener("load", ask, { once: true, signal: left.signal });
  return () => {
    left.abort();
    worker.removeEventListener("message", told);
  };
}

/** What a download for offline use holds while it runs, in any tab: the mushaf, a recitation or a tafsir. */
const downloads = /^(?:aywabayan-(?:reader$|recitation$|surah-file:)|tafsir-)/;
const downloading = async () =>
  (await navigator.locks?.query())?.held?.some(({ name }) => downloads.test(name ?? "")) ?? false;

/** Whether the page is out of sight, or has something on it that the message would disturb or cover. */
const inUse = () =>
  document.hidden ||
  document.querySelector("dialog[open], .notice:not(:empty)") !== null ||
  Boolean(document.activeElement?.matches("input, textarea, select, [contenteditable]"));

/**
 * Shows [text] with a button [label] that loads the page again, in a moment or when the reader is back on the page, if
 * they are at nothing else then. Returns what calls it off.
 */
export function offerNextVisit(text: string, label: string) {
  const over = new AbortController();
  const offer = async () => {
    if ((await downloading()) || over.signal.aborted || inUse() || !mayOffer()) return;
    const now = String(Date.now());
    remember(offeredKey, now);
    // Where nothing can be stored it would come with every page.
    if (recall(offeredKey) !== now) return;
    offered = true;
    over.abort();
    notify(text, { label, act: loadAgain });
  };
  let timer: ReturnType<typeof setTimeout>;
  const soon = () => {
    clearTimeout(timer);
    timer = setTimeout(() => offer().catch(() => {}), MOMENT_MS);
  };
  soon();
  document.addEventListener("visibilitychange", soon, { signal: over.signal });
  return () => over.abort();
}

/** [prepareNextVisit], and its message while the reader is [free]: at nothing that loading the page again would end. */
export function useNextVisit(free: boolean) {
  const t = useFirstTranslations("Reader");
  const [ready, set] = useState(false);
  useEffect(() => prepareNextVisit(() => set(true)), []);
  const [text, label] = [t("updated"), t("update")];
  useEffect(
    () => (ready && free ? offerNextVisit(text, label) : undefined),
    [ready, free, text, label],
  );
}
