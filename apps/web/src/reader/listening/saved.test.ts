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
  held: new Map<string, Promise<Map<number, number>>>(),
  /** What a count finds when the test holds none. */
  kept: new Map<number, number>(),
  /** The surahs asked of the network, in order. */
  started: [] as number[],
  /** A surah's download the test holds until it settles it; the others arrive at once. */
  arrivals: new Map<number, Promise<void>>(),
  room: undefined as number | undefined,
  /** What broke off of the first voice's surahs, in bytes. */
  pieces: new Map<number, number>(),
  /** A stopped download still writes its last clip until this settles. */
  lastClip: undefined as Promise<void> | undefined,
  /** The recitations whose cache was deleted. */
  removed: [] as string[],
  /** Deleting a surah fails. */
  stuck: false,
}));

vi.mock("./audio", () => ({
  downloadSurah: async (
    _reader: string,
    surah: number,
    count: number,
    signal: AbortSignal,
    progress: (step: { ayahs: number; fraction: number }) => void,
  ) => {
    device.started.push(surah);
    await Promise.race([
      device.arrivals.get(surah),
      new Promise((_resolve, reject) =>
        signal.addEventListener("abort", async () => {
          await device.lastClip;
          reject(signal.reason);
        }),
      ),
    ]);
    device.kept.set(surah, count);
    progress({ ayahs: count, fraction: 1 });
  },
  downloadedReciters: async () => [],
  sweepUnfinished: async (spared: ReadonlyMap<string, readonly number[]>) => {
    for (const [surah, bytes] of device.pieces) {
      if (spared.get("first")?.includes(surah)) continue;
      device.pieces.delete(surah);
      if (device.room !== undefined) device.room += bytes;
    }
  },
  unfinishedBytes: async (reader: string) => new Map(reader === "first" ? device.pieces : []),
  removeEmptied: async (reader: string) => {
    if (!device.pieces.size) device.removed.push(reader);
  },
  // A removal that never ends here: what a stale recount must not overwrite.
  removeAudio: (reader: string) => {
    device.removed.push(reader);
    return new Promise(() => {});
  },
  removeSurahAudio: async (_reader: string, surah: number) => {
    if (device.stuck) throw new Error("Busy");
    device.kept.delete(surah);
  },
  savedAyahs: (reader: string) => device.held.get(reader) ?? Promise.resolve(new Map(device.kept)),
  storageRoom: async () => device.room,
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
vi.mock("./reciters", () => {
  // The second voice has only the first and the third surah.
  const recitedSurahs = (id: string, catalog: Catalog) =>
    catalog.surahs.filter(({ surah }) => id !== "second" || surah !== 2);
  return {
    listReciters: () => [{ id: "first" }, { id: "second" }],
    recitedSurahs,
    totalAyahs: (id: string, catalog: Catalog) =>
      recitedSurahs(id, catalog).reduce((sum, { count }) => sum + count, 0),
  };
});

const catalog = { surahs: [{ surah: 1, count: 2 }] } as Catalog;
/** Three surahs of 2, 4 and 4 ayahs. */
const several = {
  surahs: [
    { surah: 1, count: 2 },
    { surah: 2, count: 4 },
    { surah: 3, count: 4 },
  ],
} as Catalog;
const settle = () => new Promise((resolve) => setTimeout(resolve, 0));

beforeEach(() => {
  vi.resetModules();
  device.readerReady = false;
  device.readerChanged = undefined;
  device.waits.clear();
  device.held.clear();
  device.kept.clear();
  device.started.length = 0;
  device.arrivals.clear();
  device.room = undefined;
  device.pieces.clear();
  device.stuck = false;
  device.lastClip = undefined;
  device.removed.length = 0;
});

/** A surah that arrives, or fails, when the test says so. */
function arrival(surah: number) {
  let resolve: () => void = () => {};
  let reject: (error: Error) => void = () => {};
  device.arrivals.set(
    surah,
    new Promise((done, failed) => {
      resolve = done;
      reject = failed;
    }),
  );
  return { arrive: () => resolve(), fail: () => reject(new Error("Disconnected")) };
}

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
    let recount: (saved: Map<number, number>) => void = () => {};
    device.held.set("first", new Promise((resolve) => (recount = resolve)));
    void cancel("first", catalog);
    await settle();
    // ...when the reader the second voice waited for is installed, and every complete voice is offered offline.
    device.readerReady = true;
    device.waits.get("1")?.resolve();
    device.readerChanged?.();
    await settle();
    expect(useTransfers(catalog).second).toMatchObject({ stage: "idle", ready: true });

    recount(new Map([[1, 2]]));
    await settle();
    expect(useTransfers(catalog).first).toMatchObject({
      stage: "idle",
      saved: new Map([[1, 2]]),
      ready: true,
    });
  });

  it("holds a lock for as long as it downloads, by which the reader knows", async () => {
    const held: string[] = [];
    const request = async (name: string, _how: unknown, work: () => Promise<unknown>) => {
      held.push(name);
      await work();
      held.pop();
    };
    vi.stubGlobal("navigator", { locks: { request } });
    const { saveSurah } = await import("./saved");
    const first = arrival(1);
    void saveSurah("first", 100, catalog, 1);
    await settle();
    expect(held).toEqual(["aywabayan-recitation"]);
    device.readerReady = true;
    first.arrive();
    await settle();
    device.waits.get("0")?.resolve();
    await settle();
    expect(held).toEqual([]);
    vi.unstubAllGlobals();
  });

  it("keeps a removal that began while an older recount read the device", async () => {
    const { remove, save, useTransfers } = await import("./saved");
    useTransfers(catalog);
    let recount: (saved: Map<number, number>) => void = () => {};
    device.readerReady = true;
    void save("first", 100, catalog);
    await settle();
    device.held.set("first", new Promise((resolve) => (recount = resolve)));
    device.waits.get("0")?.resolve();
    await settle();
    // The recount after the download is still reading when the voice is removed.
    void remove("first", catalog);
    recount(new Map([[1, 2]]));
    await settle();
    expect(useTransfers(catalog).first?.stage).toBe("removing");
  });

  it("keeps a removal that began while an older recount failed", async () => {
    const { remove, save, useTransfers } = await import("./saved");
    useTransfers(catalog);
    let fail: () => void = () => {};
    device.readerReady = true;
    void save("first", 100, catalog);
    await settle();
    device.held.set(
      "first",
      new Promise((_resolve, reject) => (fail = () => reject(new Error("No cache")))),
    );
    device.waits.get("0")?.resolve();
    await settle();
    void remove("first", catalog);
    fail();
    await settle();
    expect(useTransfers(catalog).first?.stage).toBe("removing");
  });

  it("downloads the surahs asked for in turn, and goes on when the one under way is stopped", async () => {
    const { cancelSurah, removeSurah, saveSurah, surahDownload, useTransfers } = await import(
      "./saved"
    );
    const row = (surah: number) => surahDownload(useTransfers(several).first, several, surah).kind;
    const second = arrival(2);
    arrival(1);
    const third = arrival(3);
    for (const surah of [2, 1, 3]) void saveSurah("first", 100, several, surah);
    await settle();
    expect([2, 1, 3].map(row)).toEqual(["running", "waiting", "waiting"]);
    second.arrive();
    await settle();
    expect([2, 1, 3].map(row)).toEqual(["saved", "running", "waiting"]);
    void cancelSurah("first", 100, several, 1);
    await settle();
    expect([2, 1, 3].map(row)).toEqual(["saved", "missing", "running"]);
    third.arrive();
    await settle();
    device.waits.get("0")?.resolve();
    await settle();
    expect(device.started).toEqual([2, 1, 3]);

    await removeSurah("first", several, 2);
    expect([2, 1, 3].map(row)).toEqual(["missing", "missing", "saved"]);
  });

  it("brings a surah forward while the whole recitation downloads", async () => {
    const { downloadPercent, save, saveSurah, surahDownload, useTransfers } = await import(
      "./saved"
    );
    const job = () => useTransfers(several).first;
    const first = arrival(1);
    const third = arrival(3);
    void save("first", 100, several);
    await settle();
    // A surah nobody named only waits with the whole.
    expect(surahDownload(job(), several, 3).kind).toBe("missing");
    void saveSurah("first", 100, several, 3);
    expect(surahDownload(job(), several, 3).kind).toBe("waiting");
    first.arrive();
    await settle();
    expect(device.started).toEqual([1, 3]);
    expect(downloadPercent("first", job() as NonNullable<ReturnType<typeof job>>, several)).toBe(
      20,
    );
    third.arrive();
    await settle();
    expect(device.started).toEqual([1, 3, 2]);
  });

  it("downloads and measures a voice of only some surahs by its own", async () => {
    const { downloadPercent, save, useTransfers, voiceSource } = await import("./saved");
    const job = () => useTransfers(several).second;
    const third = arrival(3);
    // 60 bytes for its 6 ayahs.
    device.room = 59;
    void save("second", 60, several);
    await settle();
    expect(job()).toMatchObject({ stage: "full", needed: 60 });
    device.room = 60;
    device.readerReady = true;
    void save("second", 60, several);
    await settle();
    expect(device.started).toEqual([1, 3]);
    expect(downloadPercent("second", job() as NonNullable<ReturnType<typeof job>>, several)).toBe(
      33,
    );
    third.arrive();
    await settle();
    device.waits.get("0")?.resolve();
    await settle();
    expect(voiceSource("second", job(), several)).toEqual({ kind: "offline" });
  });

  it("goes on downloading a surah asked for while the reader is being prepared", async () => {
    const { saveSurah, useTransfers } = await import("./saved");
    void saveSurah("first", 100, several, 1);
    await settle();
    expect(useTransfers(several).first?.stage).toBe("preparing");
    void saveSurah("first", 100, several, 2);
    await settle();
    expect(device.started).toEqual([1, 2]);
    // The first wait outlives its writer: giving it up would stop and delete the reader's installation.
    expect(device.waits.size).toBe(1);
    device.readerReady = true;
    device.waits.get("0")?.resolve();
    await settle();
    expect(useTransfers(several).first).toMatchObject({ stage: "idle", ready: true });
  });

  it("marks the surahs asked for when the connection is lost", async () => {
    const { saveSurah, surahDownload, useTransfers } = await import("./saved");
    const second = arrival(2);
    void saveSurah("first", 100, several, 2);
    void saveSurah("first", 100, several, 3);
    await settle();
    second.fail();
    await settle();
    expect(useTransfers(several).first?.stage).toBe("failed");
    const { first } = useTransfers(several);
    const failed = { kind: "missing", failed: true };
    expect([2, 3].map((surah) => surahDownload(first, several, surah))).toEqual([failed, failed]);
  });

  it("downloads what is asked for while the device is counted after a failure", async () => {
    const { saveSurah, surahDownload, useTransfers } = await import("./saved");
    const row = (surah: number) => surahDownload(useTransfers(several).first, several, surah).kind;
    const first = arrival(1);
    void saveSurah("first", 100, several, 1);
    await settle();
    // The count after the failure is still reading when the next surah is asked for.
    device.held.set("first", new Promise(() => {}));
    first.fail();
    await settle();
    device.held.clear();
    void saveSurah("first", 100, several, 2);
    await settle();
    expect(device.started).toEqual([1, 2]);
    expect(row(2)).toBe("saved");
  });

  it("is over when a surah is deleted while the device is counted at the end", async () => {
    const { removeSurah, saveSurah, useTransfers } = await import("./saved");
    device.kept.set(3, 4);
    void saveSurah("first", 100, several, 1);
    await settle();
    device.held.set("first", new Promise(() => {}));
    device.readerReady = true;
    device.waits.get("0")?.resolve();
    await settle();
    device.held.clear();
    await removeSurah("first", several, 3);
    expect(useTransfers(several).first).toMatchObject({
      stage: "idle",
      saved: new Map([[1, 2]]),
      ready: true,
    });
  });

  it("keeps a surah that could not be deleted, and says so until one is", async () => {
    const { removeSurah, saveSurah, surahDownload, useTransfers } = await import("./saved");
    device.readerReady = true;
    void saveSurah("first", 100, several, 1);
    await settle();
    // Beside a running download too.
    arrival(2);
    void saveSurah("first", 100, several, 2);
    await settle();
    device.stuck = true;
    await removeSurah("first", several, 1);
    expect(surahDownload(useTransfers(several).first, several, 1).kind).toBe("saved");
    expect(useTransfers(several).first?.removalFailed).toBe(true);
    device.stuck = false;
    await removeSurah("first", several, 1);
    expect(surahDownload(useTransfers(several).first, several, 1).kind).toBe("missing");
    expect(useTransfers(several).first?.removalFailed).toBe(false);
  });

  it("keeps what is asked for while a stopped download writes its last clip", async () => {
    const { cancel, remove, saveSurah, surahDownload, useTransfers } = await import("./saved");
    const row = (surah: number) => surahDownload(useTransfers(several).first, several, surah).kind;
    let landed: () => void = () => {};
    device.lastClip = new Promise((resolve) => (landed = resolve));
    arrival(1);
    arrival(2);
    void saveSurah("first", 100, several, 1);
    await settle();
    void cancel("first", several);
    void saveSurah("first", 100, several, 2);
    await settle();
    landed();
    await settle();
    expect([1, 2].map(row)).toEqual(["missing", "running"]);

    device.lastClip = new Promise((resolve) => (landed = resolve));
    void cancel("first", several);
    void remove("first", several);
    landed();
    await settle();
    expect(useTransfers(several).first?.stage).toBe("removing");
  });

  it("stops preparing the reader when the only surah is deleted", async () => {
    const { removeSurah, saveSurah, useTransfers } = await import("./saved");
    void saveSurah("first", 100, several, 1);
    await settle();
    expect(useTransfers(several).first?.stage).toBe("preparing");
    void removeSurah("first", several, 1);
    await settle();
    expect(useTransfers(several).first).toMatchObject({ stage: "idle", saved: new Map() });
    expect(device.removed).toEqual(["first"]);
  });

  it("asks for the room of the surahs wanted, not of the whole recitation", async () => {
    const { save, saveSurah, useTransfers } = await import("./saved");
    // The recitation is 100 bytes for 10 ayahs.
    device.room = 50;
    device.readerReady = true;
    void save("first", 100, several);
    await settle();
    expect(useTransfers(several).first).toMatchObject({ stage: "full", needed: 100, room: 50 });
    expect(device.started).toEqual([]);
    void saveSurah("first", 100, several, 2);
    await settle();
    expect(device.started).toEqual([2]);
  });

  it("goes on with a surah that broke off where only its rest has room", async () => {
    const { saveSurah } = await import("./saved");
    // The surah is 40 of the 100 bytes, and 30 of them are there.
    device.pieces.set(2, 30);
    device.room = 10;
    void saveSurah("first", 100, several, 2);
    await settle();
    expect(device.started).toEqual([2]);
    expect(device.pieces).toEqual(new Map([[2, 30]]));
  });

  it("takes the room of what broke off and is in no queue before it says that the device is full", async () => {
    const { saveSurah, useTransfers } = await import("./saved");
    device.pieces.set(1, 10).set(2, 10).set(3, 10);
    device.room = 20;
    arrival(2);
    void saveSurah("first", 100, several, 2);
    void saveSurah("first", 100, several, 3);
    await settle();
    expect(device.started).toEqual([2]);
    expect([...device.pieces.keys()]).toEqual([2, 3]);

    device.room = 5;
    void saveSurah("second", 100, several, 3);
    await settle();
    expect(useTransfers(several).second?.stage).toBe("full");
    expect([...device.pieces.keys()]).toEqual([2, 3]);
  });

  it("keeps a surah that broke off when the last finished one is deleted", async () => {
    const { removeSurah, saveSurah } = await import("./saved");
    device.readerReady = true;
    void saveSurah("first", 100, several, 1);
    await settle();
    device.waits.get("0")?.resolve();
    await settle();
    device.pieces.set(2, 30);
    await removeSurah("first", several, 1);
    expect(device.kept.size).toBe(0);
    expect(device.removed).toEqual([]);
  });
});
