import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  type AyahSpan,
  excerptCatalog,
  listeningRepeat,
  listSurahs,
  surahAudioUrl,
} from "@/lib/quran";
import type { Catalog } from "../types";

// The player reads its preferences, the page index and the recordings through these; the tests keep them in memory.
const stored = new Map<string, string>();
vi.mock("../settings", () => ({
  recall: (key: string) => stored.get(key) ?? null,
  remember: (key: string, value: string) => stored.set(key, value),
}));
const lookup = vi.fn();
vi.mock("../data", () => ({ readData: () => lookup() }));
/** A clip that is still arriving (arriving.ts), as far as a test lets it. */
class FakeArriving {
  static made: FakeArriving[] = [];
  open = () => "blob:arriving";
  state = "arriving";
  stopped = false;
  held = false;
  arrive = () => {};
  give = () => {};
  whole = new Promise<Blob>((resolve, reject) => {
    this.arrive = () => {
      this.state = "whole";
      resolve(new Blob(["whole"]));
    };
    this.give = () => {
      this.state = "failed";
      reject(new Error("Missing recording"));
    };
  });
  pace: number;
  constructor(audio: FakeAudio) {
    this.pace = audio.defaultPlaybackRate;
    FakeArriving.made.push(this);
  }
  hasStart = true;
  ranOut() {
    this.held = true;
  }
  stop() {
    this.stopped = true;
  }
}
vi.mock("./arriving", () => ({ ArrivingClip: FakeArriving }));
/** Whether the clips are fetched on the way, as on a slow link, or were kept on the device. */
let fetched = false;
/** The surah files on the device. */
const downloaded = new Set<number>();
/** The ayahs asked for ahead. */
const ahead: string[] = [];
vi.mock("./audio", async () => ({
  allowSound: (await vi.importActual<typeof import("./audio")>("./audio")).allowSound,
  audioClip: async (_reader: string, url: string) => {
    ahead.push(url.slice(-10, -4));
    return new Blob(["clip"]);
  },
  awaitedClip: async (_reader: string, _url: string, audio: FakeAudio) =>
    fetched ? new FakeArriving(audio) : new Blob(["clip"]),
  // A draw may fall on a reciter of either kind.
  reciterKind: (await vi.importActual<typeof import("./audio")>("./audio")).reciterKind,
  savedSurahFile: async (_reader: string, surah: number) =>
    downloaded.has(surah) ? new Blob(["file"]) : undefined,
  seekTo: async (audio: FakeAudio, seconds: number) => {
    audio.currentTime = seconds;
  },
  surahTiming: (_reader: string, surah: number, count: number) => {
    timed.push(surah);
    return timing(count);
  },
}));

const evenly = async (count: number): Promise<AyahSpan[]> =>
  Array.from({ length: count }, (_, i) => ({ start: i * 1000, end: (i + 1) * 1000 }));
/** The timings of any surah file, and the surahs they were asked for. */
let timing = evenly;
const timed: number[] = [];

/** Just enough of an audio element: it plays at once and ends when a test says so. */
class FakeAudio {
  static made: FakeAudio[] = [];
  /** Whether a place it is sent to loads. */
  static loads = true;
  src = "";
  readonly NETWORK_IDLE = 1;
  networkState = 2;
  seeking = false;
  onseeked: (() => void) | null = null;
  set onsuspend(done: () => void) {
    if (FakeAudio.loads) queueMicrotask(() => this.rest(done));
  }
  /** The browser stops reading. */
  rest(done = this.onseeked) {
    this.networkState = this.NETWORK_IDLE;
    done?.();
  }
  paused = true;
  ended = false;
  playbackRate = 1;
  defaultPlaybackRate = 1;
  preservesPitch = true;
  currentTime = 0;
  duration = Number.NaN;
  preload = "auto";
  /** What is here of it, in seconds: up to [arrived], but for a [gap]. */
  arrived = 0;
  gap?: [number, number];
  played = false;
  get buffered() {
    const { arrived, gap } = this;
    const ranges = gap
      ? [
          [0, gap[0]],
          [gap[1], arrived],
        ]
      : arrived
        ? [[0, arrived]]
        : [];
    return {
      length: ranges.length,
      start: (i: number) => ranges[i]?.[0] ?? 0,
      end: (i: number) => ranges[i]?.[1] ?? 0,
    };
  }
  error: unknown = null;
  onended: (() => void) | null = null;
  onerror: (() => void) | null = null;
  onpause: (() => void) | null = null;
  ontimeupdate: (() => void) | null = null;
  onwaiting: (() => void) | null = null;
  onplaying: (() => void) | null = null;
  constructor() {
    FakeAudio.made.push(this);
  }
  /** Whether a tap still counts, and whether one has allowed this element: WebKit keeps the second for good. */
  static tapped = true;
  allowed = false;
  async play() {
    this.played = true;
    this.paused = false;
    this.allowed ||= FakeAudio.tapped;
    // WebKit neither starts nor refuses one that no tap allowed when its time was placed inside the file.
    if (!this.allowed && this.currentTime > 0) await new Promise(() => {});
  }
  pause() {
    this.paused = true;
  }
  removeAttribute(name: string) {
    if (name === "src") this.src = "";
  }
  load() {
    this.allowed ||= FakeAudio.tapped;
  }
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
let opensBefore: number;
const settle = () => new Promise((resolve) => setTimeout(resolve, 0));
const audio = () => {
  const element = FakeAudio.made.at(-1);
  if (!element) throw new Error("No audio element");
  return element;
};

beforeEach(async () => {
  vi.resetModules();
  ({ Player } = await import("./player"));
  ({ opensBefore } = await import("./next-surah"));
  stored.clear();
  timing = evenly;
  FakeAudio.made = [];
  FakeAudio.loads = true;
  FakeAudio.tapped = true;
  FakeArriving.made = [];
  fetched = false;
  ahead.length = 0;
  downloaded.clear();
  lookup.mockReset();
  lookup.mockResolvedValue([
    { key: 2255, page: 42 },
    { key: 2256, page: 42 },
    { key: 2001, page: 2 },
  ]);
  vi.stubGlobal("Audio", FakeAudio);
  vi.stubGlobal("window", globalThis);
});
afterEach(() => {
  vi.unstubAllGlobals();
});

/** Lets the voice run on to [ms] of its file. */
const reach = (ms: number) => {
  audio().currentTime = ms / 1000;
  audio().ontimeupdate?.();
};
/** One whose reciter goes back: an ayah is recited again after the one that follows it. */
function repeating() {
  const found = excerptCatalog().find(({ ayahs }) =>
    ayahs.some((ayah, i) => i > 0 && ayah <= (ayahs[i - 1] ?? 0)),
  );
  if (!found) throw new Error("No excerpt repeats an ayah");
  const back = found.ayahs.findIndex((ayah, i) => i > 0 && ayah <= (found.ayahs[i - 1] ?? 0));
  return { excerpt: found, back };
}

describe("a voice that starts later than its tap counts", () => {
  it("is heard from an ayah inside the surah when the timings take long", async () => {
    let arrive = () => {};
    timing = (count) =>
      new Promise((resolve) => {
        arrive = () => resolve(evenly(count));
      });
    const player = new Player(whole, 1);
    player.setReader("maher-muaiqly");
    player.playFrom(36, 40);
    await settle();
    FakeAudio.tapped = false;
    arrive();
    await settle();
    expect(audio().currentTime).toBe(39);
    expect(player.snapshot().phase).toBe("playing");
  });
});

describe("an ayah heard while it arrives", () => {
  const arriving = () => {
    const clip = FakeArriving.made.at(-1);
    if (!clip) throw new Error("Nothing arrives");
    return clip;
  };
  const start = async () => {
    fetched = true;
    vi.stubGlobal("caches", {});
    const player = new Player(whole, 1);
    player.playFrom(2, 282);
    await settle();
    expect(player.snapshot().phase).toBe("playing");
    return player;
  };

  it("waits where the sound ran out, says so, and goes on in the same ayah", async () => {
    const player = await start();
    audio().currentTime = 40;
    audio().onwaiting?.();
    expect(arriving().held).toBe(true);
    expect(player.snapshot()).toMatchObject({ ayah: 282, phase: "loading" });
    audio().onplaying?.();
    expect(player.snapshot()).toMatchObject({ ayah: 282, phase: "playing" });
    expect(audio().currentTime).toBe(40);
    // The next ayah is asked for once this one no longer needs the connection, also when a repeat changes what is next.
    player.setRepeat(listeningRepeat("passage", 2, 282, 2, 283, 2));
    await settle();
    expect(ahead).toEqual([]);
    arriving().arrive();
    await settle();
    expect(ahead).toEqual(["002283"]);
  });

  it("is heard as far as it came when the connection is given up, and then fails", async () => {
    const player = await start();
    arriving().give();
    await settle();
    expect(player.snapshot().phase).toBe("playing");
    audio().onwaiting?.();
    expect(player.snapshot()).toMatchObject({ ayah: 282, phase: "error" });
    player.play();
    await settle();
    expect(FakeArriving.made).toHaveLength(2);

    // While the voice waits it fails at once.
    audio().onwaiting?.();
    arriving().give();
    await settle();
    expect(player.snapshot()).toMatchObject({ ayah: 282, phase: "error" });
  });

  it("goes on arriving in a pause, and stops with the recitation or another ayah", async () => {
    const player = await start();
    player.pause();
    player.play();
    await settle();
    expect(FakeArriving.made).toHaveLength(1);
    expect(arriving().stopped).toBe(false);
    // One that failed meanwhile is asked for again.
    player.pause();
    arriving().give();
    player.play();
    await settle();
    expect(FakeArriving.made).toHaveLength(2);
    expect(player.snapshot().phase).toBe("playing");
    player.skip(1);
    await settle();
    expect(FakeArriving.made.map(({ stopped }) => stopped)).toEqual([true, true, false]);
    player.end();
    expect(arriving().stopped).toBe(true);
  });

  it("is let go of when another ayah was chosen before it was in the element", async () => {
    fetched = true;
    const player = new Player(whole, 1);
    player.playFrom(2, 282);
    player.playFrom(2, 283);
    await settle();
    expect(FakeArriving.made.map(({ stopped }) => stopped)).toEqual([true, false]);
  });

  it("is asked for at the pace of the listener, on which its start depends", async () => {
    fetched = true;
    const player = new Player(whole, 1);
    player.setSpeed(2);
    player.playFrom(2, 282);
    await settle();
    expect(FakeArriving.made.map(({ pace }) => pace)).toEqual([2]);
  });

  it("is played whole, from the same word, where the element cannot play it on the way", async () => {
    const player = await start();
    audio().currentTime = 40;
    audio().error = "decode";
    audio().onerror?.();
    expect(player.snapshot().phase).toBe("loading");
    arriving().arrive();
    await settle();
    expect(player.snapshot()).toMatchObject({ ayah: 282, phase: "playing" });
    expect(audio().src).not.toBe("blob:arriving");
    expect(audio().currentTime).toBe(40);
  });

  it("fails when the element cannot play it on the way and the rest never comes", async () => {
    const player = await start();
    audio().error = "decode";
    audio().onerror?.();
    arriving().give();
    await settle();
    expect(player.snapshot()).toMatchObject({ ayah: 282, phase: "error" });
    expect(FakeArriving.made).toHaveLength(1);
  });

  it("starts over on the way, but waits for the whole of it when the element dropped its start", async () => {
    const player = await start();
    audio().currentTime = 200;
    player.listenFrom(282);
    await settle();
    expect(audio()).toMatchObject({ src: "blob:arriving", currentTime: 0 });
    expect(player.snapshot().phase).toBe("playing");
    arriving().hasStart = false;
    player.listenFrom(282);
    await settle();
    expect(player.snapshot().phase).toBe("loading");
    arriving().arrive();
    await settle();
    expect(player.snapshot().phase).toBe("playing");
    expect(audio().src).not.toBe("blob:arriving");
  });

  it("is heard again from the whole of it", async () => {
    const player = await start();
    player.setRepeat(listeningRepeat("ayah", 2, 282, 2, 282, 3));
    arriving().arrive();
    await settle();
    expect(ahead).toEqual([]);
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ ayah: 282, phase: "playing" });
    expect(FakeArriving.made).toHaveLength(1);
    expect(audio().src).not.toBe("blob:arriving");
  });
});

describe("a link that waits", () => {
  it("is the reader's own once played, in its order, and stops before a surah its voice lacks", async () => {
    stored.set("listening-shuffle", "surah");
    const player = new Player(whole, 1);
    player.cue(25, 77, "saleh-talib");
    player.play();
    await settle();
    expect(player.upcoming().stop).toBe(true);
    const again = new Player(whole, 1).snapshot();
    expect(again).toMatchObject({ reader: "saleh-talib", surah: 25, ayah: 77, shuffle: "off" });
  });

  it("leaves what the reader left to an excerpt heard instead, and is theirs after a step", async () => {
    stored.set("listening-reader", "husary");
    stored.set("listening-surah", "2");
    stored.set("listening-ayah-2", "255");
    stored.set("listening-shuffle", "surah");
    const player = new Player(whole, 1);
    player.cue(2, 10, "alafasy");
    const [excerpt] = excerptCatalog();
    if (!excerpt) throw new Error("No excerpt");
    player.playExcerpt(excerpt);
    await settle();
    player.end();
    const own = { reader: "husary", surah: 2, ayah: 255, shuffle: "surah" };
    expect(player.snapshot()).toMatchObject(own);
    expect(new Player(whole, 1).snapshot()).toMatchObject(own);

    // Another voice is the reader's choice, the ayah of the link still is not.
    player.cue(2, 10);
    player.setReader("alafasy");
    expect(player.snapshot()).toMatchObject({ reader: "alafasy", ayah: 10 });
    expect(new Player(whole, 1).snapshot()).toMatchObject({ ...own, reader: "alafasy" });
    player.skip(1);
    expect(new Player(whole, 1).snapshot()).toMatchObject({ reader: "alafasy", ayah: 11 });
  });
});

describe("a voice with only some surahs", () => {
  // Saleh Al Talib recorded 1, 25, 34, 38 and 39 before others.
  const partial = "saleh-talib";

  it("starts at the next surah it has when chosen, where that was left, and starts nothing when paused", async () => {
    stored.set("listening-ayah-25", "40");
    const player = new Player(whole, 1);
    player.tune(5);
    await settle();
    const seen: string[] = [];
    player.subscribe(() => seen.push(`${player.snapshot().reader} ${player.snapshot().surah}`));
    player.setReader(partial);
    await settle();
    expect(player.snapshot()).toMatchObject({
      reader: partial,
      surah: 25,
      ayah: 40,
      phase: "playing",
    });
    // The surah that was heard never sounds in the new voice.
    expect(new Set(seen)).toEqual(new Set([`${partial} 25`]));
    player.pause();
    player.setReader("husary");
    player.playFrom(24, 1);
    player.pause();
    player.setReader(partial);
    expect(player.snapshot()).toMatchObject({ surah: 25, phase: "paused" });
  });

  it("skips and goes on by its own surahs", async () => {
    stored.set("listening-reader", partial);
    const player = new Player(whole, 1);
    player.tune(25);
    await settle();
    player.skipSurah(1);
    expect(player.snapshot().surah).toBe(34);
    player.skipSurah(-1);
    expect(player.snapshot().surah).toBe(25);
    player.skip(76);
    await settle();
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 34, phase: "playing" });
  });

  it("repairs a saved surah it does not have, paused", () => {
    stored.set("listening-reader", partial);
    stored.set("listening-surah", "30");
    stored.set("listening-ayah-34", "9");
    expect(new Player(whole, 1).snapshot()).toMatchObject({ surah: 34, ayah: 9, phase: "paused" });
  });

  it("gives way where an ayah is asked for, and stops in the mushaf before a surah it lacks", async () => {
    stored.set("listening-reader", partial);
    const player = new Player(whole, 1);
    player.playFrom(25, 77);
    await settle();
    expect(player.upcoming()).toMatchObject({ surah: 25, ayah: 1, stop: true });
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ reader: partial, surah: 25, phase: "paused" });
    player.playFrom(2, 255);
    expect(player.snapshot()).toMatchObject({ reader: "husary", surah: 2, ayah: 255 });
  });
});

describe("a selected recitation", () => {
  it("goes by its marks, so an ayah recited again is heard twice, and keeps the reader's own place", async () => {
    const { excerpt, back } = repeating();
    const player = new Player(whole, 2);
    player.tune(2);
    player.skip(254);
    await settle();
    const before = new Map(stored);
    player.playExcerpt(excerpt);
    await settle();
    expect(audio().src).toBe(excerpt.url);
    const heard: number[] = [];
    for (const start of excerpt.starts) {
      reach(start);
      heard.push(player.snapshot().ayah);
    }
    expect(heard).toEqual(excerpt.ayahs);
    player.skip(back - (player.snapshot().excerpt?.mark ?? 0));
    expect(player.snapshot()).toMatchObject({
      surah: excerpt.surah,
      ayah: excerpt.ayahs[back],
      excerpt: { mark: back },
    });
    expect(stored).toEqual(before);

    // Its own voice is a choice too: it leads back.
    player.setReader("husary");
    expect(player.snapshot()).toMatchObject({ surah: 2, ayah: 255, reader: "husary" });
    expect(player.snapshot().excerpt).toBeUndefined();
    player.playExcerpt(excerpt);
    player.end();
    expect(player.snapshot()).toMatchObject({ surah: 2, ayah: 255, phase: "paused" });
  });

  it("is followed by the next one of the list, and the last stops at its beginning", async () => {
    const all = excerptCatalog();
    const [first, second] = all;
    const last = all.at(-1);
    if (!first || !second || !last) throw new Error("No excerpts");
    const player = new Player(whole, 1);
    player.playExcerpt(first);
    await settle();
    reach(first.starts.at(-1) ?? 0);
    player.skip(first.ayahs.length - 1 - (player.snapshot().excerpt?.mark ?? 0));
    await settle();
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({
      phase: "playing",
      excerpt: { info: { id: second.id }, mark: 0 },
    });
    player.skipSurah(-1);
    expect(player.snapshot().excerpt?.info.id).toBe(first.id);

    player.playExcerpt(last);
    player.skip(last.ayahs.length - 1);
    await settle();
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({
      phase: "paused",
      excerpt: { info: { id: last.id }, mark: 0 },
    });
  });

  it("stops at its end or after the mark being heard, as the timer says", async () => {
    const { excerpt } = repeating();
    const player = new Player(whole, 1);
    player.playExcerpt(excerpt);
    await settle();
    player.setTimer(Date.now() - 1);
    reach(excerpt.starts[1] ?? 0);
    expect(player.snapshot()).toMatchObject({
      phase: "paused",
      timer: "off",
      excerpt: { mark: 1 },
    });
    player.setTimer("end");
    player.skip(excerpt.ayahs.length - 2);
    player.play();
    await settle();
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({
      phase: "paused",
      timer: "off",
      excerpt: { info: { id: excerpt.id }, mark: 0 },
    });
  });

  it("loads its stream anew if that broke in a pause, and nothing once it was ended", async () => {
    const [excerpt] = excerptCatalog();
    if (!excerpt) throw new Error("No excerpt");
    const player = new Player(whole, 1);
    player.playExcerpt(excerpt);
    await settle();
    player.pause();
    audio().error = new Error("Disconnected");
    audio().src = "";
    player.play();
    await settle();
    expect(audio().src).toBe(excerpt.url);
    player.end();
    player.playExcerpt(excerpt);
    player.end();
    await settle();
    expect(audio().src).toBe("");
  });

  it("leaves a recitation through the mushaf one that stops at a gap", async () => {
    stored.set("listening-reader", "saleh-talib");
    const [excerpt] = excerptCatalog();
    if (!excerpt) throw new Error("No excerpt");
    const player = new Player(whole, 25);
    player.playFrom(25, 77);
    player.playExcerpt(excerpt);
    player.setReader("saleh-talib");
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 25, ayah: 77, phase: "playing" });
    expect(player.upcoming().stop).toBe(true);
  });

  it("tries the same mark again after its stream failed", async () => {
    const { excerpt } = repeating();
    const player = new Player(whole, 1);
    player.playExcerpt(excerpt);
    player.skip(1);
    await settle();
    audio().onerror?.();
    expect(player.snapshot()).toMatchObject({ phase: "error", excerpt: { mark: 1 } });
    player.play();
    await settle();
    expect(player.snapshot()).toMatchObject({ phase: "playing", excerpt: { mark: 1 } });
    expect(audio().src).toBe(excerpt.url);
  });
});

describe("a repeat", () => {
  // One file per surah, one second an ayah.
  const surahFiles = "maher-muaiqly";

  it("goes back in the same file, past an ayah that shares its stretch, and then stops and says so", async () => {
    // Ayah 3 has no time of its own, and the stretch it shares with ayah 2 is short.
    timing = async (count) => {
      const spans = await evenly(count);
      const shared = { start: 1000, end: 1400 };
      return spans.with(1, shared).with(2, shared);
    };
    stored.set("listening-reader", surahFiles);
    const player = new Player(whole, 1);
    player.playFrom(1, 2);
    await settle();
    audio().src = "still loaded";
    const passage = listeningRepeat("passage", 1, 2, 1, 3, 2);
    player.setRepeat(passage);
    // Asked for within it, the voice is not moved.
    reach(1200);
    expect(player.snapshot()).toMatchObject({ ayah: 2, repeat: { round: 1 }, phase: "playing" });
    reach(1390);
    await settle();
    expect(player.snapshot()).toMatchObject({ ayah: 2, repeat: { round: 2 }, phase: "playing" });
    expect(audio()).toMatchObject({ currentTime: 1, src: "still loaded", paused: false });
    player.setTimer("end");
    reach(1390);
    await settle();
    expect(player.snapshot()).toMatchObject({
      ayah: 2,
      phase: "paused",
      timer: "off",
      repeat: undefined,
      repeated: { fromAyah: 2, toAyah: 3 },
    });
    expect(audio().paused).toBe(true);

    const { repeated } = player.snapshot();
    if (repeated) player.repeatAgain(repeated);
    await settle();
    expect(player.snapshot()).toMatchObject({
      ayah: 2,
      phase: "playing",
      repeat: { round: 1, times: 2 },
      repeated: undefined,
    });
  });

  it("goes before the order of the surahs and a draw, and leaves the surah where it is", async () => {
    stored.set("listening-shuffle", "all");
    const player = new Player(whole, 112);
    player.tune(112);
    player.skip(3);
    await settle();
    player.setRepeat(listeningRepeat("surah", 112, 1, 112, 4, 0));
    const { reader } = player.snapshot();
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 112, ayah: 1, reader, phase: "playing" });
    expect(player.snapshot().repeat?.round).toBe(2);
  });

  it("waits with the voice when a timer stops it, and is not called complete", async () => {
    const player = new Player(whole, 1);
    player.playFrom(1, 1);
    await settle();
    player.setRepeat(listeningRepeat("ayah", 1, 1, 1, 1, 3));
    player.setTimer(Date.now() - 1);
    audio().finish();
    await settle();
    expect(player.snapshot()).toMatchObject({ phase: "paused", timer: "off", ayah: 1 });
    expect(player.snapshot().repeat?.round).toBe(2);
    expect(player.snapshot().repeated).toBeUndefined();
  });

  it("goes along with a step, keeps the steps in a passage, and ends where the reader leaves it", async () => {
    const player = new Player(whole, 18);
    player.playFrom(18, 54);
    player.setRepeat(listeningRepeat("ayah", 18, 54, 18, 54, 3));
    player.skip(1);
    expect(player.snapshot().repeat).toMatchObject({ fromAyah: 55, toAyah: 55 });
    // From outside, the voice goes to the passage.
    player.setRepeat(listeningRepeat("passage", 18, 60, 18, 62, 3));
    expect(player.snapshot()).toMatchObject({ ayah: 60, phase: "loading" });
    player.skip(-1);
    expect(player.snapshot().ayah).toBe(60);
    player.setReader("alafasy");
    expect(player.snapshot().repeat).toMatchObject({ fromAyah: 60, toAyah: 62 });
    player.skipSurah(1);
    expect(player.snapshot()).toMatchObject({ surah: 19, repeat: undefined });

    // Another surah asked for ends it, on the page that is repeated too.
    const page = listeningRepeat("page", 112, 1, 114, 6, 2);
    for (const leave of [() => player.tune(113), () => player.playFrom(113, 1)]) {
      player.playFrom(112, 1);
      player.setRepeat(page);
      leave();
      expect(player.snapshot()).toMatchObject({ surah: 113, repeat: undefined });
    }
    player.playFrom(19, 1);

    // An end of the recitation is an end of the repeat.
    player.setRepeat(listeningRepeat("surah", 19, 1, 19, 98, 2));
    player.end();
    expect(player.snapshot().repeat).toBeUndefined();
  });
});

describe("the next surah of a voice with a file per surah", () => {
  const url = (surah: number) => surahAudioUrl("maher-muaiqly", surah) ?? "";
  /** The element the reader started, and the ones that opened a surah ahead. */
  const heard = () => FakeAudio.made[0] as FakeAudio;
  const opened = () => FakeAudio.made.slice(1);
  /** To [left] seconds before the end of the file, all of it arrived. */
  const near = async (left: number) => {
    heard().currentTime = heard().duration - left;
    heard().ontimeupdate?.();
    await settle();
  };
  const end = async () => {
    await near(0.5);
    heard().finish();
  };
  /** Hears a surah whose ayahs take a second each, in a browser built on Chromium. */
  const hear = async (surah = 93, connection = {}, browser: object = { userAgentData: {} }) => {
    vi.stubGlobal("navigator", { ...browser, connection });
    stored.set("listening-reader", "maher-muaiqly");
    const player = new Player(whole, 1);
    player.playFrom(surah, 1);
    await settle();
    heard().duration = heard().arrived = whole.surahs[surah - 1]?.count ?? 0;
    return player;
  };

  it("is opened once, shortly before this one ends, and heard in the element the reader started", async () => {
    FakeAudio.loads = false;
    const player = await hear();
    await near(opensBefore + 0.5);
    expect(opened()).toHaveLength(0);
    // Some ayahs before the last one.
    await near(opensBefore - 0.5);
    await near(opensBefore - 1);
    // No more of it than the browser needs to begin, and no less: it still reads.
    opened()[0]?.onseeked?.();
    await settle();
    expect(opened()).toMatchObject([{ src: url(94), preload: "metadata" }]);
    await end();
    await settle();
    expect(player.snapshot()).toMatchObject({ surah: 94, ayah: 1, phase: "playing" });
    expect(heard()).toMatchObject({ src: url(94), paused: false });
    // Still read: the voice would wait for a request that an outage may have left without an answer.
    expect(opened()).toMatchObject([{ src: "", played: false }]);
  });

  it("is let go of once its beginning was read, and opened again after a pause", async () => {
    const player = await hear();
    await near(3);
    expect(opened()).toMatchObject([{ src: "", preload: "metadata" }]);
    await near(2.5);
    expect(opened()).toHaveLength(1);
    player.pause();
    player.play();
    await settle();
    await near(2);
    expect(opened()).toHaveLength(2);
  });

  it("is opened where the voice will go on in it, and as early at another speed", async () => {
    const player = await hear(92);
    stored.set("listening-ayah-93", "5");
    player.tune(92);
    player.setSpeed(2);
    await settle();
    await near(2 * opensBefore - 1);
    expect(opened()).toMatchObject([{ currentTime: 4 }]);
  });

  it("waits until the rest of this one has arrived", async () => {
    await hear();
    heard().arrived = 6;
    await near(4);
    expect(opened()).toHaveLength(0);
    heard().arrived = 11;
    // Its end is here, but not all that comes before it, as after a step back.
    heard().gap = [8.5, 9.5];
    await near(3);
    expect(opened()).toHaveLength(0);
    await near(1);
    expect(opened()).toHaveLength(1);
  });

  it("is left alone where the voice will not go on to it", async () => {
    const stays: Record<string, (player: InstanceType<typeof Player>) => void> = {
      "a repeated surah": (player) => player.setRepeat(listeningRepeat("surah", 93, 1, 93, 11, 0)),
      "a passage that ends sooner": (player) =>
        player.setRepeat(listeningRepeat("passage", 93, 1, 93, 9, 2)),
      "the end of the surah": (player) => player.setTimer("end"),
      "minutes that are over sooner": (player) => player.setTimer(Date.now() + 3_000),
    };
    for (const [why, choose] of Object.entries(stays)) {
      FakeAudio.made = [];
      const player = await hear();
      choose(player);
      await near(4);
      expect(opened(), why).toHaveLength(0);
      player.end();
    }
    // The timer goes on after the surah, and the repeated page into the next one.
    const goes: ((player: InstanceType<typeof Player>) => void)[] = [
      (player) => player.setTimer(Date.now() + 60_000),
      (player) => player.setRepeat(listeningRepeat("page", 93, 1, 94, 8, 2)),
    ];
    for (const choose of goes) {
      FakeAudio.made = [];
      const player = await hear();
      choose(player);
      await near(4);
      expect(opened()).toHaveLength(1);
      player.end();
    }
    // The last surah, and the last time of a page that began in the surah before.
    FakeAudio.made = [];
    await hear(114);
    await near(3);
    expect(opened()).toHaveLength(0);
    FakeAudio.made = [];
    (await hear(94)).setRepeat(listeningRepeat("page", 93, 1, 94, 8, 1));
    await near(3);
    expect(opened()).toHaveLength(0);
  });

  it("is not asked for when it is on the device or the browser saves data, nor in WebKit: its timings are", async () => {
    downloaded.add(94);
    await hear();
    await near(4);
    expect(opened()).toHaveLength(0);
    downloaded.clear();
    for (const [connection, browser] of [
      [{ saveData: true }, { userAgentData: {} }],
      // It would be fetched twice there.
      [{}, {}],
    ]) {
      FakeAudio.made = [];
      const player = await hear(93, connection, browser);
      await near(opensBefore + 0.5);
      timed.length = 0;
      await near(4);
      await near(3);
      expect(opened()).toHaveLength(0);
      expect(timed).toEqual([94]);
      await end();
      await settle();
      expect(player.snapshot()).toMatchObject({ surah: 94, ayah: 1, phase: "playing" });
      expect(heard().src).toBe(url(94));
    }
  });

  it("is let go of while it loads when the voice stops or goes elsewhere", async () => {
    FakeAudio.loads = false;
    const leave: ((player: InstanceType<typeof Player>) => void)[] = [
      (player) => player.pause(),
      (player) => player.skip(-3),
      (player) => player.tune(50),
      (player) => player.setReader("husary"),
      (player) => player.end(),
    ];
    for (const act of leave) {
      FakeAudio.made = [];
      const player = await hear();
      await near(3);
      expect(opened()).toMatchObject([{ src: url(94) }]);
      act(player);
      await settle();
      expect(opened()).toMatchObject([{ src: "" }]);
    }
  });

  it("is let go of when the voice went elsewhere while its timings were asked for", async () => {
    const player = await hear();
    let answer = () => {};
    const waits = new Promise<void>((resolve) => {
      answer = resolve;
    });
    timing = async (count) => {
      await waits;
      return evenly(count);
    };
    await near(4);
    player.end();
    answer();
    await settle();
    expect(opened()).toHaveLength(0);
  });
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
