import { gzipSync } from "node:zlib";
import { afterEach, expect, it, vi } from "vitest";
import { importDump } from "./quranpedia";

vi.mock("../data", () => ({ readData: async () => [] }));

afterEach(() => {
  vi.unstubAllGlobals();
});

const page = (text: string) => [{ text, part: "1", page: 99, ayahs: "1,2" }];
const dump = gzipSync(
  JSON.stringify({
    license: {},
    ayahs: [
      { surah: 1, ayah: 1, content: page("الأول «١»<div class='foot-notes'>(١) حاشية</div>") },
      { surah: 1, ayah: 2, content: page("الأول «١»<div class='foot-notes'>(١) حاشية</div>") },
      { surah: 2, ayah: 1, content: page("الثاني") },
    ],
  }),
);

function serve(file: Uint8Array<ArrayBuffer>) {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValue(new Response(file, { headers: { "content-length": String(file.length) } }));
  vi.stubGlobal("fetch", fetch);
  return fetch;
}

it("unpacks a book into chapters, telling the source nothing about the reader", async () => {
  const fetch = serve(new Uint8Array(dump));
  const save = vi.fn().mockResolvedValue(undefined);
  const progress = vi.fn();
  expect(await importDump(10319, save, progress)).toBe(3);
  expect(fetch.mock.calls[0]?.[0]).toBe("https://quranpedia.net/dumps/tafsir-book-319.json.gz");
  expect(fetch.mock.calls[0]?.[1]).toMatchObject({
    credentials: "omit",
    referrerPolicy: "no-referrer",
  });
  // A surah without a record would fail the page it is on, whatever else is shown there.
  expect(save.mock.calls.map(([, surah]) => surah)).toEqual(
    Array.from({ length: 114 }, (_, i) => i + 1),
  );
  expect(save.mock.calls.slice(0, 3)).toEqual([
    [10319, 1, { passages: { 1: "الأول ¬حاشية¥" }, verses: { 1: 1, 2: 1 } }],
    [10319, 2, { passages: { 1: "الثاني" }, verses: { 1: 1 } }],
    [10319, 3, { passages: {}, verses: {} }],
  ]);
  expect(progress).toHaveBeenLastCalledWith(100);
});

it("saves nothing of a file that was cut short", async () => {
  serve(new Uint8Array(dump.subarray(0, dump.length - 20)));
  const save = vi.fn();
  await expect(importDump(10319, save, vi.fn())).rejects.toThrow();
  expect(save).not.toHaveBeenCalled();
});
