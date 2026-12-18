// The site's service worker. Every visitor gets it (src/components/service-worker.tsx), and the reader's offline
// download (src/reader/offline.tsx) registers it as well before it relies on it. Network first for pages: a page
// comes from a cache only when the network fails. Never cache searches, user input, RSC payloads or third-party
// requests.

// The reader's offline cache (src/reader/offline.tsx), filled only on an explicit download. Its name stays across
// versions: the shell in it carries its own version, so an older one still opens offline until the reader downloads
// the new one over it.
const readerCache = "aywabayan-reader-v1";
// The offline page with its stylesheets and preloaded faces, taken again whenever this file changes. A few dozen
// kilobytes, so every visitor can have it; the 150 MB of the mushaf stay behind the download.
const pageCache = "aywabayan-offline-v1";
const offlinePage = "/offline";

self.addEventListener("install", (event) => {
  event.waitUntil(
    (async () => {
      // A failed copy must not fail the worker: the reader's download depends on it, not on this page.
      try {
        const response = await fetch(offlinePage, { cache: "reload" });
        if (!response.ok) return;
        const html = await response.clone().text();
        // Next.js writes the stylesheets and preloaded faces as <link href="/_next/static/…">, hashed and immutable.
        const assets = new Set(
          [...html.matchAll(/<link[^>]*\shref="(\/_next\/static\/[^"?#]+\.(?:css|woff2))"/g)].map(
            (match) => match[1],
          ),
        );
        // Written over the older copy, which stays whole if this one fails half way; then its leftovers go.
        const cache = await caches.open(pageCache);
        await cache.addAll([...assets]);
        await cache.put(offlinePage, response);
        for (const key of await cache.keys()) {
          const path = new URL(key.url).pathname;
          if (path !== offlinePage && !assets.has(path)) await cache.delete(key);
        }
      } catch {}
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

/** A reader address that the downloaded shell opens: the index and the 114 surahs. */
function readerPath(pathname) {
  return (
    /^\/(?:surah\/[1-9]\d{0,2})?$/.test(pathname) && Number(pathname.split("/")[2] ?? 1) <= 114
  );
}

async function navigate(event, url) {
  try {
    const preloaded = await event.preloadResponse;
    return preloaded ?? (await fetch(event.request));
  } catch (error) {
    if (readerPath(url.pathname)) {
      const shell = await caches.match("/", { cacheName: readerCache, ignoreVary: true });
      if (shell) return shell;
    }
    const offline = await caches.match(offlinePage, { cacheName: pageCache });
    if (offline) return offline;
    throw error;
  }
}

self.addEventListener("fetch", (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;
  if (request.mode === "navigate") {
    event.respondWith(navigate(event, url));
    return;
  }
  // Immutable chunks may sit in either cache: the reader's, or the offline page's.
  const immutable = url.pathname.startsWith("/_next/static/");
  const pack = /^\/api\/mushaf\/(catalog|page\/\d+|fonts\/.+|ornaments\/.+)$/.test(url.pathname);
  if (!immutable && !pack) return;
  event.respondWith(
    (async () => {
      const cached = await caches.match(request, {
        cacheName: immutable ? undefined : readerCache,
        ignoreVary: true,
      });
      return cached ?? fetch(request);
    })(),
  );
});
