import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { currentServiceWorker } from "@/lib/service-worker";
import { offlineCache as cacheName, clearIndex } from "./data";
import { frameFiles, paintedStyles } from "./ornaments";
import { cacheName as keptCache } from "./qcf";
import type { SettingId } from "./settings-catalog";
import { similarParts, similarUrl } from "./similar/parts";
import { createStore } from "./store";

const path = "/api/mushaf/";
type State = "idle" | "installed" | "failed" | number;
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

/**
 * What the reader asks the server for beside its pages and its code. The similar passages of a page
 * (api/mushaf/similar) are not kept: the whole table and the ayahs here say the same (practice/similar.tsx).
 */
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
  installation ??= installReader().finally(() => {
    installation = undefined;
    asked = false;
  });
  return installation;
}

/** Whether the reader opens offline, in this version's shell. */
async function shellReady() {
  const saved = await caches.match("/", { cacheName, ignoreVary: true });
  return saved?.headers.get(shellMark) === shellVersion;
}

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
    if (typeof snapshot() !== "number") listener();
  });
}

async function installReader() {
  const current = new AbortController();
  controller = current;
  const { signal } = current;
  update(0);
  // A shell of any version opens the reader offline: an upgrade over it must leave it working until it succeeds.
  let previous = false;
  try {
    // A lookup that fails counts as a shell kept: a cancel then deletes nothing it cannot see.
    previous = await caches.match("/", { cacheName, ignoreVary: true }).then(Boolean, () => true);
    const cache = await caches.open(cacheName);
    const shell = await fetch("/", { signal });
    if (!shell.ok) throw new Error("No reader shell");
    await Promise.all([
      // Only into the browser's own cache for now: one that is missing fails here, before the pages.
      ...data.map((url) => whole(url, signal)),
      shell
        .clone()
        .text()
        .then((page) => keepCode(page, cache, signal)),
    ]);
    for (let n = 1; n <= 604; n++) {
      signal.throwIfAborted();
      const key = `${path}page/${n}`;
      if (!(await cache.match(key))) {
        const response = await fetch(`${path}print/${n}`, { signal, cache: "no-store" });
        if (!response.ok) throw new Error("Missing page");
        await cache.put(key, response);
      }
      update(Math.floor((n * 100) / 604));
    }
    signal.throwIfAborted();
    // Every visitor has a worker already, but a tab left open may still have an older one, which does not serve all
    // of the files above: the shell counts as kept only once the current worker is there.
    await currentServiceWorker(signal);
    signal.throwIfAborted();
    // With the shell that reads it, not before: the older one, which an upgrade that fails leaves in place, may expect
    // another shape of it. For the same reason all of it or none, which only `addAll` promises.
    await cache.addAll(data.map((url) => new Request(url, { signal, cache: "force-cache" })));
    // Offline, what the reader kept of these as it went (kept-text.ts) is found before the copies above, and is older. A
    // browser that cannot delete it is no reason to stop.
    await caches
      .open(keptCache)
      .then((kept) => Promise.all(similarParts.map((part) => kept.delete(similarUrl(part)))))
      .catch(() => {});
    const headers = new Headers(shell.headers);
    headers.set(shellMark, shellVersion);
    await cache.put(
      "/",
      new Response(shell.body, { status: shell.status, statusText: shell.statusText, headers }),
    );
    update("installed");
  } catch {
    const cancelled = signal.aborted;
    // What is still on its way after a failure is not to be kept any more.
    current.abort();
    // A cancelled first download leaves nothing behind. A cancelled upgrade keeps the older shell, its pages and its
    // worker, which the new shell has not replaced yet (it is written last); only «إزالة» deletes them. The pages and
    // chunks already added are the ones the next «تنزيل» skips.
    if (!cancelled) update("failed");
    else if (previous) update("idle");
    else await remove();
  } finally {
    controller = undefined;
  }
}

/** The server's whole answer for [url], in memory. */
async function whole(url: string, signal: AbortSignal) {
  // The browser may answer with last week's copy (`packHeaders`), which this cache would then keep for good. The hashed
  // files of the code never change.
  const cache = url.startsWith("/api/") ? "no-cache" : "default";
  const response = await fetch(url, { signal, cache });
  if (!response.ok) throw new Error(`Missing ${url}`);
  // Made anew, it answers under the address it is asked for by. Its own has nothing behind the «#», where the worker of
  // the search is told what to load.
  return new Response(await response.blob(), response);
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
async function keepCode(shell: string, cache: Cache, signal: AbortSignal) {
  const files = new Set<string>();
  const follow = async (text: string, needed: boolean): Promise<void> => {
    const work = Array.from(text.matchAll(names), async ([, chunk, media]) => {
      const file = `/_next/static/${chunk ?? media}`;
      if (files.has(file)) return;
      files.add(file);
      const response = await whole(file, signal);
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
  if (typeof status === "number")
    return (
      <div className="flex items-center min-h-14 gap-3" data-setting={setting}>
        <progress
          className="accent-primary flex-1 min-w-0"
          aria-label={t("offline")}
          value={status}
          max={100}
        />
        {formatNumber(status)}٪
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
