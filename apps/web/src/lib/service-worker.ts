/** The site's one service worker (public/sw.js), shared by the registration for every visitor and the reader's download. */
const serviceWorkerUrl = "/sw.js";

/**
 * Registers the worker. `updateViaCache: "none"` checks the worker file itself on every visit, past the HTTP cache,
 * so a fix to it reaches everyone on their next page load.
 */
export function registerServiceWorker() {
  return navigator.serviceWorker.register(serviceWorkerUrl, { updateViaCache: "none" });
}

/**
 * Waits until the worker of the deployed site, not an older one, is the active one. `navigator.serviceWorker.ready`
 * answers with whichever is active, and registering the same address again does not look for a newer file. Rejects
 * when the file cannot be fetched, the new worker fails to install or [signal] aborts.
 */
export async function currentServiceWorker(signal: AbortSignal) {
  const registration = await registerServiceWorker();
  await registration.update();
  signal.throwIfAborted();
  const worker = registration.installing ?? registration.waiting ?? registration.active;
  if (!worker) throw new Error("No service worker");
  await new Promise<void>((resolve, reject) => {
    const check = () => {
      if (worker.state === "activated") resolve();
      else if (worker.state === "redundant") reject(new Error("The service worker was replaced"));
    };
    worker.addEventListener("statechange", check, { signal });
    signal.addEventListener("abort", () => reject(signal.reason), { once: true });
    check();
  });
}
