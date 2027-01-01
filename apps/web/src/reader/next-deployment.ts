/**
 * What the reader and the service worker (public/sw.js `keepHome`) do about the next visit, and about the site having
 * moved on: a new deployment comes several times a day.
 *
 * The page says what code it runs. If the site still has that, the worker keeps the home page, for a next visit on a slow
 * network. If not, it answers with the files that the site has now, and the changed ones come here ahead, into the
 * browser's own cache: the next visit has nothing but its page to wait for. Nothing else is kept of them, and what does
 * not come is loaded by that visit, as it would have been.
 */
import { rested } from "./rested";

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

/** Brings those of [files] that this page does not run, one at a time and only while the reader rests. */
async function bring(files: string[], left: AbortSignal) {
  const here = new Set(running());
  for (const file of files.filter((path) => !here.has(path))) {
    if (!(await rested(left))) return;
    const response = await fetch(file, { priority: "low" });
    // Yet another deployment took it away. The next visit asks for what there is then.
    if (!response.ok) return;
    await response.blob();
  }
}

/** Has the next visit made ready, as far as this browser has the worker. Returns what ends it. */
export function prepareNextVisit() {
  const worker = navigator.serviceWorker;
  if (!worker) return () => {};
  const left = new AbortController();
  const told = ({ data }: MessageEvent) => {
    if (!data?.newer) return;
    const work = () => bring(data.newer, left.signal).catch(() => {});
    // Of two tabs the second finds in the cache what the first has brought.
    if (navigator.locks) navigator.locks.request("aywabayan-next-deployment", work).catch(() => {});
    else void work();
  };
  worker.addEventListener("message", told);
  const ask = () =>
    worker.ready.then(({ active }) => {
      if (!left.signal.aborted) active?.postMessage({ runs: running() });
    });
  // What the page itself still loads goes first.
  if (document.readyState === "complete") void ask();
  else window.addEventListener("load", ask, { once: true, signal: left.signal });
  return () => {
    left.abort();
    worker.removeEventListener("message", told);
  };
}
