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

/** Safari, with the service worker that ends its first request for a station (public/sw.js). */
const safari = (serviceWorker: object = { controller: {} }) =>
  vi.stubGlobal("navigator", { onLine: true, vendor: "Apple Computer, Inc.", serviceWorker });
const marked = (sound: FakeMedia) => sound.src.endsWith("#radio=station");
const mixed = programsOf("mix").find(({ id }) => id !== firstProgram().id) as RadioProgram;

it("marks the stations for the service worker in Safari, and nothing else", () => {
  expect(marked(heard(mixed).sound)).toBe(false);
  safari({ controller: null });
  expect(marked(heard(mixed).sound)).toBe(false);
  safari();
  expect(marked(heard(mixed).sound)).toBe(true);
  // Its host sends the listener on, where a service worker may not go.
  expect(marked(heard(firstProgram()).sound)).toBe(false);
  expect(marked(heard(programsOf("tabari")[0]).sound)).toBe(false);
});

it("goes the way without the service worker once a station failed with it", () => {
  safari();
  const radio = new RadioPlayer();
  radio.play(mixed);
  const sound = FakeMedia.sound;
  sound.fail(refused);
  expect(sound.src).toBe(mixed.url);
  expect(radio.snapshot()).toMatchObject({ playing: true, loading: true });
  // It is the station that refuses.
  sound.fail(refused);
  expect(radio.snapshot()).toMatchObject({ playing: false, failure: "unavailable" });
  expect(sound.opened).toBe(2);
});

it("does the same when no answer comes, or what came breaks off soon", () => {
  safari();
  const radio = new RadioPlayer();
  radio.play(mixed);
  vi.advanceTimersByTime(16_000);
  expect(FakeMedia.sound.src).toBe(mixed.url);
  const { sound } = heard(mixed);
  sound.fail(network);
  vi.advanceTimersByTime(1000);
  expect(sound.src).toBe(mixed.url);
  // One that was heard for long lost its network, and not because of this.
  const steady = heard(mixed).sound;
  vi.advanceTimersByTime(60_000);
  steady.fail(network);
  vi.advanceTimersByTime(1000);
  expect(marked(steady)).toBe(true);
});
