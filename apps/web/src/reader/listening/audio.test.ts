import { afterEach, describe, expect, it, vi } from "vitest";
import { formerTimingUrl, recitationUrl, surahAudioUrl, surahTimingUrl } from "@/lib/quran";
import type { Catalog } from "../types";
import {
  downloadComplete,
  downloadSurah,
  hasDownload,
  removeSurahAudio,
  savedAyahs,
} from "./audio";

const catalog = { surahs: [{ surah: 1, count: 2 }] } as Catalog;

/** Cache Storage holding [kept] clips of Al-Husary, whose voice has a file per ayah. */
function device(kept: number | undefined) {
  vi.stubGlobal("caches", {
    has: async (name: string) => kept !== undefined && name === "aywabayan-audio-v1-husary",
    open: async () => ({
      keys: async () =>
        Array.from({ length: kept ?? 0 }, (_, i) => new Request(recitationUrl("husary", 1, i + 1))),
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

  it("is complete with all that a voice of only some surahs recorded", async () => {
    // Saleh Al Talib recorded the last three of these.
    const surahs = [2, 25, 34, 38].map((surah) => ({ surah, count: 5 }));
    const kept = [25, 34];
    const urls = (name: string) =>
      kept.map((surah) =>
        name.startsWith("aywabayan-timing")
          ? // The first is from before MP3Quran's timings moved, and is as good.
            surah === 25
            ? formerTimingUrl("saleh-talib", surah)
            : surahTimingUrl("saleh-talib", surah)
          : surahAudioUrl("saleh-talib", surah),
      );
    vi.stubGlobal("caches", {
      has: async () => true,
      open: async (name: string) => ({
        keys: async () => urls(name).map((url) => new Request(url ?? "")),
      }),
    });
    const whole = { surahs } as Catalog;
    expect(await downloadComplete("saleh-talib", whole)).toBe(false);
    kept.push(38);
    expect(await downloadComplete("saleh-talib", whole)).toBe(true);
  });

  it("fetches only what a surah misses, and deletes a surah without touching the others", async () => {
    const two = {
      surahs: [
        { surah: 1, count: 2 },
        { surah: 2, count: 3 },
      ],
    } as Catalog;
    const files = new Map<string, Response>();
    const cache = {
      keys: async () => [...files.keys()].map((url) => new Request(url)),
      put: async (url: string, response: Response) => void files.set(url, response),
      delete: async (url: string) => files.delete(url),
    };
    vi.stubGlobal("caches", {
      has: async () => true,
      open: async () => cache,
      match: async () => undefined,
    });
    const fetched: string[] = [];
    vi.stubGlobal("fetch", async (url: string) => {
      fetched.push(url);
      return new Response("clip", { headers: { "Content-Type": "audio/mpeg" } });
    });
    files.set(recitationUrl("husary", 1, 1), new Response("clip"));
    files.set(recitationUrl("husary", 2, 1), new Response("clip"));
    const steps: number[] = [];
    await downloadSurah("husary", 2, 3, new AbortController().signal, ({ ayahs }) => {
      steps.push(ayahs);
    });
    expect(fetched.sort()).toEqual([recitationUrl("husary", 2, 2), recitationUrl("husary", 2, 3)]);
    expect(steps).toEqual([1, 2, 3]);
    expect(await savedAyahs("husary", two)).toEqual(
      new Map([
        [1, 1],
        [2, 3],
      ]),
    );
    await removeSurahAudio("husary", 2, 3);
    expect(await savedAyahs("husary", two)).toEqual(new Map([[1, 1]]));
  });
});
