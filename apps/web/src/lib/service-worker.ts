/** The site's one service worker (public/sw.js), shared by the registration for every visitor and the reader's download. */
const serviceWorkerUrl = "/sw.js";

/**
 * Registers the worker. `updateViaCache: "none"` checks the worker file itself on every visit, past the HTTP cache,
 * so a fix to it reaches everyone on their next page load.
 */
export function registerServiceWorker() {
  return navigator.serviceWorker.register(serviceWorkerUrl, { updateViaCache: "none" });
}
