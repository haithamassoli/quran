import { afterEach, expect, it, vi } from "vitest";
import { currentServiceWorker } from "./service-worker";

afterEach(() => vi.unstubAllGlobals());

class Worker extends EventTarget {
  constructor(public state: string) {
    super();
  }
  become(state: string) {
    this.state = state;
    this.dispatchEvent(new Event("statechange"));
  }
}

/** A visitor whose worker is older than the site: looking for a newer file starts to install [next]. */
function visitor(next?: Worker) {
  const registration = {
    active: new Worker("activated"),
    waiting: null,
    installing: null as Worker | null,
    update: async () => {
      registration.installing = next ?? null;
    },
  };
  vi.stubGlobal("navigator", { serviceWorker: { register: async () => registration } });
}
const settle = () => new Promise((resolve) => setTimeout(resolve, 0));

it("waits for the newer worker instead of answering with the older one", async () => {
  const next = new Worker("installing");
  visitor(next);
  const done = vi.fn();
  const wait = currentServiceWorker(new AbortController().signal).then(done);
  await settle();
  next.become("activating");
  await settle();
  expect(done).not.toHaveBeenCalled();
  next.become("activated");
  await wait;
});

it("answers at once when the worker is the site's current one", async () => {
  visitor();
  await currentServiceWorker(new AbortController().signal);
});

it("fails when the newer worker does not install, and stops with the download", async () => {
  const broken = new Worker("installing");
  visitor(broken);
  const failed = currentServiceWorker(new AbortController().signal);
  failed.catch(() => {});
  await settle();
  broken.become("redundant");
  await expect(failed).rejects.toThrow("replaced");

  visitor(new Worker("installing"));
  const download = new AbortController();
  const cancelled = currentServiceWorker(download.signal);
  cancelled.catch(() => {});
  await settle();
  download.abort();
  await expect(cancelled).rejects.toHaveProperty("name", "AbortError");
});
