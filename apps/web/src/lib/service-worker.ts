/** How long the browser may take to fetch and compare the worker file before the download is told that it failed. */
const updateTimeout = 20_000;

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
 * when the file cannot be fetched, the new worker fails to install, [signal] aborts or the browser never answers: a
 * download once stood at 100 % for good, with no way to cancel it.
 */
export async function currentServiceWorker(signal: AbortSignal) {
  const registration = await withinTime(
    registerServiceWorker().then(async (found) => {
      await found.update();
      return found;
    }),
    signal,
  );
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

/**
 * [work], or a rejection as soon as [signal] aborts or [updateTimeout] is over, for work that takes no signal of its own.
 * Not with `AbortSignal.any`: Safari has it only since 17.4, and without it the download fails here, at its very end.
 */
function withinTime<T>(work: Promise<T>, signal: AbortSignal) {
  return new Promise<T>((resolve, reject) => {
    const stop = () => reject(signal.reason);
    if (signal.aborted) return stop();
    signal.addEventListener("abort", stop, { once: true });
    const timer = setTimeout(() => reject(new Error("No answer")), updateTimeout);
    work.then(resolve, reject).finally(() => {
      clearTimeout(timer);
      signal.removeEventListener("abort", stop);
    });
  });
}
