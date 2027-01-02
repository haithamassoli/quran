import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { findProgram, firstProgram, programsOf, type RadioProgram } from "@/lib/quran/radio";

const stored = new Map<string, string>();
vi.mock("../settings", () => ({
  recall: (key: string) => stored.get(key) ?? null,
  remember: (key: string, value: string) => stored.set(key, value),
}));
vi.mock("./cover", () => ({ coverImage: () => "" }));

/** An element as far as the player uses one: it fetches while it has an address. */
class FakeMedia extends EventTarget {
  static sound: FakeMedia;
  src = "";
  currentTime = 0;
  duration = Number.NaN;
  paused = true;
  ended = false;
  error: { code: number } | null = null;
  /** How many connections were asked for. */
  opened = 0;
  constructor() {
    super();
    FakeMedia.sound = this;
  }
  play() {
    this.paused = false;
    this.opened++;
    return Promise.resolve();
  }
  pause() {
    this.paused = true;
    this.say("pause");
  }
  load() {
    this.currentTime = 0;
  }
  removeAttribute() {
    this.src = "";
  }
  canPlayType = () => "";
  say = (event: string) => this.dispatchEvent(new Event(event));
  fail(code: number) {
    this.error = { code };
    this.say("error");
  }
}

const network = 2;
const refused = 4;
const { RadioPlayer } = await import("./player");
const { radioTurn } = await import("./turn");

/** The radio with [program] heard, and the element it is heard from. */
function heard(program: RadioProgram = firstProgram()) {
  const radio = new RadioPlayer();
  radio.play(program);
  FakeMedia.sound.say("playing");
  return { radio, sound: FakeMedia.sound };
}

beforeEach(() => {
  vi.useFakeTimers();
  stored.clear();
  vi.stubGlobal("window", globalThis);
  vi.stubGlobal("navigator", { onLine: true });
  vi.stubGlobal("MediaError", { MEDIA_ERR_SRC_NOT_SUPPORTED: refused });
  vi.stubGlobal("Audio", FakeMedia);
  vi.stubGlobal("document", { createElement: () => new FakeMedia() });
});
afterEach(() => {
  radioTurn.end();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

it("closes the connection of a station with a pause, and opens a new one to go on", () => {
  const { radio, sound } = heard();
  radio.pause();
  expect(sound.src).toBe("");
  radio.play();
  expect(sound.src).toBe(firstProgram().url);
  expect(radio.snapshot()).toMatchObject({ playing: true, loading: true });
});

it("holds a recording at its place, and comes back to it after the recitation", () => {
  const part = programsOf("tabari")[3] as RadioProgram;
  const { radio, sound } = heard(part);
  sound.currentTime = 90;
  radio.pause();
  expect(sound.src).toBe(part.url);
  radio.play();
  expect(sound.opened).toBe(2);
  sound.say("playing");
  radioTurn.end();
  expect(sound.src).toBe("");
  radio.play();
  expect(sound.currentTime).toBe(90);
});

it("leaves what is paused silent when its connection breaks off or it is sought to its end", () => {
  const { radio, sound } = heard(programsOf("tabari")[0]);
  sound.currentTime = 12;
  radio.pause();
  sound.fail(network);
  vi.advanceTimersByTime(60_000);
  expect(sound.opened).toBe(1);
  expect(radio.snapshot()).toMatchObject({ playing: false, failure: undefined });
  radio.play();
  expect(sound.currentTime).toBe(12);
  sound.say("playing");
  radio.pause();
  sound.say("ended");
  expect(sound.opened).toBe(2);
  expect(radio.snapshot().playing).toBe(false);
});

it("asks again for what broke off, and says so once it has been gone for long", () => {
  const { radio, sound } = heard();
  sound.fail(network);
  expect(radio.snapshot()).toMatchObject({ playing: true, loading: true });
  vi.advanceTimersByTime(1000);
  expect(sound.opened).toBe(2);
  sound.say("playing");
  expect(radio.snapshot().loading).toBe(false);
  for (let i = 0; i < 8 && radio.snapshot().playing; i++) {
    sound.fail(network);
    vi.advanceTimersByTime(8000);
  }
  expect(radio.snapshot()).toMatchObject({ playing: false, failure: "connection" });
  expect(sound.src).toBe("");
});

it("takes a connection that brings nothing for lost", () => {
  const { sound } = heard();
  sound.say("waiting");
  vi.advanceTimersByTime(8000);
  sound.say("progress");
  vi.advanceTimersByTime(14_000);
  expect(sound.opened).toBe(1);
  vi.advanceTimersByTime(2000);
  expect(sound.opened).toBe(2);
});

/** The clock of [sound] comes to [seconds], and the browser says so. */
function reach(sound: FakeMedia, seconds: number) {
  sound.currentTime = seconds;
  sound.say("timeupdate");
}

it("asks again for a station that stands still while the browser says that it plays", () => {
  const { radio, sound } = heard();
  for (let i = 1; i < 20; i++) {
    reach(sound, i);
    vi.advanceTimersByTime(1000);
  }
  expect(radio.snapshot().loading).toBe(false);
  vi.advanceTimersByTime(2000);
  expect(radio.snapshot()).toMatchObject({ playing: true, loading: true });
  vi.advanceTimersByTime(1000);
  expect(sound.opened).toBe(2);
  // It is no better the next times.
  for (let i = 0; i < 12; i++) {
    if (sound.src) sound.say("playing");
    if (sound.src) reach(sound, 1);
    vi.advanceTimersByTime(4000);
  }
  expect(radio.snapshot()).toMatchObject({ playing: false, failure: "connection" });
});

it("does not start a slow station over that says it waits", () => {
  const { radio, sound } = heard();
  reach(sound, 20);
  const slow = () => {
    for (let i = 0; i < 12; i++) {
      vi.advanceTimersByTime(1000);
      sound.say("progress");
    }
    expect(sound.opened).toBe(1);
    sound.say("playing");
    expect(radio.snapshot()).toMatchObject({ playing: true, loading: false });
  };
  sound.say("waiting");
  slow();
  reach(sound, 21);
  sound.say("waiting");
  // The last word of the clock may come after it.
  sound.say("timeupdate");
  slow();
});

it("takes no pause for a lost connection", () => {
  const { radio, sound } = heard();
  reach(sound, 0);
  radio.pause();
  vi.advanceTimersByTime(60_000);
  expect(sound.opened).toBe(1);
  radio.play();
  sound.say("playing");
  reach(sound, 20);
  // The system's, before its event.
  sound.paused = true;
  vi.advanceTimersByTime(4000);
  expect(sound.opened).toBe(2);
  const held = heard(programsOf("tabari")[0]);
  reach(held.sound, 20);
  held.radio.pause();
  vi.advanceTimersByTime(60_000);
  expect(held.sound.src).not.toBe("");
});

it("raises no false alarm when the page is told late of the clock", () => {
  const { sound } = heard();
  reach(sound, 20);
  // In the background the clock moves on without a word.
  for (let i = 0; i < 10; i++) {
    sound.currentTime += 3;
    vi.advanceTimersByTime(3000);
  }
  expect(sound.opened).toBe(1);
  // The computer slept: a minute went by, and the sound had no time to go on.
  vi.setSystemTime(Date.now() + 60_000);
  vi.advanceTimersByTime(4000);
  expect(sound.opened).toBe(1);
  sound.currentTime += 1;
  vi.advanceTimersByTime(3000);
  expect(sound.opened).toBe(1);
  // It does not come back, and every timer is late.
  for (let i = 0; i < 4; i++) {
    vi.setSystemTime(Date.now() + 60_000);
    vi.advanceTimersByTime(3000);
  }
  expect(sound.opened).toBe(2);
});

it("gives up a connection that brings a little now and then and never sounds", () => {
  const { radio, sound } = heard();
  sound.say("waiting");
  for (let i = 0; i < 29; i++) {
    vi.advanceTimersByTime(1000);
    sound.say("progress");
  }
  expect(radio.snapshot().loading).toBe(true);
  vi.advanceTimersByTime(1000);
  expect(radio.snapshot()).toMatchObject({ playing: false, failure: "connection" });
  radio.play();
  sound.say("playing");
  vi.advanceTimersByTime(60_000);
  expect(radio.snapshot()).toMatchObject({ playing: true, loading: false });
});

it("leaves the system nothing to play once its picture is out of sight", () => {
  const { radio } = heard(programsOf("videos")[0]);
  expect(radioTurn.current()).toBe(radio);
  radio.leavePicture();
  expect(radioTurn.current()).toBeUndefined();
  expect(radio.snapshot().playing).toBe(false);
  const station = heard().radio;
  station.leavePicture();
  expect(radioTurn.current()).toBe(station);
});

it("plays on when a pause is taken back before its event comes", () => {
  const { radio, sound } = heard(programsOf("tabari")[0]);
  const said = vi.spyOn(sound, "say").mockReturnValue(true);
  radio.pause();
  radio.play();
  said.mockRestore();
  sound.say("pause");
  expect(radio.snapshot().playing).toBe(true);
  expect(sound.paused).toBe(false);
});

it("does not ask again for a station that is refused", () => {
  const radio = new RadioPlayer();
  radio.play();
  FakeMedia.sound.fail(refused);
  expect(radio.snapshot()).toMatchObject({ playing: false, failure: "unavailable" });
  vi.advanceTimersByTime(60_000);
  expect(FakeMedia.sound.opened).toBe(1);
});

it("says that the browser plays no channels instead of trying", () => {
  const radio = new RadioPlayer();
  radio.play(programsOf("channels")[0]);
  expect(radio.snapshot()).toMatchObject({ playing: false, failure: "unsupported" });
});

it("runs on into the next part of the tafsir, and offers next time what was heard last", () => {
  const [first, second] = programsOf("tabari") as [RadioProgram, RadioProgram];
  const { radio, sound } = heard(first);
  sound.ended = true;
  sound.say("pause");
  sound.say("ended");
  expect(radio.snapshot()).toMatchObject({ program: second, playing: true });
  sound.say("playing");
  expect(new RadioPlayer().snapshot().program).toBe(findProgram(second.id));
});

it("stops when the timer is over, through a change of station", () => {
  const { radio, sound } = heard();
  radio.setTimer(15);
  radio.step(1);
  sound.say("playing");
  vi.advanceTimersByTime(15 * 60_000);
  expect(radio.snapshot()).toMatchObject({ playing: false, timer: "off" });
  expect(sound.src).toBe("");
});

it("pauses when the system pauses it", () => {
  const { radio, sound } = heard();
  sound.pause();
  expect(radio.snapshot().playing).toBe(false);
  expect(sound.src).toBe("");
});
