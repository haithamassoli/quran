import { existsSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { Pack, packRoot } from "../pack";

const root = packRoot();
// Only compare response shapes. A failing assertion must not print source text.
describe.runIf(existsSync(join(root, "quran-study.db")))("on-demand study segments", () => {
  const pack = () => new Pack(root);
  it.each([
    ["word", 1001001, ["word"]],
    ["ayah", 1001, ["words", "ayah"]],
    ["page", 1, ["benefits"]],
    ["surah", 1, ["surah"]],
  ] as const)("returns only the requested %s segment", (segment, id, keys) => {
    expect(Object.keys(pack().details(segment, id) ?? {})).toEqual(keys);
  });
  it("returns no data for invalid IDs or unknown segments", () => {
    const data = pack();
    for (const segment of ["word", "ayah", "page", "surah", "unknown"]) {
      expect(data.details(segment, 999999999) === undefined).toBe(true);
    }
  });
});
