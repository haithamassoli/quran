import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { currentServiceWorker } from "@/lib/service-worker";
import { offlineCache as cacheName, clearIndex } from "./data";
import { allFeatures } from "./features";
import { frameFiles, paintedStyles } from "./ornaments";
import type { SettingId } from "./settings-catalog";
import { similarParts, similarUrl } from "./similar/parts";
import { createStore } from "./store";
import { workerFiles } from "./tafsir-search/client";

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
const shellVersion = "14";
const shellMark = "X-Aywabayan-Shell";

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
    const doc = new DOMParser().parseFromString(await shell.clone().text(), "text/html");
    performance.setResourceTimingBufferSize(2048);
    await Promise.all([...allFeatures.map((load) => load()), interfaceFaces()]);
    const urls = new Set<string>([
      `${path}catalog`,
      `${path}lookup`,
      `${path}texts/quarters`,
      `${path}fonts/quran_numbers.ttf`,
      `${path}fonts/Hafs_18.ttf`,
      // The surah titles of a shared image and of the listening artwork.
      `${path}fonts/quran_titles.ttf`,
      ...similarParts.map(similarUrl),
    ]);
    // The files reader.css draws with: the surah frame is the pack's WebP copy of it.
    for (const name of ["verse_marker.png", "page_marker.png", "chapter_header.webp"]) {
      const [base, type] = name.split(".");
      for (const suffix of ["", "_night"]) urls.add(`${path}ornaments/${base}${suffix}.${type}`);
    }
    for (const style of paintedStyles)
      for (const file of Object.keys(frameFiles)) urls.add(`${path}frames/${style}/${file}`);
    function add(raw: string) {
      const url = new URL(raw, location.origin);
      if (url.origin === location.origin && url.pathname.startsWith("/_next/static/"))
        urls.add(url.href);
    }
    for (const source of [doc, document])
      for (const el of source.querySelectorAll("script[src],link[href]"))
        add(el.getAttribute("src") ?? el.getAttribute("href") ?? "");
    for (const entry of performance.getEntriesByType("resource")) add(entry.name);
    // The shell is the site's as it is now, and this tab may be older: what it loaded above is then the code and the
    // messages (i18n/full.tsx) of the site as it was. The files the shell will ask for are named in its scripts.
    for (const script of doc.querySelectorAll<HTMLScriptElement>("script[src^='/_next/static/']")) {
      const code = await fetch(script.src, { signal }).then((response) => response.text());
      for (const [file] of code.matchAll(/static\/chunks\/[\w.~-]+/g)) add(`/_next/${file}`);
    }
    // The search in the downloaded tafsirs runs in a worker, whose code the page's own list does not have. In a
    // browser that cannot start it, the rest of the reader still opens offline.
    for (const file of await workerFiles().catch(() => [])) add(file);
    // The browser may answer with last week's copy (`packHeaders`), which this cache would then keep for good. The
    // hashed files never change, and the server may no longer have the ones of a tab from before a deployment.
    const requests = [...urls].map((url) => {
      const mode = url.startsWith("/api/") ? "no-cache" : "default";
      return new Request(url, { signal, cache: mode });
    });
    await cache.addAll(requests);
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
    const headers = new Headers(shell.headers);
    headers.set(shellMark, shellVersion);
    await cache.put(
      "/",
      new Response(shell.body, { status: shell.status, statusText: shell.statusText, headers }),
    );
    update("installed");
  } catch {
    // A cancelled first download leaves nothing behind. A cancelled upgrade keeps the older shell, its pages and its
    // worker, which the new shell has not replaced yet (it is written last); only «إزالة» deletes them. The pages and
    // chunks already added are the ones the next «تنزيل» skips.
    if (!signal.aborted) update("failed");
    else if (previous) update("idle");
    else await remove();
  } finally {
    controller = undefined;
  }
}

/**
 * Loads the weights of the interface face, for the list of downloads to find their files: nothing else asks for a
 * weight before the first text written in it (src/lib/fonts.ts), which may come only once offline. One that fails is
 * no reason to stop, here: a face keeps its failure for as long as the tab is open, and the download then asks for
 * its file again.
 */
function interfaceFaces() {
  const family = getComputedStyle(document.documentElement).getPropertyValue("--font-ui");
  return Promise.allSettled(
    [400, 500, 700].map((w) => document.fonts.load(`${w} 1em ${family}`, "ا")),
  );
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
