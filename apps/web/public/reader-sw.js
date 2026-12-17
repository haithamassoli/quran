// Registered only on an explicit download. Never cache searches, user input, RSC payloads or third-party requests.
// The reader's offline cache (src/reader/offline.tsx). Its name stays across versions: the shell in it carries its
// own version, so an older one still opens offline until the reader downloads the new one over it.
const cacheName = "aywabayan-reader-v1";
self.addEventListener("activate", (event) => event.waitUntil(self.clients.claim()));

self.addEventListener("fetch", (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;
  const navigation =
    request.mode === "navigate" &&
    /^\/(?:surah\/[1-9]\d{0,2})?$/.test(url.pathname) &&
    Number(url.pathname.split("/")[2] ?? 1) <= 114;
  const immutable = url.pathname.startsWith("/_next/static/");
  const pack = /^\/api\/mushaf\/(catalog|page\/\d+|fonts\/.+|ornaments\/.+)$/.test(url.pathname);
  if (!navigation && !immutable && !pack) return;
  event.respondWith(
    (async () => {
      const cached = await caches.match(navigation ? "/" : request, {
        cacheName,
        ignoreVary: true,
      });
      if (!navigation && cached) return cached;
      try {
        return await fetch(request);
      } catch (error) {
        if (cached) return cached;
        throw error;
      }
    })(),
  );
});
