import { existsSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it, vi } from "vitest";
import { GET } from "@/app/api/mushaf/similar/[page]/route";
import { nativeRows } from "@/app/api/native-rows";
import { PassageIndex, SimilarBook } from "@/lib/quran";
import { openPack, packRoot } from "../pack";
import type { Ayah } from "../types";
import { type SimilarPage, similarPages } from "./pages";
import { type SimilarTable, tableOf } from "./table";

// It needs a running Next.js server.
vi.mock("next/server", () => ({ connection: async () => {} }));

const get = (page: string) =>
  GET(new Request("https://quran.test"), { params: Promise.resolve({ page }) });

/** The cards of the ayah [key], for the whole of it and for each of the [words] a page underlines, and its pairs. */
function shown(table: SimilarTable, key: number, words: number[]) {
  const cards = table.cards(key);
  return JSON.stringify([
    cards,
    words.map((word) => table.cards(key, word)),
    cards.flatMap(({ places }) => places.map((place) => table.pair(key, place.key))),
  ]);
}

/** The ayahs of [page] for which its [answer] shows anything else than [table] and [index], made of all the [rows]. */
function wrong(
  page: number,
  answer: SimilarPage,
  { rows, all, table, index }: ReturnType<typeof whole>,
) {
  const part = tableOf(new SimilarBook(answer.table), answer.ayahs);
  const own = textsOf(answer.ayahs);
  return rows.flatMap(({ key, page: its }, i) => {
    if (its !== page) return [];
    const words = Array.from(
      table.book.marks(Math.floor(key / 1000), key % 1000),
      (word) => key * 1000 + word,
    );
    const matches = index.matches(i).flatMap((other) => rows[other]?.key ?? []);
    // A comparison shows both ayahs, and the one after each where they have the same words.
    const places = table.cards(key).flatMap((card) => card.places.map((place) => place.key));
    const complete = [key, ...matches, ...places]
      .flatMap((one) => [one, one + 1])
      .every((one) => own.get(one) === all.get(one));
    const same =
      shown(part, key, words) === shown(table, key, words) &&
      JSON.stringify(answer.matches[key] ?? []) === JSON.stringify(matches);
    return complete && same ? [] : [key];
  });
}
const textsOf = (rows: Ayah[]) => new Map(rows.map(({ key, text }) => [key, text]));
const whole = (rows: Ayah[], table: string[]) => ({
  rows,
  all: textsOf(rows),
  table: tableOf(new SimilarBook(table.join("\n")), rows),
  index: new PassageIndex(rows.map(({ text }) => text)),
});

it("answers for a page as the whole table and all the ayahs do, with no more than it needs", () => {
  const ayah = (surah: number, ayah: number, page: number, text: string): Ayah => {
    return { key: surah * 1000 + ayah, surah, ayah, page, text, section: 1 };
  };
  const rows = [
    ayah(1, 1, 1, "قال ربي يعلم القول في السماء"),
    ayah(1, 2, 1, "كلمة وحدها"),
    ayah(2, 1, 2, "قال ربك يعلم القول في الأرض"),
    ayah(2, 2, 2, "وما بعدها"),
    ayah(2, 3, 2, "شيء آخر هنا"),
    ayah(3, 1, 3, "شيء آخر هناك"),
    ayah(3, 2, 3, "لا يشبه غيره"),
  ];
  const table = [
    "# a comment",
    "1\t1:1:1-3/2,2:1:1-3/2\tضابط\tتوجيه\tمرجع",
    "2\t2:3:1-3/3,3:1:1-3/3\tضابط آخر",
    "3\t1:1:6/6,2:1:6/6\tضابط ثالث",
  ];
  const page = similarPages(rows, table);
  const all = whole(rows, table);
  expect([1, 2, 3].flatMap((n) => wrong(n, page(n), all))).toEqual([]);
  expect(page(1).table.split("\n")).toEqual([table[1], table[3]]);
  expect(page(1).ayahs.map(({ key }) => key)).toEqual([1001, 1002, 2001, 2002]);
  // An answer that lacks a row is told from the whole.
  expect(wrong(1, { ...page(1), table: String(table[1]) }, all)).toEqual([1001]);
});

it("has no answer without a pack, nor for a page the mushaf does not have", async () => {
  vi.stubEnv("QURAN_PACK_DIR", join(packRoot(), "missing-fixture"));
  try {
    const answers = await Promise.all(["1", "0", "605", "x"].map(get));
    expect(answers.map(({ status }) => status)).toEqual([404, 404, 404, 404]);
  } finally {
    vi.unstubAllEnvs();
  }
});

describe.runIf(existsSync(join(packRoot(), "quran-core.db")))("mounted pack", () => {
  it("shows of each of the 6,236 ayahs what the whole table does", {
    timeout: 120_000,
  }, async () => {
    const rows = openPack()?.ayahs() ?? [];
    const all = whole(rows, nativeRows("search/similar.tsv"));
    const different: number[] = [];
    let largest = 0;
    for (let page = 1; page <= 604; page++) {
      const text = await (await get(String(page))).text();
      largest = Math.max(largest, text.length);
      different.push(...wrong(page, JSON.parse(text), all));
    }
    expect(rows).toHaveLength(6236);
    expect(different).toEqual([]);
    // Uncompressed. It is asked for ahead of the press, for whoever opens the sheet of an ayah.
    expect(largest).toBeLessThan(250_000);
  });
});
