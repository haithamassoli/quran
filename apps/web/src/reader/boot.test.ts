import { runInThisContext } from "node:vm";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { ReaderBoot } from "./boot";
import { takeEarly } from "./data";
import { LINES_AFTER_MS } from "./late";

// The race of the opening page's font and its line images, as the page's first script runs it.

/** The images asked for, by their address; one given up has none any more. */
let images: { src: string; complete: boolean }[];
const asked = () =>
  images
    .map(({ src }) => src.slice("/api/mushaf/".length))
    .filter(Boolean)
    .toSorted();
const line = (n: number) => `lines/1/${n}.png`;
const all = [1, 2, 3].map(line);
const ornament = "frames/green/surah.webp";

let font: { answer: (response: Response) => void; fail: (reason: Error) => void };

beforeEach(async () => {
  vi.useFakeTimers();
  images = [];
  vi.stubGlobal("window", {});
  vi.stubGlobal("localStorage", { getItem: () => null });
  vi.stubGlobal("location", { pathname: "/page/1", search: "", hash: "" });
  vi.stubGlobal("document", { querySelector: () => null });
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
    if (url.endsWith(".ttf")) return host;
    // The font has lines 2 and 3 of the page, and leaves line 1 to its image.
    if (url.startsWith("/api/tajweed/")) return new Response("1 digest 0 0,1,1\n");
    const lines = [1, 2, 3].map((line) => ({ line, empty: 0 }));
    return Response.json({ lines, headers: [{ surah: 1 }] });
  });
  runInThisContext(script);
  await vi.advanceTimersByTimeAsync(LINES_AFTER_MS - 1);
  expect(asked()).toEqual([line(1)]);
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});
// Taken before a test has a `window`: the script is only in what the server writes.
const script: string = ReaderBoot().props.dangerouslySetInnerHTML.__html;

/** What the reader is told once its code is here: whether the font answered in time. */
const inTime = () => takeEarly("lines/1")?.then(Boolean, () => false);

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
