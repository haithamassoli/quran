import { afterEach, describe, expect, it, vi } from "vitest";
import type { Catalog } from "../types";
import { juzOf, reciterInitial } from "./labels";
import { mix, surahPalette, surahPalettes } from "./palettes";
import { savedScene, skyAt } from "./sky";

describe("surah palettes", () => {
  it("gives neighbouring surahs different colours and every surah the same ones", () => {
    expect(surahPalettes).toHaveLength(12);
    for (let surah = 1; surah < 114; surah++) {
      expect(surahPalette(surah)).not.toEqual(surahPalette(surah + 1));
    }
    expect(surahPalette(13)).toEqual(surahPalette(1));
    expect(surahPalette(19)).toEqual({ base: "#2e1218", mid: "#74303f", accent: "#ffb0bf" });
  });

  it("mixes two colours channel by channel", () => {
    expect(mix("#000000", "#ffffff", 0.5)).toBe("#808080");
    expect(mix("#102030", "#102030", 0.3)).toBe("#102030");
    expect(mix("#0b2a2e", "#1e6a6c", 0)).toBe("#0b2a2e");
  });
});

describe("labels", () => {
  it("takes the family name's first letter without its article or the recording's note", () => {
    expect(reciterInitial("محمود خليل الحصري")).toBe("ح");
    expect(reciterInitial("محمود خليل الحصري (مجوّد)")).toBe("ح");
    expect(reciterInitial("مشاري راشد العفاسي")).toBe("ع");
    expect(reciterInitial("ماهر المعيقلي")).toBe("م");
    expect(reciterInitial("ال")).toBe("ا");
  });

  it("finds the juz that holds an ayah, and none without the table", () => {
    const juz = [
      { juz: 1, page: 1, name: "", surah: 1, ayah: 1 },
      { juz: 2, page: 22, name: "", surah: 2, ayah: 142 },
      { juz: 3, page: 42, name: "", surah: 2, ayah: 253 },
    ];
    const catalog = { juz } as Catalog;
    expect(juzOf(catalog, 2, 141)).toBe(1);
    expect(juzOf(catalog, 2, 142)).toBe(2);
    expect(juzOf(catalog, 2, 282)).toBe(3);
    expect(juzOf({ juz: [] } as unknown as Catalog, 2, 282)).toBeUndefined();
  });
});

describe("backgrounds", () => {
  afterEach(() => vi.unstubAllGlobals());

  function saved(value: string | null) {
    vi.stubGlobal("localStorage", { getItem: () => value, setItem: () => {} });
    return savedScene();
  }

  it("opens the surah's colours by default and in place of the former aurora and dunes", () => {
    expect(saved(null)).toBe("surah");
    expect(saved("aurora")).toBe("surah");
    expect(saved("dunes")).toBe("surah");
    expect(saved("sky")).toBe("sky");
    expect(saved("pattern")).toBe("pattern");
    expect(saved("ink")).toBe("ink");
  });

  it("darkens the sky of the hour and brings the stars out after sunset", () => {
    const noon = skyAt(2);
    expect(noon.night).toBe(0);
    expect(noon.zenith).toBe(mix("#12375a", "#101929", 0.3));
    expect(skyAt(5).night).toBe(1);
    expect(skyAt(4.5).night).toBe(0.5);
    // The seam after midnight runs back into the same dawn.
    const { night, ...colours } = skyAt(7);
    const { night: dawnNight, ...dawn } = skyAt(0);
    expect(colours).toEqual(dawn);
    expect(night).toBeCloseTo(dawnNight);
  });
});
