import { existsSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it, vi } from "vitest";
import { GET } from "@/app/api/mushaf/[...path]/route";
import { GET as getCatalog } from "@/app/api/mushaf/catalog/route";
import { GET as getPage } from "@/app/api/mushaf/page/[page]/route";
import { Pack, packRoot } from "./pack";
import { pageOf } from "./page-of";

// It needs a running Next.js server.
vi.mock("next/server", () => ({ connection: async () => {} }));

const root = packRoot();
function request(...path: string[]) {
  return GET(new Request("https://quran.test"), { params: Promise.resolve({ path }) });
}
const page = (page: string) =>
  getPage(new Request("https://quran.test"), { params: Promise.resolve({ page }) });

// The tests of the pack skip themselves without one, and a wrong name must not pass for that.
it.runIf(process.env.QURAN_PACK_DIR)("finds the pack that QURAN_PACK_DIR names", () => {
  expect(existsSync(join(root, "quran-core.db"))).toBe(true);
});

it("reports a missing mount without exposing the configured path", async () => {
  vi.stubEnv("QURAN_PACK_DIR", join(root, "missing-fixture"));
  try {
    expect(await (await getCatalog()).json()).toBeNull();
    expect((await page("1")).status).toBe(404);
  } finally {
    vi.unstubAllEnvs();
  }
});

describe.runIf(existsSync(join(root, "tafsir-search/manifest.json")))("indexed tafsirs", () => {
  const searchTafsirs = (query: string) =>
    GET(new Request(`https://quran.test/api/mushaf/tafsir-search?${query}`), {
      params: Promise.resolve({ path: ["tafsir-search"] }),
    });

  it("answers with ayahs whose shown text holds the words marked, a page after a page", async () => {
    const first = await (await searchTafsirs("q=الربا")).json();
    const second = await (await searchTafsirs("q=الربا&offset=20")).json();
    const keys = first.ranking.filter((_: number, i: number) => i % 2 === 0);
    expect(keys).toContain(2275);
    expect([...first.hits, ...second.hits].map(({ key }) => key)).toEqual(keys.slice(0, 40));
    expect(second.ranking).toEqual([]);
    const { text, highlights } = first.hits[0].snippet;
    expect(text.slice(highlights[0], highlights[1]).replace(/\p{M}/gu, "")).toMatch(/رب/);
    expect((await searchTafsirs("q=الربا&books=7")).status).toBe(400);
  });
});

describe.runIf(existsSync(join(root, "quran-core.db")))("mounted pack", () => {
  it("allows reader resources only", async () => {
    for (const parts of [
      ["quran-core.db"],
      ["fonts", "..", "quran-study.db"],
      ["print", "605"],
      ["print", "0"],
      ["words", "123"],
      ["tafsir", "7", "1"],
    ]) {
      expect((await request(...parts)).status).toBe(404);
    }
    expect((await page("605")).status).toBe(404);
    expect(await (await page("604")).json()).toMatchObject({ page: 604, surahs: [112, 113, 114] });
  });
  it("matches every marker and word to a verse on its page", () => {
    const pack = new Pack(root);
    let ayahs = 0,
      invalid = 0;
    for (let n = 1; n <= 604; n++) {
      const page = pack.page(n);
      if (!page) throw new Error(`No page ${n}`);
      const keys = new Set(page.ayahs.map((a) => a.key));
      ayahs += keys.size;
      if (
        page.lines.length !== 15 ||
        !page.words.length ||
        page.markers.length !== keys.size ||
        page.markers.some((m) => !keys.has(m.key)) ||
        page.words.some((w) => !w.text || !keys.has(Math.floor(w.key / 1000)))
      )
        invalid++;
    }
    // Do not output source material on failure.
    expect(invalid).toBe(0);
    expect(ayahs).toBe(6236);
  });
  it("counts the page of every ayah from the catalog", () => {
    const pack = new Pack(root);
    const catalog = pack.catalog();
    const wrong = pack
      .searchIndex()
      .filter(({ surah, ayah, page }) => pageOf(catalog, surah, ayah) !== page);
    expect(wrong.map(({ key }) => key)).toEqual([]);
  });
  it("has the place in the revelation and the aim of every surah, in a sentence", () => {
    const facts = new Pack(root).surahFacts();
    expect(facts.map(({ order }) => order).sort((a, b) => a - b)).toEqual(
      Array.from({ length: 114 }, (_, i) => i + 1),
    );
    // The card shows it as it is, where the study texts have a markup of their own.
    expect(
      facts.filter(({ goal }) => !goal || goal.length > 120 || /[*¬¥@<\n]/.test(goal)),
    ).toEqual([]);
  });
  it("writes the texts of all ayahs as the index of an installed mushaf has them", () => {
    const pack = new Pack(root);
    const texts = pack.ayahs();
    const wrong = pack
      .searchIndex()
      .filter(({ normalized: _, ...ayah }, i) => JSON.stringify(ayah) !== JSON.stringify(texts[i]));
    expect(texts).toHaveLength(6236);
    expect(wrong.map(({ key }) => key)).toEqual([]);
  });
});
