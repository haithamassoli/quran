import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { offlineCache as cacheName, clearIndex } from "./data";
import {
  loadAyahSheet,
  loadIndexDrawer,
  loadListening,
  loadPractice,
  loadSearchSheet,
  loadStudySheet,
  loadTafsirPage,
  loadTafsirPicker,
} from "./features";

const path = "/api/mushaf/";
type State = "idle" | "installed" | "failed" | number;
let state: State = "idle";
const listeners = new Set<() => void>();
function subscribe(callback: () => void) {
  listeners.add(callback);
  return () => {
    listeners.delete(callback);
  };
}
function update(next: State) {
  state = next;
  for (const listener of listeners) listener();
}

let controller: AbortController | undefined;

// Keep the download alive when the sheet closes. The shell is written last as the completion flag.
// One response per page avoids making the server handle more than nine thousand tiny image requests.
let installation: Promise<void> | undefined;
function install() {
  installation ??= installReader().finally(() => {
    installation = undefined;
  });
  return installation;
}

// A saved recitation must also be reachable on a fresh offline launch. Share the reader's
// installation and cancellation controls instead of starting a second pack download.
export async function hasOfflineReader() {
  return (
    process.env.NODE_ENV !== "production" ||
    Boolean(await caches.match("/", { cacheName, ignoreVary: true }))
  );
}

export async function ensureOfflineReader() {
  if (await hasOfflineReader()) return;
  await install();
  if (!(await hasOfflineReader())) throw new Error("Missing reader");
}

async function installReader() {
  const current = new AbortController();
  controller = current;
  const { signal } = current;
  update(0);
  try {
    const cache = await caches.open(cacheName);
    const shell = await fetch("/", { signal });
    if (!shell.ok) throw new Error("No reader shell");
    const doc = new DOMParser().parseFromString(await shell.clone().text(), "text/html");
    performance.setResourceTimingBufferSize(2048);
    await Promise.all([
      loadPractice(),
      loadStudySheet(),
      loadTafsirPicker(),
      loadTafsirPage(),
      loadIndexDrawer(),
      loadListening(),
      loadSearchSheet(),
      loadAyahSheet(),
    ]);
    const urls = new Set<string>([
      `${path}catalog`,
      `${path}lookup`,
      `${path}fonts/quran_numbers.ttf`,
      `${path}fonts/Hafs_18.ttf`,
    ]);
    for (const name of ["verse_marker", "page_marker", "chapter_header"]) {
      for (const suffix of ["", "_night"]) urls.add(`${path}ornaments/${name}${suffix}.png`);
    }
    function add(raw: string) {
      const url = new URL(raw, location.origin);
      if (url.origin === location.origin && url.pathname.startsWith("/_next/static/"))
        urls.add(url.href);
    }
    for (const source of [doc, document])
      for (const el of source.querySelectorAll("script[src],link[href]"))
        add(el.getAttribute("src") ?? el.getAttribute("href") ?? "");
    for (const entry of performance.getEntriesByType("resource")) add(entry.name);
    await cache.addAll([...urls].map((url) => new Request(url, { signal })));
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
    await navigator.serviceWorker.register("/reader-sw.js", { updateViaCache: "none" });
    await navigator.serviceWorker.ready;
    signal.throwIfAborted();
    await cache.put("/", shell);
    update("installed");
  } catch {
    if (signal.aborted) await remove();
    else update("failed");
  } finally {
    controller = undefined;
  }
}

async function remove() {
  try {
    await caches.delete(cacheName);
    clearIndex();
    const registration = await navigator.serviceWorker.getRegistration("/");
    if (registration?.active?.scriptURL === new URL("/reader-sw.js", location.origin).href)
      await registration.unregister();
    update("idle");
  } catch {
    update("failed");
  }
}

export function Offline() {
  const t = useTranslations("Reader");
  const status = useSyncExternalStore(
    subscribe,
    () => state,
    () => "idle" as const,
  );
  const [confirm, setConfirm] = useState(false);
  const supported =
    typeof window !== "undefined" &&
    "serviceWorker" in navigator &&
    "caches" in window &&
    process.env.NODE_ENV === "production";
  useEffect(() => {
    if (!supported) return;
    caches.match("/", { cacheName, ignoreVary: true }).then(
      (saved) => {
        if (saved && state === "idle") update("installed");
      },
      () => update("failed"),
    );
  }, [supported]);
  if (!supported) return null;
  if (typeof status === "number")
    return (
      <div className="flex items-center min-h-14 gap-3">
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
      <div className="flex items-center min-h-14 gap-2 py-2">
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
      onClick={() => (done ? setConfirm(true) : void install())}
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
