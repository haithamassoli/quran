import { gzipSync } from "node:zlib";
import { afterEach, expect, it, vi } from "vitest";
import { hostedTafsirUrl } from "@/lib/quran";
import { extraBooks, isHosted } from "./catalog";
import { importHosted } from "./hosted";

afterEach(() => {
  vi.unstubAllGlobals();
});

const first = { surah: 1, passages: { 1: "﴿الحمد لله﴾ الأول" }, verses: { 1: 1, 2: 1 } };
const second = { surah: 2, passages: { 1: "الثاني" }, verses: { 1: 1 } };
// The first line may name the source of the book, which is not part of the surah.
const credited = { source: { name: "الموسوعة القرآنية", version: "2026-12-25" }, ...first };
const file = gzipSync(`${JSON.stringify(credited)}\n${JSON.stringify(second)}\n`);

/** Serves [bytes] one at a time, so letters and lines are cut anywhere. */
function serve(bytes: Uint8Array) {
  const body = new ReadableStream({
    start(stream) {
      for (const byte of bytes) stream.enqueue(new Uint8Array([byte]));
      stream.close();
    },
  });
  const fetch = vi.fn<typeof globalThis.fetch>().mockResolvedValue(new Response(body));
  vi.stubGlobal("fetch", fetch);
  return fetch;
}

it("knows where each of our own copies is, and that the other books are elsewhere", () => {
  for (const { book, title } of extraBooks) {
    expect(hostedTafsirUrl(book) !== undefined, title).toBe(isHosted(book));
  }
});

it("saves a surah for each line, telling the host nothing about the reader", async () => {
  const fetch = serve(file);
  const save = vi.fn().mockResolvedValue(undefined);
  const progress = vi.fn();
  expect(await importHosted(20001, save, progress)).toBe(3);
  expect(fetch.mock.calls[0]?.[0]).toBe(hostedTafsirUrl(20001));
  expect(fetch.mock.calls[0]?.[1]).toMatchObject({
    credentials: "omit",
    referrerPolicy: "no-referrer",
  });
  expect(save.mock.calls).toEqual([
    [20001, 1, { passages: first.passages, verses: first.verses }],
    [20001, 2, { passages: second.passages, verses: second.verses }],
  ]);
  expect(progress).toHaveBeenLastCalledWith(100);
});

it("fails on an ayah without a text", async () => {
  for (const passages of [{}, { 1: " " }]) {
    serve(gzipSync(`${JSON.stringify({ ...first, passages })}\n`));
    await expect(importHosted(20001, vi.fn(), vi.fn())).rejects.toThrow("Invalid chapter");
  }
});

it("fails on an ayah or a surah that is not there, or is there twice", async () => {
  // The reader asks for ayah 2, and finds nothing under the others.
  const keys = ["8", "02", "1.5"].map((ayah) => [{ ...first, verses: { 1: 1, [ayah]: 1 } }]);
  for (const chapters of [...keys, [{ ...first, surah: 115 }], [first, first]]) {
    serve(gzipSync(chapters.map((chapter) => `${JSON.stringify(chapter)}\n`).join("")));
    await expect(importHosted(20001, vi.fn(), vi.fn())).rejects.toThrow("Invalid chapter");
  }
});

it("ends the download when a surah cannot be saved or the host refuses", async () => {
  const save = vi.fn().mockRejectedValue(new Error("No space"));
  for (const [status, problem] of [
    [200, "No space"],
    [503, "Download failed"],
  ] as const) {
    const body = new ReadableStream({ start: (stream) => stream.enqueue(file) });
    const fetch = vi
      .fn<typeof globalThis.fetch>()
      .mockResolvedValue(new Response(body, { status }));
    vi.stubGlobal("fetch", fetch);
    await expect(importHosted(20001, save, vi.fn())).rejects.toThrow(problem);
    expect(fetch.mock.calls[0]?.[1]?.signal?.aborted).toBe(true);
  }
});

it("fails on a file that was cut short", async () => {
  serve(file.subarray(0, file.length - 20));
  await expect(importHosted(20001, vi.fn(), vi.fn())).rejects.toThrow();
  serve(gzipSync(JSON.stringify(first)));
  await expect(importHosted(20001, vi.fn(), vi.fn())).rejects.toThrow("Unfinished chapter");
});
