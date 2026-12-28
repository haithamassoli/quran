import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { GET, generateStaticParams } from "@/app/api/tajweed/[part]/route";
import { Pack, packRoot } from "../pack";
import type { ReaderPage, Word } from "../types";
import {
  applyPalette,
  FIRST_GLYPH,
  findRow,
  fontMetrics,
  hideColour,
  inkReader,
  layoutRuns,
  parseRow,
  placeRun,
  rules,
  sha256,
} from "./layout";
import { tajweedPart } from "./parts";

const index = readFileSync(
  join(__dirname, "../../../../../shared/ui/src/commonMain/composeResources/files/tajweed.txt"),
  "utf8",
);
const digest = "a".repeat(64);
const glyphs = (from: number, count: number) =>
  Array.from({ length: count }, (_, i) => String.fromCharCode(FIRST_GLYPH + from + i)).join("");

describe("parseRow", () => {
  it("counts glyphs across lines, skipping one per marker", () => {
    const row = parseRow(`7 ${digest} 120 0,2+3+,4+1,${Array(12).fill("0").join(",")}`);
    expect(row).toMatchObject({ page: 7, digest, palette: 120 });
    expect(row.lines).toHaveLength(15);
    expect(row.lines[0]).toEqual([]);
    // 2 glyphs, a marker, 3 glyphs, a marker; then 4 glyphs, a marker and 1 glyph of the next ayah.
    expect(row.lines[1]).toEqual([glyphs(0, 2), glyphs(3, 3)]);
    expect(row.lines[2]).toEqual([glyphs(7, 4), glyphs(12, 1)]);
  });

  it("refuses rows it cannot trust", () => {
    const lines = Array(15).fill("0").join(",");
    for (const row of [
      "",
      `0 ${digest} 1 ${lines}`,
      `605 ${digest} 1 ${lines}`,
      `1 ABC 1 ${lines}`,
      `1 ${digest} -1 ${lines}`,
      `1 ${digest} 1 0,0`,
      `1 ${digest} 1 x${lines}`,
    ])
      expect(() => parseRow(row)).toThrow();
  });

  it("reads every page of the native index", () => {
    for (let page = 1; page <= 604; page++) {
      const row = findRow(index, page);
      expect(row.page).toBe(page);
      expect(row.lines).toHaveLength(15);
    }
    // Page 1 colours the seven ayahs of al-Fatiha from line 6; its title and basmala keep the pack's art.
    const fatiha = findRow(index, 1);
    expect(fatiha.digest).toBe("c698d2ba6b326a0d4a6b00c40581149127cd357092f2cd34f2d216fb8123462a");
    expect(fatiha.palette).toBe(81272);
    expect(fatiha.lines.slice(0, 5).flat()).toEqual([]);
    expect(fatiha.lines[5]).toEqual([glyphs(0, 4)]);
  });
});

function word(key: number, line: number, left: number, right: number): Word {
  const surah = Math.floor(key / 1000);
  return { key: key * 1000, surah, ayah: key % 1000, word: 1, text: "", line, left, right };
}
function page(words: Word[]): ReaderPage {
  return {
    page: 7,
    juz: 1,
    surahs: [2],
    ayahs: [],
    words,
    lines: [],
    markers: [],
    rects: [],
    headers: [],
  };
}

describe("layoutRuns", () => {
  const row = parseRow(`7 ${digest} 0 0,2+3+,${Array(13).fill("0").join(",")}`);

  it("spans each run over its ayah's words, in reading order", () => {
    const runs = layoutRuns(
      page([
        word(2010, 2, 0.7, 0.95),
        word(2010, 2, 0.55, 0.68),
        word(2011, 2, 0.1, 0.5),
        word(2012, 3, 0.1, 0.9),
      ]),
      row,
    );
    expect(runs[0]).toEqual([]);
    expect(runs[1]).toEqual([
      { key: 2010, glyphs: glyphs(0, 2), left: 0.55, right: 0.95 },
      { key: 2011, glyphs: glyphs(3, 3), left: 0.1, right: 0.5 },
    ]);
    // A line the index keeps is not coloured, whatever words it holds.
    expect(runs[2]).toEqual([]);
  });

  it("keeps the ordinary page when the index and the pack disagree", () => {
    expect(() => layoutRuns(page([word(2010, 2, 0.1, 0.9)]), row)).toThrow(/2 runs, 1 ayahs/);
  });
});

describe.runIf(existsSync(join(packRoot(), "quran-core.db")))("with the pack", () => {
  it("pairs every page's runs with its ayahs", () => {
    const pack = new Pack(packRoot());
    for (let number = 1; number <= 604; number++) {
      const reader = pack.page(number);
      if (!reader) throw new Error(`No page ${number}`);
      expect(layoutRuns(reader, findRow(index, number)).flat().length).toBeGreaterThan(0);
    }
  });
});

describe("applyPalette", () => {
  it("writes the ink and the rule colours as BGRA at the palette offset", () => {
    const bytes = new Uint8Array(8 + 16 * 4);
    applyPalette(bytes, 8, false, "#112233");
    const slot = (n: number) => [...bytes.subarray(8 + n * 4, 12 + n * 4)];
    expect([...bytes.subarray(0, 8)]).toEqual(Array(8).fill(0));
    expect(slot(0)).toEqual([0x33, 0x22, 0x11, 255]);
    // 13 is black in the fonts themselves: left alone, it hides letters of page 32 on a dark page.
    for (const n of [13, 14]) expect(slot(n)).toEqual([0x33, 0x22, 0x11, 255]);
    expect(slot(5)).toEqual([0x00, 0x70, 0x99, 255]);
    for (const n of [1, 2, 15]) expect(slot(n)).toEqual([0x79, 0x79, 0x79, 255]);
    applyPalette(bytes, 8, true, "#dedfe1");
    expect(slot(3)).toEqual([0x50, 0x50, 0xff, 255]);
  });

  it.each([
    ["qalqalah", [8]],
    ["madds", [3, 4, 5, 9]],
  ] as const)("colours %s alone, the other rules in the ink", (focus, coloured) => {
    const bytes = new Uint8Array(16 * 4);
    applyPalette(bytes, 0, true, "#112233", focus);
    const ink = [0x33, 0x22, 0x11, 255].join();
    const kept = rules
      .flatMap((rule) => rule.slots)
      .filter((n) => [...bytes.subarray(n * 4, n * 4 + 4)].join() !== ink);
    expect(kept.sort((a, b) => a - b)).toEqual(coloured);
  });

  it("covers every slot QCF 4 colours, once each", () => {
    const slots = rules.flatMap((rule) => rule.slots);
    expect(new Set(slots).size).toBe(slots.length);
    expect([...slots, 0, 13, 14].sort((a, b) => a - b)).toEqual([
      0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 13, 14, 15,
    ]);
  });

  it("refuses an offset outside the font", () => {
    expect(() => applyPalette(new Uint8Array(32), 0, false, "#000000")).toThrow();
  });
});

it("hashes as the index writes digests", async () => {
  const bytes = new TextEncoder().encode("abc").buffer as ArrayBuffer;
  expect(await sha256(bytes)).toBe(
    "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
  );
});

it("reads the vertical metrics of a font", () => {
  // A table directory of two tables, then head (units per em at 18) and hhea (ascender at 4, descender at 6).
  const bytes = new Uint8Array(12 + 32 + 54 + 36);
  const view = new DataView(bytes.buffer);
  view.setUint16(4, 2);
  const table = (i: number, tag: string, offset: number) => {
    bytes.set(
      [...tag].map((c) => c.charCodeAt(0)),
      12 + 16 * i,
    );
    view.setUint32(12 + 16 * i + 8, offset);
  };
  table(0, "head", 44);
  table(1, "hhea", 98);
  view.setUint16(44 + 18, 2500);
  view.setInt16(98 + 4, 3940);
  view.setInt16(98 + 6, -2520);
  expect(fontMetrics(bytes)).toEqual({ ascent: 1.576, height: 2.584 });
});

describe("hideColour", () => {
  /** A table directory with [tags], each table's offset and length written as nonzero bytes. */
  function directory(tags: string[]) {
    const bytes = new Uint8Array(12 + 16 * tags.length);
    const view = new DataView(bytes.buffer);
    view.setUint16(4, tags.length);
    tags.forEach((tag, i) => {
      bytes.set(
        [...tag].map((c) => c.charCodeAt(0)),
        12 + 16 * i,
      );
      view.setUint32(12 + 16 * i + 4, 0xabcdef);
      view.setUint32(12 + 16 * i + 8, 100 + i);
      view.setUint32(12 + 16 * i + 12, 50);
    });
    return bytes;
  }
  const tags = (bytes: Uint8Array) =>
    Array.from({ length: new DataView(bytes.buffer).getUint16(4) }, (_, i) =>
      String.fromCharCode(...bytes.subarray(12 + 16 * i, 16 + 16 * i)),
    );

  it("renames only the COLR tag, keeping the directory sorted", () => {
    const bytes = directory(["COLR", "CPAL", "glyf", "head"]);
    const before = [...bytes];
    hideColour(bytes);
    expect(tags(bytes)).toEqual(["COLr", "CPAL", "glyf", "head"]);
    expect(tags(bytes)).toEqual([...tags(bytes)].sort());
    // One byte changes: the tag's last letter. Offsets, lengths and checksums stay.
    expect([...bytes].filter((byte, i) => byte !== before[i])).toEqual(["r".charCodeAt(0)]);
  });

  it("refuses a font without colour layers", () => {
    expect(() => hideColour(directory(["CPAL", "glyf"]))).toThrow();
    expect(() => hideColour(new Uint8Array(4))).toThrow();
  });
});

describe("inkReader", () => {
  /**
   * Three boxes and a blank, with the tables laid out as in the page fonts (a long loca, and glyphs the cmap lists one by one):
   * U+FC41 is 1 em wide and U+FC42 half as wide. U+FC43 is as wide as the second, but its ink runs from 0.1 em to
   * 0.7 em, past its right edge, as the kaf that opens an ayah. U+FC44 draws nothing.
   */
  const font = new Uint8Array(
    Buffer.from(
      "AAEAAAAKAIAAAwAgT1MvMj04vbgAAAEoAAAAYGNtYXD8VvyjAAABnAAAADxnbHlmXkXETAAAAfAAAABiaGVhZGL+" +
        "RGUAAACsAAAANmhoZWEHbwLBAAAA5AAAACRobXR4CWAAAAAAAYgAAAASbG9jYQAAAToAAAHYAAAAGG1heHAABwAG" +
        "AAABCAAAACBuYW1lAAYAAAAAAlQAAAAGcG9zdAADAAAAAAJcAAAAIAABAAAAAQAAjjMN7V8PPPUAAwPoAAAAAAAA" +
        "AAAAAAAAAAAAAAAAAAAD6AOEAAAAAwACAAEAAAAAAAEAAAOE/5wAAAPoAAD/OAPoAAEAAAAAAAAAAAAAAAAAAAAE" +
        "AAEAAAAFAAQAAQAAAAAAAgAAAAAAAAAAAAAAAAAAAAAAAwIwAZAABQAEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
        "AAAAAAAAAAAAAAAAgAAAAAAAAAAAAAAAPz8/PwAA/EH8RAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAgAAABLAAA" +
        "AfQAAAPoAAAB9AAAAGQAAAAAAAIAAAADAAAAFAADAAEAAAAUAAQAKAAAAAQABAABAAD8RP//AAD8Qf//AAAAAQAE" +
        "AAAAAgABAAQAAwAAAAAAAAAYAAAAMAAAAEgAAABIAAAAYgABAAAAAAEsA4QAAwAAMREhEQEsA4T8fAABAAAAAAH0" +
        "AZAAAwAAMREhEQH0AZD+cAABAAAAAAPoAyAAAwAAMREhEQPoAyD84AABAGQAAAK8AZAAAwAAMxEhEWQCWAGQ/nAA" +
        "AAAAAAAAAAYAAAADAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
      "base64",
    ),
  );

  it.each([
    ["reaches past the start of its run", "\ufc43\ufc42", { left: 0, width: 1.2 }],
    ["starts inside the end of its run", "\ufc42\ufc43", { left: 0.1, width: 0.9 }],
    ["stands under the letters after it", "\ufc42\ufc43\ufc41", { left: 0, width: 2 }],
    ["draws nothing", "\ufc44\ufc42", { left: 0, width: 0.5 }],
  ])("tells the ink of a letter that %s", (_, glyphs, ink) => {
    expect(inkReader(font)(glyphs)).toEqual({
      left: expect.closeTo(ink.left),
      width: expect.closeTo(ink.width),
    });
  });

  it("refuses a run with a glyph the font does not have", () => {
    expect(() => inkReader(font)("\ufc41\ufc45")).toThrow();
  });
});

it("fills an ayah's words with the ink of its run", () => {
  // A run of 16.25 em fills the text measure, 94.6 % of the line.
  const full = { left: 0.027, right: 0.973 };
  expect(placeRun(full, { left: 0, width: 16.25 })).toEqual({
    left: expect.closeTo(0.027),
    stretch: expect.closeTo(1),
  });
  // Ink that starts 1 em inside the run and is half as wide: stretched twice, it starts 2 em left of the words.
  expect(placeRun(full, { left: 1, width: 8.125 })).toEqual({
    left: expect.closeTo(0.027 - (2 / 16.25) * 0.946),
    stretch: expect.closeTo(2),
  });
});

describe("the index in parts", () => {
  const get = (part: string) =>
    GET(new Request("https://quran.test"), { params: Promise.resolve({ part }) });

  it("serves every page's row in the part the reader asks for", async () => {
    const parts = new Map<string, string>();
    for (const { part } of generateStaticParams())
      parts.set(`tajweed/${part}`, await (await get(part)).text());
    for (let page = 1; page <= 604; page++)
      expect(findRow(parts.get(tajweedPart(page)) ?? "", page)).toEqual(findRow(index, page));
    // qcf.ts takes a part without its last line break for one that was cut short.
    for (const part of parts.values()) expect(part.endsWith("\n")).toBe(true);
  });

  it("answers any other part with a 404", async () => {
    for (const part of ["0", "39", "01", "x"]) expect((await get(part)).status).toBe(404);
  });
});
