import { afterEach, describe, expect, it, vi } from "vitest";

vi.mock("../data", () => ({
  readData: async () => [{ key: 2001, surah: 2, ayah: 1, page: 2, text: "الٓمٓ" }],
}));
vi.mock("../study/downloads", () => ({ readInstalled: async () => ({}) }));

const { partial, surahTexts } = await import("./data");

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("share texts", () => {
  it("does not keep the offline fallback: once online, every script comes back", async () => {
    vi.stubGlobal("fetch", async () => {
      throw new TypeError("offline");
    });
    const offline = await surahTexts(2);
    expect(offline.ayahs).toEqual([{ ayah: 1, page: 2, uthmani: "الٓمٓ" }]);
    expect(partial(offline)).toBe(true);

    const full = { ayahs: [{ ayah: 1, page: 2, uthmani: "الٓمٓ", imlaei: "الم" }] };
    const fetched = vi.fn(async () => Response.json(full));
    vi.stubGlobal("fetch", fetched);
    expect(await surahTexts(2)).toEqual(full);
    // The full texts are kept for the visit.
    expect(await surahTexts(2)).toEqual(full);
    expect(fetched).toHaveBeenCalledTimes(1);
  });
});
