import { runInThisContext } from "node:vm";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ReaderBoot } from "./boot";
import { takeEarly } from "./data";
import { LINES_AFTER_MS } from "./late";

/** The images asked for, by their address; one given up has none any more. */
let images: { src: string; complete: boolean; fetchPriority?: RequestPriority }[];
const asked = () =>
  images
    .map(({ src }) => src.slice("/api/mushaf/".length))
    .filter(Boolean)
    .toSorted();
const line = (n: number) => `lines/1/${n}.png`;
const all = [1, 2, 3].map(line);
const ornament = "frames/green/surah.webp";

/** The paths asked for with fetch, the font of the page as `font`. */
let fetched: string[];
let stored: Record<string, string>;
let preloaded: string[];

let font: { answer: (response: Response) => void; fail: (reason: Error) => void };

beforeEach(async () => {
  vi.useFakeTimers();
  images = [];
  fetched = [];
  preloaded = [];
  stored = {};
  vi.stubGlobal("window", {});
  vi.stubGlobal("localStorage", { getItem: (name: string) => stored[name] ?? null });
  vi.stubGlobal("document", {
    querySelector: () => null,
    createElement: () => ({}),
    head: { append: ({ href }: { href: string }) => preloaded.push(href) },
  });
  vi.stubGlobal("matchMedia", () => ({ matches: false }));
  vi.stubGlobal(
    "Image",
    class {
      src = "";
      complete = false;
      constructor() {
        images.push(this);
      }
      removeAttribute(name: "src") {
        this[name] = "";
      }
    },
  );
  const host = new Promise<Response>((answer, fail) => {
    font = { answer, fail };
  });
  vi.stubGlobal("fetch", async (url: string) => {
    fetched.push(url.endsWith(".ttf") ? "font" : url);
    if (url.endsWith(".ttf")) return host;
    if (url.startsWith("/api/mushaf/search")) return Response.json({ ayahs: [{ page: 1 }] });
    if (url === "/api/mushaf/catalog")
      return Response.json({ surahs: [{ page: 1 }], juz: [{ page: 1 }], quarters: [{ page: 1 }] });
    // The font has lines 2 and 3 of the page, and leaves line 1 to its image.
    if (url.startsWith("/api/tajweed/")) return new Response("1 digest 0 0,1,1\n");
    const lines = [1, 2, 3].map((line) => ({ line, empty: 0 }));
    return Response.json({ lines, headers: [{ surah: 1 }] });
  });
});
/** Runs the script on the page at [address]. */
function visit(address: string) {
  const { pathname, search, hash } = new URL(address, "https://quran.test");
  vi.stubGlobal("location", { pathname, search, hash });
  runInThisContext(script);
}
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});
// Taken before a test has a `window`: the script is only in what the server writes.
const script: string = ReaderBoot().props.dangerouslySetInnerHTML.__html;

/** What the reader is told once its code is here: whether the font answered in time. */
const inTime = () => takeEarly("lines/1")?.then(Boolean, () => false);

describe("the race of the opening page's font and its line images", () => {
  beforeEach(async () => {
    visit("/page/1");
    await vi.advanceTimersByTimeAsync(LINES_AFTER_MS - 1);
    expect(asked()).toEqual([line(1)]);
  });

  it("asks for the line images once the font host is late, and gives them up when it answers before them", async () => {
    await vi.advanceTimersByTimeAsync(1);
    expect(asked()).toEqual(all);
    font.answer(new Response("font"));
    await vi.advanceTimersByTimeAsync(0);
    // Not the one that the font leaves out. The ornament would come in their place, ahead of the reader's code.
    expect(asked()).toEqual([line(1)]);
    // Told that it was late, the reader would ask for them all again.
    expect(await inTime()).toBe(true);
  });

  it.each([
    ["one of them has come", () => Object.assign(images[1] ?? {}, { complete: true }), 200],
    ["the font host answers with an error", () => {}, 404],
  ])("leaves the line images to draw the page when %s", async (_, before, status) => {
    await vi.advanceTimersByTimeAsync(1);
    before();
    font.answer(new Response("font", { status }));
    await vi.advanceTimersByTimeAsync(0);
    expect(asked()).toEqual([ornament, ...all]);
    expect(await inTime()).toBe(false);
  });

  it("leaves the line images to a reader that waits for them already", async () => {
    await vi.advanceTimersByTimeAsync(1);
    expect(await inTime()).toBe(false);
    font.answer(new Response("font"));
    await vi.advanceTimersByTimeAsync(0);
    expect(asked()).toEqual([ornament, ...all]);
  });

  it("asks for the line images at once when the font host cannot be reached", async () => {
    font.fail(new TypeError("Failed to fetch"));
    await vi.advanceTimersByTimeAsync(0);
    expect(asked()).toEqual([ornament, ...all]);
    expect(await inTime()).toBe(false);
  });
});

describe.each([
  // Wide enough for the page beside the text, which only the text modes have.
  ["a wide window", true],
  ["a phone", false],
])("a visit to the listening screen in %s", (_, matches) => {
  beforeEach(() => vi.stubGlobal("matchMedia", () => ({ matches })));

  it.each([
    ["a page", "/page/1?mode=listening", ""],
    ["a surah", "/surah/1?mode=listening", ""],
    ["an ayah, with a voice", "/surah/1/1?mode=listening&reciter=minshawi", ""],
    ["a juz", "/juz/1?mode=listening", ""],
    ["a hizb", "/hizb/1?mode=listening", ""],
    ["the home page, where the last visit left it open", "/", "listening"],
  ])("at the address of %s asks for the text and its font alone", async (_, address, session) => {
    stored = { "reader-session": session };
    visit(address);
    await vi.advanceTimersByTimeAsync(LINES_AFTER_MS);
    expect(preloaded).toEqual(["/api/mushaf/fonts/Hafs_18.ttf", "https://verses.quran.foundation"]);
    expect(fetched).toContain("/api/mushaf/page/1");
    // For the way back to the page.
    expect(fetched).toContain("/api/tajweed/1");
    expect(fetched).not.toContain("font");
    // The one the font does not have; the rest race no font here.
    expect(asked()).toEqual([line(1)]);
  });

  it.each([
    ["an older link to a page", "/#page-1"],
    ["a link to a surah", "/surah/1"],
  ])("left open by the last visit does not come before %s", async (_, address) => {
    stored = { "reader-session": "listening" };
    visit(address);
    await vi.advanceTimersByTimeAsync(0);
    expect(fetched).toContain("font");
    expect(preloaded).toEqual([]);
  });
});

describe("a visit in memorization", () => {
  it.each([
    ["by its address", "/page/1?mode=practice", {}],
    ["left open by the last visit", "/", { "reader-session": "practice" }],
  ])("asks for the images it draws and for no font, %s", async (_, address, kept) => {
    stored = kept;
    visit(address);
    await vi.advanceTimersByTimeAsync(LINES_AFTER_MS);
    expect(asked()).toEqual([ornament, ...all]);
    expect(fetched).toEqual(["/api/mushaf/catalog", "/api/mushaf/page/1"]);
  });

  it.each([
    ["Safari, which would hold them back behind the scripts", {}, "high"],
    ["Chromium, where they would hold back the scripts", { userAgentData: {} }, undefined],
  ])("makes the images urgent or not in %s", async (_, browser, priority) => {
    vi.stubGlobal("navigator", browser);
    visit("/page/1?mode=practice");
    await vi.advanceTimersByTimeAsync(0);
    const lines = images.filter((image) => all.some((line) => image.src.endsWith(line)));
    expect(lines.map((image) => image.fetchPriority)).toEqual(all.map(() => priority));
  });

  it("leaves an installed page to the images inside it", async () => {
    vi.stubGlobal("window", { caches: { match: async () => new Response() } });
    visit("/page/1?mode=practice");
    await vi.advanceTimersByTimeAsync(LINES_AFTER_MS);
    expect(asked()).toEqual([ornament]);
  });
});
