import { beforeEach, describe, expect, it, vi } from "vitest";
import type { Catalog } from "../types";

// The store outside React: its effect runs at once and the snapshot is read directly.
vi.mock("react", () => ({
  useEffect: (effect: () => void) => effect(),
  useSyncExternalStore: (_subscribe: unknown, snapshot: () => unknown) => snapshot(),
}));

/** What the device answers, set by each test. */
const device = vi.hoisted(() => ({
  readerReady: false,
  /** The reader's installation, finished or removed: the listener saved.ts registers. */
  readerChanged: undefined as (() => void) | undefined,
  /** Each reciter's wait for the reader, by the order they asked ("0", "1"), which the test settles. */
  waits: new Map<string, { resolve: () => void }>(),
  /** A recount the test holds, by reciter. */
  held: new Map<string, Promise<number>>(),
}));

vi.mock("./audio", () => ({
  downloadAudio: async (
    _reader: string,
    _catalog: Catalog,
    _controller: AbortController,
    progress: (count: number) => void,
  ) => progress(2),
  downloadedReciters: async () => [],
  // A removal that never ends here: what a stale recount must not overwrite.
  removeAudio: () => new Promise(() => {}),
  savedCount: (reader: string) => device.held.get(reader) ?? Promise.resolve(2),
  storageRoom: async () => undefined,
  totalAyahs: (catalog: Catalog) => catalog.surahs.reduce((sum, s) => sum + s.count, 0),
}));
vi.mock("../offline", () => ({
  hasOfflineReader: async () => device.readerReady,
  watchOfflineReader: (listener: () => void) => {
    device.readerChanged = listener;
    return () => {};
  },
  ensureOfflineReader: (signal: AbortSignal) =>
    new Promise<void>((resolve, reject) => {
      signal.addEventListener("abort", () => reject(signal.reason));
      device.waits.set(String(device.waits.size), { resolve });
    }),
}));
vi.mock("./reciters", () => ({ listReciters: () => [{ id: "first" }, { id: "second" }] }));

const catalog = { surahs: [{ surah: 1, count: 2 }] } as Catalog;
const settle = () => new Promise((resolve) => setTimeout(resolve, 0));

beforeEach(() => {
  vi.resetModules();
  device.readerReady = false;
  device.readerChanged = undefined;
  device.waits.clear();
  device.held.clear();
});

describe("saved recitations", () => {
  it("lets a cancelled voice go idle while another finishes preparing the reader", async () => {
    const { cancel, save, useTransfers } = await import("./saved");
    useTransfers(catalog);
    void save("first", 100, catalog);
    void save("second", 100, catalog);
    await settle();
    expect(useTransfers(catalog).first?.stage).toBe("preparing");
    expect(useTransfers(catalog).second?.stage).toBe("preparing");

    // The first voice is cancelled; its recount is still reading the device...
    let recount: (count: number) => void = () => {};
    device.held.set("first", new Promise((resolve) => (recount = resolve)));
    cancel("first");
    await settle();
    // ...when the reader the second voice waited for is installed, and every complete voice is offered offline.
    device.readerReady = true;
    device.waits.get("1")?.resolve();
    device.readerChanged?.();
    await settle();
    expect(useTransfers(catalog).second).toMatchObject({ stage: "idle", ready: true });

    recount(2);
    await settle();
    expect(useTransfers(catalog).first).toMatchObject({ stage: "idle", count: 2, ready: true });
  });

  it("keeps a removal that began while an older recount read the device", async () => {
    const { remove, save, useTransfers } = await import("./saved");
    useTransfers(catalog);
    let recount: (count: number) => void = () => {};
    device.held.set("first", new Promise((resolve) => (recount = resolve)));
    device.readerReady = true;
    void save("first", 100, catalog);
    await settle();
    device.waits.get("0")?.resolve();
    await settle();
    // The recount after the download is still reading when the voice is removed.
    remove("first", catalog);
    recount(2);
    await settle();
    expect(useTransfers(catalog).first?.stage).toBe("removing");
  });

  it("keeps a removal that began while an older recount failed", async () => {
    const { remove, save, useTransfers } = await import("./saved");
    useTransfers(catalog);
    let fail: () => void = () => {};
    device.held.set(
      "first",
      new Promise((_resolve, reject) => (fail = () => reject(new Error("No cache")))),
    );
    device.readerReady = true;
    void save("first", 100, catalog);
    await settle();
    device.waits.get("0")?.resolve();
    await settle();
    remove("first", catalog);
    fail();
    await settle();
    expect(useTransfers(catalog).first?.stage).toBe("removing");
  });
});
