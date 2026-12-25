import { afterEach, expect, it, vi } from "vitest";
import { GET } from "@/app/api/similar/[part]/route";
import type { Ayah } from "../types";
import { loadPlaces, loadTable, tableOf } from "./table";

// The server's own answers, from the reviewed table; the ayahs have a word of their own in each place.
vi.stubGlobal("fetch", (url: string) =>
  GET(new Request(`https://quran.test${url}`), {
    params: Promise.resolve({ part: url.split("/").at(-1) ?? "" }),
  }),
);
afterEach(() => vi.unstubAllGlobals());

const row = (surah: number, ayah: number): Ayah => {
  const key = surah * 1000 + ayah;
  const text = Array.from({ length: 21 }, (_, i) => `${key}/${i + 1}`).join(" ");
  return { key, surah, ayah, page: 1, text, section: 1 };
};

it("finds the ayahs and words of the web's numbers in the table, across the core's own", async () => {
  const [places, book] = await Promise.all([loadPlaces(), loadTable()]);
  // «وَإِذْ قُلْنَا ٱدْخُلُوا۟ هَـٰذِهِ ٱلْقَرْيَةَ»: the first word and the last ones are in al-A'raf too.
  expect(places.marks(2058)).toEqual(expect.arrayContaining([2058002, 2058003]));
  expect(places.marks(2058)).not.toContain(2058001);
  expect([places.has(2058), places.has(108001)]).toEqual([true, false]);

  const table = tableOf(book, [row(2, 35), row(2, 58), row(7, 161)]);
  const [card] = table.cards(2058, 2058002);
  expect(card?.places.map(({ key }) => key)).toEqual([2058, 7161]);
  expect(card?.places[1]?.words[0]?.text).toBe("7161/1");
  expect(table.pair(7161, 2058)?.places.map(({ key }) => key)).toEqual([7161, 2058]);

  const heard = {
    stretches: [
      [2057001, 2058005],
      [7161005, 7161014],
    ] as [number, number][],
    withdrawn: [],
  };
  expect(table.slips(heard, [])).toMatchObject([{ from: 2058, to: 7161 }]);
  expect(table.slips({ stretches: [], withdrawn: [] }, [2058006])).toMatchObject([
    { from: 2058, to: undefined },
  ]);
});
