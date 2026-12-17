import { afterEach, describe, expect, it, vi } from "vitest";
import type { Catalog } from "../types";
import { downloadComplete, hasDownload } from "./audio";

const catalog = { surahs: [{ surah: 1, count: 2 }] } as Catalog;

/** Cache Storage holding [kept] clips of Al-Husary, whose voice has a file per ayah. */
function device(kept: number | undefined) {
  vi.stubGlobal("caches", {
    has: async (name: string) => kept !== undefined && name === "aywabayan-audio-v1-husary",
    open: async () => ({
      keys: async () => Array.from({ length: kept ?? 0 }, (_, i) => new Request(`https://a/${i}`)),
    }),
  });
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("a reciter's download", () => {
  it("plays without the network only once every ayah is kept", async () => {
    device(undefined);
    expect(await hasDownload("husary")).toBe(false);
    expect(await downloadComplete("husary", catalog)).toBe(false);
    // An interrupted download leaves its cache, empty or with some of the voice.
    device(0);
    expect(await hasDownload("husary")).toBe(true);
    expect(await downloadComplete("husary", catalog)).toBe(false);
    device(1);
    expect(await downloadComplete("husary", catalog)).toBe(false);
    device(2);
    expect(await downloadComplete("husary", catalog)).toBe(true);
  });
});
