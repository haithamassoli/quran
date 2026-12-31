import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { currentServiceWorker } from "@/lib/service-worker";
import { offlineCache as cacheName, clearIndex } from "./data";
import { lastingFetch, pause } from "./lasting";
import { frameFiles, paintedStyles } from "./ornaments";
import { cacheName as keptCache } from "./qcf";
import type { SettingId } from "./settings-catalog";
import { similarParts, similarUrl } from "./similar/parts";
import { createStore } from "./store";

const path = "/api/mushaf/";
/** [lost]: it waits for the connection to come back. */
type Running = { percent: number; lost: boolean };
type State = "idle" | "installed" | "failed" | Running;
/** Its name in settings-catalog.ts, for the search of Settings to lead to it in every state. */
const setting: SettingId = "OFFLINE";
const { subscribe, snapshot, update } = createStore<State>("idle");
let controller: AbortController | undefined;

/**
 * What the kept shell can do offline. The shell is written last, marked with this version, as the completion flag;
 * a shell kept by an older version reads as unfinished. Raise it when the reader gains what an older download
 * cannot serve offline (a new kind of voice, a new feature's code): «تنزيل» then fetches the shell and the feature
 * chunks again, and skips the pages, fonts and ornaments already kept, which do not change with it. The cache keeps
 * its name, which public/sw.js shares, so the older shell still opens offline meanwhile.
 */
const shellVersion = "16";
const shellMark = "X-Aywabayan-Shell";

const pageCount = 604;
/** How often the last step is tried, which has the current worker installed and keeps the data. */
const finishAtMost = 5;
/**
 * How many pages are asked for at a time. The server takes most of a second to put one together from its fifteen line
 * images, far longer than the page then needs to arrive: one after another, the download was mostly waiting. More at a
 * time would help on a fast connection alone, and each is fifteen requests to the host of the images, which refuses
 * whoever asks for hundreds a second.
 */
const pagesAtOnce = 6;

/** What the reader asks the server for beside its pages and its code. */
const data = [
  `${path}catalog`,
  `${path}lookup`,
  `${path}texts/quarters`,
  `${path}texts/surahs`,
  `${path}fonts/quran_numbers.ttf`,
  `${path}fonts/Hafs_18.ttf`,
  // The surah titles of a shared image, of the listening artwork and of the card of a surah.
  `${path}fonts/quran_titles.ttf`,
  // The files reader.css draws with: the surah frame is the pack's WebP copy of it.
  ...["verse_marker.png", "page_marker.png", "chapter_header.webp"].flatMap((name) => [
    `${path}ornaments/${name}`,
    `${path}ornaments/${name.replace(".", "_night.")}`,
  ]),
  ...paintedStyles.flatMap((style) =>
    Object.keys(frameFiles).map((file) => `${path}frames/${style}/${file}`),
  ),
  ...similarParts.map(similarUrl),
];

// Keep the download alive when the sheet closes. One response per page avoids making the server handle more than
// nine thousand tiny image requests.
let installation: Promise<void> | undefined;
/** The settings row asked for this installation: only its own «إلغاء» stops it. */
let asked = false;
/** Saved recitations waiting for this installation, which the last of them to be cancelled stops. */
let waiting = 0;
function install() {
  installation ??= startInstallation().finally(() => {
    installation = undefined;
    asked = false;
  });
  return installation;
}

const findShell = () => caches.match("/", { cacheName, ignoreVary: true });
const isCurrent = (shell?: Response) => shell?.headers.get(shellMark) === shellVersion;

/** Whether the reader opens offline, in this version's shell. */
const shellReady = async () => isCurrent(await findShell());

// A saved recitation must also be reachable on a fresh offline launch. Share the reader's
// installation and cancellation controls instead of starting a second pack download.
export async function hasOfflineReader() {
  return process.env.NODE_ENV !== "production" || (await shellReady());
}

/**
 * Prepares the reader for a saved recitation, sharing the installation with the settings row and other
 * recitations. [signal] stops this recitation's wait at once, and the installation itself when nobody else wants
 * it any more.
 */
export async function ensureOfflineReader(signal: AbortSignal) {
  if (await hasOfflineReader()) return;
  signal.throwIfAborted();
  waiting++;
  let stop: (() => void) | undefined;
  try {
    await new Promise<void>((resolve, reject) => {
      stop = () => reject(signal.reason);
      signal.addEventListener("abort", stop, { once: true });
      install().then(resolve, reject);
    });
  } finally {
    if (stop) signal.removeEventListener("abort", stop);
    waiting--;
    if (signal.aborted && !waiting && !asked) controller?.abort();
  }
  if (!(await hasOfflineReader())) throw new Error("Missing reader");
}

/** Calls [listener] each time the reader download is finished, removed or failed. */
export function watchOfflineReader(listener: () => void) {
  return subscribe(() => {
    if (typeof snapshot() !== "object") listener();
  });
}

/** Tells the row how far the running download is. It never goes back, whatever is counted anew. */
function report(now: Partial<Running>) {
  const before = snapshot();
  if (typeof before !== "object") return;
  const percent = Math.max(before.percent, now.percent ?? 0);
  const lost = now.lost ?? before.lost;
  if (percent !== before.percent || lost !== before.lost) update({ percent, lost });
}
const percentOf = (pages: number) => Math.floor((pages * 100) / pageCount);

/** What the device keeps by now: how many files, and how many pages of the mushaf among them. */
async function countKept(cache: Cache) {
  const kept = await cache.keys();
  const pages = kept.filter(({ url }) => /\/api\/mushaf\/page\/\d+$/.test(url)).length;
  return { files: kept.length, pages };
}

async function startInstallation() {
  const current = new AbortController();
  controller = current;
  update({ percent: 0, lost: false });
  try {
    await inTurn((first) => amongTabs(current, first), current.signal);
  } catch {
    // Only the wait for another tab ends here (installReader keeps its own errors), whose download this one leaves alone.
    update(current.signal.aborted ? "idle" : "failed");
  } finally {
    controller = undefined;
  }
}

const lockName = "aywabayan-reader";
/** Held by every tab that writes the files, the one that goes on beside a sleeping one too. */
const filesLock = "aywabayan-reader-files";
/** Seconds between two looks at what another tab has kept, and how many of them without news before this one goes on. */
const lookEvery = 3;
const looksAtMost = 10;

/**
 * Runs [work], which never rejects, once no other tab of the site does the same: two would ask the server for
 * everything twice, and cancelling one would delete what the other has kept. Until then the row shows how far that tab
 * is, and [work] finds what it kept.
 *
 * A phone puts the tabs that are not seen to sleep, and one of them may hold the lock. When nothing new is kept for a
 * while this tab goes on beside it.
 */
async function inTurn(work: (first: boolean) => Promise<void>, signal: AbortSignal) {
  const { locks } = navigator;
  // Older browsers have none.
  if (!locks) return work(true);
  let files = -1;
  for (let looks = 0; looks < looksAtMost; looks++) {
    const done = await locks.request(lockName, { ifAvailable: true }, async (lock) => {
      if (lock) await work(true);
      return Boolean(lock);
    });
    if (done) return;
    const kept = await countKept(await caches.open(cacheName));
    if (kept.files !== files) looks = 0;
    files = kept.files;
    report({ percent: percentOf(kept.pages) });
    await pause(lookEvery, signal);
  }
  await work(false);
}

/**
 * Installs the reader, and deletes what a cancelled first download leaves. Not in a tab that went on beside the [first],
 * nor while another is at it or once another has finished it: the files are theirs as well.
 */
async function amongTabs(current: AbortController, first: boolean) {
  const { locks } = navigator;
  const install = () => installReader(current);
  const leftover = await (locks
    ? locks.request(filesLock, { mode: "shared" }, install)
    : install());
  if (!leftover) return;
  const clear = async (alone: boolean) => {
    const shell = await findShell().catch(() => null);
    if (first && alone && shell === undefined) await remove();
    else update(shell && isCurrent(shell) ? "installed" : "idle");
  };
  if (!locks) return clear(true);
  await locks.request(filesLock, { ifAvailable: true }, (lock) => clear(Boolean(lock)));
}

/** Answers whether it was cancelled and what it kept is of no use. It never rejects. */
async function installReader(current: AbortController) {
  const { signal } = current;
  let failed = false;
  /** Ends every request at once, for a reason that is not the reader's. */
  const fail = () => {
    if (signal.aborted) return;
    failed = true;
    current.abort();
  };
  const ask = lastingFetch(signal, (lost) => report({ lost }));
  // A shell of any version opens the reader offline: an upgrade over it must leave it working until it succeeds.
  let previous = false;
  try {
    // A lookup that fails counts as a shell kept: a cancel then deletes nothing it cannot see.
    const older = await findShell().catch(() => null);
    previous = older !== undefined;
    // Another tab has just finished it.
    if (older && isCurrent(older)) {
      update("installed");
      return false;
    }
    const cache = await caches.open(cacheName);
    report({ percent: percentOf((await countKept(cache)).pages) });
    const shell = await whole("/", ask);
    await Promise.all([
      // Only into the browser's own cache for now: one that is missing fails here, before the pages.
      ...data.map((url) => whole(url, ask)),
      shell
        .clone()
        .text()
        .then((page) => keepCode(page, cache, ask)),
    ]);
    await keepPages(cache, ask, signal, fail);
    const finish = async () => {
      signal.throwIfAborted();
      // Every visitor has a worker already, but a tab left open may still have an older one, which does not serve all
      // of the files above: the shell counts as kept only once the current worker is there.
      await currentServiceWorker(signal);
      signal.throwIfAborted();
      // With the shell that reads it, not before: the older one, which an upgrade that fails leaves in place, may expect
      // another shape of it. For the same reason all of it or none, which only `addAll` promises.
      await cache.addAll(data.map((url) => new Request(url, { signal, cache: "force-cache" })));
    };
    // Neither waits for a lost connection by itself: once the site answers again, both have another try. Not for ever,
    // since a worker that cannot be installed fails them too.
    for (let tries = 1; ; tries++) {
      try {
        await finish();
        break;
      } catch (error) {
        if (tries >= finishAtMost) throw error;
        await whole("/sw.js", ask);
      }
    }
    // Offline, what the reader kept of these as it went (kept-text.ts) is found before the copies above, and is older. A
    // browser that cannot delete it is no reason to stop.
    await caches
      .open(keptCache)
      .then((kept) => Promise.all(similarParts.map((part) => kept.delete(similarUrl(part)))))
      .catch(() => {});
    // The shell says that all is there. It is looked up anew: a tab that removed the mushaf meanwhile has left [cache]
    // to nobody.
    const found = await caches.open(cacheName);
    if ((await countKept(found)).pages < pageCount) throw new Error("Missing pages");
    signal.throwIfAborted();
    const headers = new Headers(shell.headers);
    headers.set(shellMark, shellVersion);
    await found.put(
      "/",
      new Response(shell.body, { status: shell.status, statusText: shell.statusText, headers }),
    );
    update("installed");
  } catch {
    // What is still on its way after a failure is not to be kept any more.
    fail();
    // A cancelled first download leaves nothing behind. A cancelled upgrade keeps the older shell, its pages and its
    // worker, which the new shell has not replaced yet (it is written last); only «إزالة» deletes them. The pages and
    // chunks already added are the ones the next «تنزيل» skips.
    if (failed) update("failed");
    else if (previous) update("idle");
    else return true;
  }
  return false;
}

type Ask = ReturnType<typeof lastingFetch>;

/** Keeps the pages that [cache] lacks, [pagesAtOnce] at a time. The first that cannot be had or kept ends it. */
async function keepPages(cache: Cache, ask: Ask, signal: AbortSignal, fail: () => void) {
  let next = 1;
  let done = 0;
  const work = async () => {
    while (next <= pageCount) {
      signal.throwIfAborted();
      const n = next++;
      const key = `${path}page/${n}`;
      try {
        if (!(await cache.match(key))) {
          // After whatever the reader opens meanwhile, and past the browser's own cache: one copy is enough.
          const response = await ask(`${path}print/${n}`, { cache: "no-store", priority: "low" });
          if (!response.ok) throw new Error("Missing page");
          await cache.put(key, response);
        }
      } catch (error) {
        // The others too: one that waits for the connection would go on for minutes.
        fail();
        throw error;
      }
      report({ percent: percentOf(++done) });
    }
  };
  // All of them are over before anything is deleted: a page kept after that would stay behind.
  const ends = await Promise.allSettled(Array.from({ length: pagesAtOnce }, work));
  const failed = ends.find((end) => end.status === "rejected");
  if (failed) throw failed.reason;
}

/** The server's whole answer for [url], in memory. */
async function whole(url: string, ask: Ask) {
  // The browser may answer with last week's copy (`packHeaders`), which this cache would then keep for good. The hashed
  // files of the code never change.
  const cache = url.startsWith("/api/") ? "no-cache" : "default";
  const response = await ask(url, { cache });
  if (!response.ok) throw new Error(`Missing ${url}`);
  return response;
}

/**
 * How the files of the code name each other: a page and a script the chunks, a stylesheet its fonts, from its own place.
 * The scripts name the engine of the voice too, 28 MB: it is left out.
 */
const names = /static\/(chunks\/[\w.~-]+)|\.\.\/(media\/[\w.~-]+)/g;

/**
 * Keeps in [cache] all the code that [shell] may come to ask for: the files the page names, what those name, and so on
 * down to the worker of the search in the downloaded tafsirs. The site may have changed since this tab was opened, whose
 * own code is then another: what the server still has of it goes in too, for the tab to go on with until it is closed.
 */
async function keepCode(shell: string, cache: Cache, ask: Ask) {
  const files = new Set<string>();
  const follow = async (text: string, needed: boolean): Promise<void> => {
    const work = Array.from(text.matchAll(names), async ([, chunk, media]) => {
      const file = `/_next/static/${chunk ?? media}`;
      if (files.has(file)) return;
      files.add(file);
      const response = await whole(file, ask);
      await cache.put(file, response.clone());
      if (/\.(?:js|css)$/.test(file)) await follow(await response.text(), needed);
    });
    // A file that the shell lacks would be missed offline without a word.
    await (needed ? Promise.all(work) : Promise.allSettled(work));
  };
  await follow(shell, true);
  await follow(document.documentElement.outerHTML, false);
}

async function remove() {
  try {
    await caches.delete(cacheName);
    clearIndex();
    // The worker stays: it serves the offline page to every visitor, and without this cache it no longer opens the
    // reader offline.
    update("idle");
  } catch {
    update("failed");
  }
}

/** Offline reading needs a service worker, which only the production build registers. */
export const offlineSupported = () =>
  typeof window !== "undefined" &&
  "serviceWorker" in navigator &&
  "caches" in window &&
  process.env.NODE_ENV === "production";

export function Offline() {
  const t = useTranslations("Reader");
  const status = useSyncExternalStore(subscribe, snapshot, () => "idle" as const);
  const [confirm, setConfirm] = useState(false);
  const supported = offlineSupported();
  useEffect(() => {
    if (!supported) return;
    shellReady().then(
      (ready) => {
        if (ready && snapshot() === "idle") update("installed");
      },
      () => update("failed"),
    );
  }, [supported]);
  if (!supported) return null;
  if (typeof status === "object")
    return (
      <div className="flex items-center min-h-14 gap-3" data-setting={setting}>
        <div className="flex-1 min-w-0">
          <progress
            className="accent-primary block w-full"
            aria-label={t("offline")}
            value={status.percent}
            max={100}
          />
          <small role="status" className="block text-muted-foreground">
            {status.lost && t("offlineLost")}
          </small>
        </div>
        {formatNumber(status.percent)}٪
        <button type="button" className="pill" onClick={() => controller?.abort()}>
          {t("cancel")}
        </button>
      </div>
    );
  if (confirm)
    return (
      <div className="flex items-center min-h-14 gap-2 py-2" data-setting={setting}>
        <span className="flex-1">{t("removeQuestion")}</span>
        <button type="button" className="pill" onClick={() => setConfirm(false)}>
          {t("cancel")}
        </button>
        <button
          type="button"
          className="pill text-destructive"
          onClick={() => {
            setConfirm(false);
            void remove();
          }}
        >
          {t("remove")}
        </button>
      </div>
    );
  const done = status === "installed";
  return (
    <button
      type="button"
      className="w-full text-start flex items-center gap-4 min-h-14 justify-between py-3"
      data-setting={setting}
      onClick={() => {
        if (done) return setConfirm(true);
        asked = true;
        void install();
      }}
    >
      <span>
        {t(done ? "offlineDone" : "offline")}
        <small className="block text-muted-foreground">
          {t(status === "failed" ? "offlineFailed" : done ? "removeLocal" : "offlineInfo")}
        </small>
      </span>
      {done ? <Trash2 size={18} /> : <Download className="shrink-0" size={18} />}
    </button>
  );
}
