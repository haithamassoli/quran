// The site's service worker. Every visitor gets it (src/components/service-worker.tsx), and the reader's offline
// download (src/reader/offline.tsx) registers it as well before it relies on it. Network first for pages: a page
// comes from a cache only when the network fails. Never cache searches, user input, RSC payloads or third-party
// requests.

// The reader's offline cache (src/reader/offline.tsx), filled only on an explicit download. Its name stays across
// versions: the shell in it carries its own version, so an older one still opens offline until the reader downloads
// the new one over it.
const readerCache = "aywabayan-reader-v1";
// The offline page with its stylesheets, taken again whenever this file changes. A few dozen kilobytes, so every
// visitor can have it; the 150 MB of the mushaf stay behind the download.
const pageCache = "aywabayan-offline-v1";
const offlinePage = "/offline";

/**
 * Copies the offline page and the files it links into [pageCache], over the older copy, which stays whole if this
 * one fails half way. Answers whether the cache holds a good copy afterwards.
 */
async function keepOfflinePage() {
  const response = await fetch(offlinePage, { cache: "reload" });
  // A redirect (a host's login or maintenance page) or another kind of file must never replace a good copy.
  if (
    !response.ok ||
    response.redirected ||
    new URL(response.url).pathname !== offlinePage ||
    !response.headers.get("Content-Type")?.startsWith("text/html")
  )
    return false;
  const html = await response.clone().text();
  // Next.js writes the stylesheets as <link href="/_next/static/…">, hashed and immutable. The faces are not among
  // them, since nothing preloads one (src/lib/fonts.ts): offline, this page is written in the system's.
  const assets = new Set(
    [...html.matchAll(/<link[^>]*\shref="(\/_next\/static\/[^"?#]+\.css)"/g)].map(
      (match) => match[1],
    ),
  );
  const cache = await caches.open(pageCache);
  await cache.addAll([...assets]);
  await cache.put(offlinePage, response);
  for (const key of await cache.keys()) {
    const path = new URL(key.url).pathname;
    if (path !== offlinePage && !assets.has(path)) await cache.delete(key);
  }
  return true;
}

/** Whether this worker has seen a good copy of the offline page; it starts over when the browser restarts it. */
let offlineKept = false;
let keeping;

/**
 * Takes the offline page again when the copy is missing, as after an install that met a server error or no
 * connection: the install does not run again until this file changes.
 */
function ensureOfflinePage() {
  if (offlineKept) return Promise.resolve();
  keeping ??= (async () => {
    try {
      offlineKept =
        Boolean(await caches.match(offlinePage, { cacheName: pageCache })) ||
        (await keepOfflinePage());
    } catch {
    } finally {
      keeping = undefined;
    }
  })();
  return keeping;
}

self.addEventListener("install", (event) => {
  event.waitUntil(
    (async () => {
      // A failed copy must not fail the worker: the reader's download depends on it, not on this page. Pages
      // opened later take it again (ensureOfflinePage).
      offlineKept = await keepOfflinePage().catch(() => false);
      // Everything this worker does is network first, so it can take over the open pages at once.
      await self.skipWaiting();
    })(),
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    (async () => {
      // Starts the page's request while the worker boots, so a worker that only falls back never delays a page.
      await self.registration.navigationPreload?.enable();
      await self.clients.claim();
    })(),
  );
});

/** A reader address that the downloaded shell opens (src/lib/address.ts): the index and the places of the mushaf. */
const places = { surah: 114, page: 604, juz: 30, hizb: 60 };
function readerPath(pathname) {
  const [, kind, number, ayahs] =
    /^\/(surah|page|juz|hizb)\/([1-9]\d{0,2})(\/[1-9]\d{0,2}(?:-[1-9]\d{0,2})?)?$/.exec(pathname) ??
    [];
  if (!kind) return pathname === "/";
  return Number(number) <= places[kind] && (!ayahs || kind === "surah");
}

async function navigate(event, url) {
  try {
    const preloaded = await event.preloadResponse;
    return preloaded ?? (await fetch(event.request));
  } catch (error) {
    const shell = readerPath(url.pathname)
      ? await caches.match("/", { cacheName: readerCache, ignoreVary: true }).catch(() => undefined)
      : undefined;
    const fallback =
      shell ?? (await caches.match(offlinePage, { cacheName: pageCache }).catch(() => undefined));
    if (fallback) return fallback;
    throw error;
  }
}

self.addEventListener("fetch", (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;
  if (request.mode === "navigate") {
    event.respondWith(navigate(event, url));
    event.waitUntil(ensureOfflinePage());
    return;
  }
  // Immutable chunks may sit in either cache: the reader's, or the offline page's.
  const immutable = url.pathname.startsWith("/_next/static/");
  const pack = /^\/api\/mushaf\/(catalog|page\/\d+|fonts\/.+|ornaments\/.+|frames\/.+)$/.test(
    url.pathname,
  );
  if (!immutable && !pack) return;
  event.respondWith(
    (async () => {
      // Storage that cannot be read (full, blocked, broken) must not stop a page that is online.
      const cached = await caches
        .match(request, { cacheName: immutable ? undefined : readerCache, ignoreVary: true })
        .catch(() => undefined);
      return cached ?? fetch(request);
    })(),
  );
});
