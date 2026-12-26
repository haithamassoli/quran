import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { listSurahs } from "@/lib/quran";
import type { Catalog } from "../types";

// The player reads its preferences, the page index and the recordings through these; the tests keep them in memory.
const stored = new Map<string, string>();
vi.mock("../settings", () => ({
  recall: (key: string) => stored.get(key) ?? null,
  remember: (key: string, value: string) => stored.set(key, value),
}));
const lookup = vi.fn();
vi.mock("../data", () => ({ readData: () => lookup() }));
vi.mock("./audio", async () => ({
  audioClip: async () => new Blob(["clip"]),
  // A draw may fall on a reciter of either kind.
  reciterKind: (await vi.importActual<typeof import("./audio")>("./audio")).reciterKind,
  savedSurahFile: async () => undefined,
  seekTo: async () => {},
  surahTiming: async (_reader: string, _surah: number, count: number) =>
    Array.from({ length: count }, (_, i) => ({ start: i * 1000, end: (i + 1) * 1000 })),
}));

/** Just enough of an audio element: it plays at once and ends when a test says so. */
class FakeAudio {
  static made: FakeAudio[] = [];
  src = "";
  paused = true;
  ended = false;
  playbackRate = 1;
  defaultPlaybackRate = 1;
  preservesPitch = true;
  currentTime = 0;
  onended: (() => void) | null = null;
  onerror: (() => void) | null = null;
  onpause: (() => void) | null = null;
  ontimeupdate: (() => void) | null = null;
  constructor() {
    FakeAudio.made.push(this);
  }
  async play() {
    this.paused = false;
  }
  pause() {
    this.paused = true;
  }
  removeAttribute(name: string) {
    if (name === "src") this.src = "";
  }
  load() {}
  finish() {
    this.paused = true;
    this.onended?.();
  }
}

/** An older one, without the counts of its pages (page-of.ts): the page of an ayah has to be looked up. */
const catalog = {
  surahs: [
    { surah: 1, name: "الفاتحة", page: 1, end: 1, count: 7, title: 0, place: 0 },
    { surah: 2, name: "البقرة", page: 2, end: 49, count: 286, title: 0, place: 0 },
    { surah: 3, name: "آل عمران", page: 50, end: 76, count: 200, title: 0, place: 0 },
  ],
} as unknown as Catalog;

/** All the surahs, for the draws. */
const whole = {
  surahs: listSurahs().map(({ number, ayahCount }) => ({
    ...catalog.surahs[0],
    surah: number,
    count: ayahCount,
  })),
} as unknown as Catalog;

// The page index is kept by the module: each test starts without it.
let Player: typeof import("./player").Player;
const settle = () => new Promise((resolve) => setTimeout(resolve, 0));
const audio = () => {
  const element = FakeAudio.made.at(-1);
  if (!element) throw new Error("No audio element");
  return element;
};

beforeEach(async () => {
  vi.resetModules();
  ({ Player } = await import("./player"));
  stored.clear();
  FakeAudio.made = [];
  lookup.mockReset();
  lookup.mockResolvedValue([
    { key: 2255, page: 42 },
    { key: 2256, page: 42 },
    { key: 2001, page: 2 },
  ]);
  vi.stubGlobal("Audio", FakeAudio);
});
afterEach(() => {
  vi.unstubAllGlobals();
});

describe("Player", () => {
  it("goes on into the next surah from its first ayah after a recitation started in the mushaf", async () => {
    // Al-Baqarah was last heard at the Throne Verse.
    stored.set("listening-ayah-2", "255");
    const player = new Player(catalog, 1);
    player.playFrom(1, 7);
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 1, ayah: 7, phase: "playing" });
    expect(player.upcoming()).toMatchObject({ surah: 2, ayah: 1 });
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 2, ayah: 1, phase: "playing", page: 2 });
  });

  it("goes on where the next surah was left after a surah chosen in the listening screen", async () => {
    stored.set("listening-ayah-1", "7");
    stored.set("listening-ayah-2", "255");
    const player = new Player(catalog, 1);
    player.tune(1);
    await settle();
    expect(player.upcoming()).toMatchObject({ surah: 2, ayah: 255 });
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 2, ayah: 255 });
  });

  it("skips to the start of the next surah in the mushaf, and to where it was left otherwise", async () => {
    stored.set("listening-ayah-3", "100");
    const player = new Player(catalog, 1);
    player.playFrom(2, 5);
    player.skipSurah(1);
    expect(player.snapshot()).toMatchObject({ surah: 3, ayah: 1 });
    stored.set("listening-ayah-3", "100");
    player.tune(2);
    player.skipSurah(1);
    expect(player.snapshot()).toMatchObject({ surah: 3, ayah: 100 });
  });

  it("draws the surah and the voice at once and after each surah, and goes back to what was heard", async () => {
    const player = new Player(whole, 5);
    player.setShuffle("all");
    await settle();
    const drawn = player.snapshot();
    expect(drawn.phase).toBe("playing");
    expect(drawn.surah).not.toBe(5);
    expect(drawn.reader).not.toBe("husary");
    player.skip((whole.surahs[drawn.surah - 1]?.count ?? 0) - 1);
    await settle();
    const { surah, ayah, reader } = player.upcoming();
    audio().finish();
    await settle();
    const next = player.snapshot();
    // The one that was drawn for the screen, which asks for its text ahead.
    expect(next).toMatchObject({ surah, ayah, reader, phase: "playing", moved: "voice" });
    expect(next.ayah).toBe(1);
    expect(next.surah).not.toBe(drawn.surah);
    expect(next.reader).not.toBe(drawn.reader);
    player.skipSurah(-1);
    expect(player.snapshot()).toMatchObject({ surah: drawn.surah, reader: drawn.reader });
    player.skipSurah(-1);
    expect(player.snapshot()).toMatchObject({ surah: 5, reader: "husary" });
    // A new visit keeps shuffling; a recitation started in the mushaf follows its order.
    const visit = new Player(whole, 1);
    expect(visit.snapshot().shuffle).toBe("all");
    visit.playFrom(1, 7);
    await settle();
    audio().finish();
    await settle();
    expect(visit.snapshot()).toMatchObject({ surah: 2, reader: "husary", shuffle: "off" });
    // A surah the reader chose is not undone: previous starts it over.
    visit.setShuffle("all");
    visit.tune(9);
    visit.skipSurah(-1);
    expect(visit.snapshot()).toMatchObject({ surah: 9, ayah: 1 });
  });

  it("recites the same surah again from its start in another voice, and past the last surah", async () => {
    const player = new Player(whole, 114);
    player.tune(114);
    player.skip(5);
    player.setShuffle("reciter");
    await settle();
    const { reader } = player.snapshot();
    expect(player.snapshot()).toMatchObject({ surah: 114, ayah: 6 });
    expect(reader).not.toBe("husary");
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 114, ayah: 1, phase: "playing" });
    expect(player.snapshot().reader).not.toBe(reader);
  });

  it("never reports a new ayah on the page of the one before", async () => {
    const player = new Player(catalog, 1);
    player.playFrom(1, 1);
    expect(player.snapshot().page).toBe(1);
    // The page the mushaf knows goes in with the ayah.
    player.playFrom(2, 255, 42);
    expect(player.snapshot()).toMatchObject({ surah: 2, ayah: 255, page: 42 });
    player.playFrom(1, 1);
    // Looked up: unknown until the index answers, never page 1.
    player.playFrom(2, 256);
    expect(player.snapshot()).toMatchObject({ ayah: 256, page: undefined });
    await settle();
    expect(player.snapshot().page).toBe(42);
    // Once read, the index answers at once.
    player.playFrom(2, 255);
    expect(player.snapshot().page).toBe(42);
  });

  it("leaves the page unknown when the index cannot be read, and asks again at the next ayah", async () => {
    lookup.mockRejectedValueOnce(new Error("offline"));
    const player = new Player(catalog, 1);
    player.playFrom(2, 255);
    await settle();
    expect(player.snapshot().page).toBeUndefined();
    player.playFrom(2, 256);
    await settle();
    expect(player.snapshot().page).toBe(42);
    expect(lookup).toHaveBeenCalledTimes(2);
  });

  it("ends a recitation with its timer and its audio, and a new one starts without an expired timer", async () => {
    const player = new Player(catalog, 1);
    player.playFrom(1, 1);
    await settle();
    player.setTimer(Date.now() - 1);
    player.end();
    expect(player.snapshot()).toMatchObject({ phase: "paused", timer: "off" });
    expect(audio().src).toBe("");
    expect(audio().paused).toBe(true);

    player.setTimer(Date.now() - 1);
    player.playFrom(1, 1);
    await settle();
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ ayah: 2, phase: "playing", timer: "off" });
  });
});
