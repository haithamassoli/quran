import { describe, expect, it } from "vitest";
import { LeftBehind, preparedLines, preparePage, type Ways } from "./prepare";
import type { QcfPage } from "./qcf";
import type { ReaderPage } from "./types";

/**
 * A page of two lines: a surah's header the font leaves to its image, and one line of two ayahs. [image] embeds the
 * line images, as a page of the installed mushaf does.
 */
function page(image?: string): ReaderPage {
  const word = (ayah: number, left: number, right: number) => ({
    key: 2_000_000 + ayah * 1000 + 1,
    surah: 2,
    ayah,
    word: 1,
    text: "نص",
    line: 2,
    left,
    right,
  });
  return {
    page: 2,
    juz: 1,
    surahs: [2],
    ayahs: [],
    words: [word(1, 0.5, 0.95), word(2, 0.05, 0.45)],
    lines: [
      { line: 1, type: 1, empty: 0, image },
      { line: 2, type: 3, empty: 0, image },
      { line: 3, type: 3, empty: 1 },
    ],
    markers: [],
    rects: [],
    headers: [],
  };
}

/** The font's runs per line: none on the header, one per ayah on the line after it. */
const font = (runs = ["\ufc41", "\ufc42"]): QcfPage => ({
  row: { page: 2, digest: "", palette: 0, lines: [[], runs, ...Array(13).fill([])] },
  family: "qcf4-2-plain",
  inks: [],
  ascent: 1,
  height: 2,
});

function ways(overrides: Partial<Ways>) {
  const decoded: string[] = [];
  return {
    decoded,
    ways: {
      font: async () => font(),
      kept: async () => true,
      decode: async (src: string) => {
        decoded.push(src);
      },
      ...overrides,
    },
  };
}

describe("preparing a page", () => {
  it("lays the font over the words and decodes only the lines it leaves to their images", async () => {
    const { decoded, ways: way } = ways({});
    const prepared = await preparePage(page(), way);
    expect(preparedLines(prepared)?.[1]?.map((run) => run.glyphs)).toEqual(["\ufc41", "\ufc42"]);
    expect(decoded).toEqual(["/api/mushaf/lines/2/1.png"]);
  });

  it.each([
    ["the font cannot be had", { font: () => Promise.reject(new Error("offline")) }],
    // The index and the pack disagree about the page: one run for two ayahs.
    ["the index disagrees with the pack", { font: async () => font(["\ufc41"]) }],
  ])("draws every line image when %s", async (_, override) => {
    const { decoded, ways: way } = ways(override);
    const prepared = await preparePage(page(), way);
    expect(preparedLines(prepared)).toBeUndefined();
    expect(decoded).toEqual(["/api/mushaf/lines/2/1.png", "/api/mushaf/lines/2/2.png"]);
  });

  it("asks for no line image of a page that the reader has left behind", async () => {
    const { decoded, ways: way } = ways({ font: () => Promise.reject(new LeftBehind()) });
    const plain = page();
    await expect(preparePage({ ...plain, lines: plain.lines.slice(1) }, way)).rejects.toThrow(
      LeftBehind,
    );
    expect(decoded).toEqual([]);
  });

  it("asks for the lines without words beside the font, and for no image on a page that has none", async () => {
    const { decoded, ways: way } = ways({ font: () => new Promise(() => {}) });
    void preparePage(page(), way);
    expect(decoded).toEqual(["/api/mushaf/lines/2/1.png"]);
    const plain = page();
    void preparePage({ ...plain, lines: plain.lines.slice(1) }, way);
    expect(decoded).toHaveLength(1);
  });

  it("asks again for such a line that failed while the font was on its way", async () => {
    let online = false;
    const { decoded, ways: way } = ways({
      font: async () => {
        await new Promise((resolve) => setTimeout(resolve, 0));
        online = true;
        return font();
      },
    });
    const decode = async (src: string) => {
      await way.decode(src);
      if (!online) throw new Error("offline");
    };
    const prepared = await preparePage(page(), { ...way, decode });
    expect(preparedLines(prepared)).toBeDefined();
    expect(decoded).toEqual(["/api/mushaf/lines/2/1.png", "/api/mushaf/lines/2/1.png"]);
  });

  it("keeps an installed page's own images unless its font is at hand offline", async () => {
    let asked = false;
    const { decoded, ways: way } = ways({
      kept: async () => false,
      font: async () => {
        asked = true;
        return font();
      },
    });
    const prepared = await preparePage(page("data:image/png;base64,AA"), way);
    expect(asked).toBe(false);
    expect(preparedLines(prepared)).toBeUndefined();
    expect(decoded).toEqual(["data:image/png;base64,AA", "data:image/png;base64,AA"]);

    const kept = ways({});
    expect(
      preparedLines(await preparePage(page("data:image/png;base64,AA"), kept.ways)),
    ).toBeDefined();
    expect(kept.decoded).toEqual(["data:image/png;base64,AA"]);
  });

  it("fails as a whole when a line image the page needs fails", async () => {
    const { ways: way } = ways({
      font: () => Promise.reject(new Error("offline")),
      decode: () => Promise.reject(new Error("missing line")),
    });
    await expect(preparePage(page(), way)).rejects.toThrow("missing line");
  });
});
