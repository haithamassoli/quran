import { afterEach, beforeEach, expect, it, vi } from "vitest";
import type { Catalog } from "../types";

// The hook outside React: its state and refs stay between two calls, and an effect runs once, at the first.
const hook = vi.hoisted(() => ({ slots: [] as unknown[], at: 0, left: [] as (() => void)[] }));
vi.mock("react", () => {
  const slot = <T>(first: () => T) => {
    const i = hook.at++;
    if (!(i in hook.slots)) hook.slots[i] = first();
    return i;
  };
  return {
    useRef: (value: unknown) => hook.slots[slot(() => ({ current: value }))],
    useCallback: (callback: unknown) => hook.slots[slot(() => callback)],
    useState: (value: unknown) => {
      const i = slot(() => value);
      return [hook.slots[i], (next: unknown) => (hook.slots[i] = next)];
    },
    useEffect: (effect: () => (() => void) | undefined) => {
      slot(() => {
        const leave = effect();
        if (leave) hook.left.push(leave);
        return true;
      });
    },
  };
});

const device = vi.hoisted(() => ({ kind: "surah", local: undefined as Blob | undefined }));
vi.mock("../listening/audio", () => ({
  allowSound() {},
  downloadComplete: async () => false,
  hasDownload: async () => false,
  reciterKind: () => device.kind,
  savedClip: async () => undefined,
  savedSurahFile: async () => device.local,
  seekTo: async (element: { currentTime: number }, seconds: number) => {
    element.currentTime = seconds;
  },
  // Ayahs of ten seconds.
  surahTiming: async () => [1, 2, 3].map((n) => ({ start: (n - 1) * 10_000, end: n * 10_000 })),
}));

const { useRepeat } = await import("./repeat");

/** An element that loads at once, [read] seconds of each recording, and sounds unless the connection is [lost]. */
class Sound {
  static all: Sound[] = [];
  static read = 25;
  static lost = false;
  /** What it was asked to load, in order. */
  loads: string[] = [];
  paused = true;
  ended = false;
  error: unknown = null;
  currentTime = 0;
  onplay?: (() => void) | null;
  onerror?: (() => void) | null;
  ontimeupdate?: (() => void) | null;
  private url = "";
  constructor() {
    Sound.all.push(this);
  }
  get src() {
    return this.url;
  }
  set src(url: string) {
    this.url = url;
    this.currentTime = 0;
    this.loads.push(url);
  }
  get buffered() {
    return { length: 1, start: () => 0, end: () => Sound.read };
  }
  play() {
    this.paused = false;
    this.onplay?.();
    return Sound.lost ? new Promise<void>(() => {}) : Promise.resolve();
  }
  pause() {
    this.paused = true;
  }
  load() {}
  removeAttribute() {
    this.url = "";
  }
}

const props = {
  catalog: { surahs: [{ surah: 1, name: "نموذج", count: 3 }] } as unknown as Catalog,
  passage: { surah: 1, fromAyah: 1, toAyah: 3 },
  reader: "raad-kurdi",
  each: 2,
  rounds: 1,
  gap: 1,
};
function repeat() {
  hook.at = 0;
  // biome-ignore lint/correctness/useHookAtTopLevel: a call is a render here, as the mock of React above keeps it.
  return useRepeat(props);
}
/** What was begun is through: promises alone, no time passes. */
const settle = () => vi.advanceTimersByTimeAsync(0);
const sound = () => Sound.all.at(-1) as Sound;
let hide = () => {};

beforeEach(async () => {
  Object.assign(hook, { slots: [], left: [] });
  Object.assign(device, { kind: "surah", local: undefined });
  props.reader = "raad-kurdi";
  Object.assign(Sound, { all: [], read: 25, lost: false });
  vi.useFakeTimers();
  vi.stubGlobal("Audio", Sound);
  vi.stubGlobal("window", globalThis);
  vi.stubGlobal("document", {
    hidden: true,
    addEventListener: (_: string, listener: () => void) => (hide = listener),
    removeEventListener() {},
  });
  repeat();
  await settle();
  repeat().begin();
  await settle();
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

it("goes on after a pause, at another ayah too, with the file that was read", async () => {
  repeat().toggle();
  expect(repeat().phase).toBe("paused");
  expect(sound().paused).toBe(true);
  repeat().toggle();
  await settle();
  repeat().toggle();
  repeat().skip(1);
  repeat().toggle();
  await settle();
  expect(repeat().phase).toBe("playing");
  expect(sound().currentTime).toBe(10);
  expect(sound().paused).toBe(false);
  expect(Sound.all).toHaveLength(1);
  expect(sound().loads).toHaveLength(1);
});

it("loads an ayah's own file once for its repetitions and the pauses between", async () => {
  repeat().edit();
  Object.assign(device, { kind: "ayah" });
  props.reader = "husary";
  repeat();
  await settle();
  repeat().begin();
  await settle();
  repeat().toggle();
  sound().currentTime = 7;
  repeat().toggle();
  await settle();
  expect(sound().currentTime).toBe(0);
  expect(sound().loads).toHaveLength(1);
  repeat().skip(1);
  await settle();
  expect(sound().loads).toHaveLength(2);
});

it.each([
  ["the passage is changed", () => repeat().edit()],
  ["the screen is closed", () => hook.left.at(-1)?.()],
  ["the page is left", () => hide()],
  ["it rested for long", () => vi.advanceTimersByTime(10 * 60_000)],
])("lets go of the file when %s", async (_, leave) => {
  const revoke = vi.spyOn(URL, "revokeObjectURL");
  repeat().edit();
  device.local = new Blob(["a downloaded surah"]);
  repeat().begin();
  await settle();
  repeat().toggle();
  expect(sound().src).toMatch(/^blob:/);
  expect(revoke).not.toHaveBeenCalled();
  leave();
  expect(sound().src).toBe("");
  expect(revoke).toHaveBeenCalledOnce();
});

it("goes on with a new file after a long rest", async () => {
  repeat().toggle();
  vi.advanceTimersByTime(10 * 60_000);
  expect(repeat().phase).toBe("paused");
  repeat().toggle();
  await settle();
  expect(repeat().phase).toBe("playing");
  expect(Sound.all).toHaveLength(2);
});

it("stays silent in a pause when the keys of the system play it", () => {
  repeat().toggle();
  void sound().play();
  expect(sound().paused).toBe(true);
  expect(repeat().phase).toBe("paused");
});

it("loads a file lost in the pause once more, in the same element, then says that it failed", async () => {
  repeat().toggle();
  Sound.lost = true;
  repeat().toggle();
  await settle();
  expect(sound().loads).toHaveLength(1);
  await vi.advanceTimersByTimeAsync(10_000);
  expect(sound().loads).toHaveLength(2);
  expect(repeat().phase).toBe("playing");
  sound().onerror?.();
  expect(repeat().phase).toBe("error");
  expect(Sound.all).toHaveLength(1);
});

it("does not take a kept file that is heard for lost", async () => {
  repeat().toggle();
  repeat().toggle();
  await settle();
  for (let second = 1; second < 10; second++) {
    await vi.advanceTimersByTimeAsync(9_000);
    sound().currentTime = second;
    sound().ontimeupdate?.();
  }
  expect(sound().loads).toHaveLength(1);
});

it("asks at once for an ayah of which the kept file has nothing", async () => {
  Sound.read = 5;
  repeat().toggle();
  repeat().skip(1);
  repeat().toggle();
  await settle();
  expect(sound().loads).toHaveLength(2);
  expect(sound().currentTime).toBe(10);
});
