import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { expect, it } from "vitest";
import { radioCatalog } from "@/lib/quran/radio";

const station = "https://backup.qurango.net/radio/mix#radio=station";

/** The worker (public/sw.js), asked for what a page's sound asks for: the signal of its own request, if it makes one. */
function worker() {
  let listener: ((event: object) => void) | undefined;
  const signals: (AbortSignal | null | undefined)[] = [];
  runInNewContext(readFileSync("public/sw.js", "utf8"), {
    Response,
    URL,
    AbortController,
    fetch: (_: unknown, init?: RequestInit) => {
      signals.push(init?.signal);
      return Promise.resolve(new Response("sound"));
    },
    self: {
      location: { origin: "https://quran.test" },
      addEventListener: (type: string, heard: (event: object) => void) => {
        if (type === "fetch") listener = heard;
      },
    },
  });
  return (url: string, range?: string, clientId = "page") => {
    signals.length = 0;
    let answered = false;
    const headers = new Headers(range ? { Range: range } : {});
    listener?.({
      clientId,
      request: { method: "GET", mode: "no-cors", url, headers },
      respondWith: () => {
        answered = true;
      },
    });
    expect(signals).toHaveLength(answered ? 1 : 0);
    return signals[0];
  };
}

it("ends the first answer of a station once the sound itself is asked for, which passes", () => {
  const ask = worker();
  const probe = ask(station, "bytes=0-1");
  expect(probe?.aborted).toBe(false);
  // Another tab, another station.
  expect(ask(station, undefined, "another page")).toBeUndefined();
  expect(ask(station.replace("mix", "husary"))).toBeUndefined();
  expect(probe?.aborted).toBe(false);
  expect(ask(station)).toBeUndefined();
  expect(probe?.aborted).toBe(true);
  // Played again.
  const again = ask(station, "bytes=0-1");
  expect(again?.aborted).toBe(false);
  ask(station, "bytes=0-1");
  expect(again?.aborted).toBe(true);
});

it("answers nothing else, with or without a range", () => {
  const ask = worker();
  for (const range of [undefined, "bytes=0-", "bytes=0-1445", "bytes=2-3"])
    expect(ask(station, range), range).toBeUndefined();
  const sounds = [
    ...radioCatalog().map(({ url }) => url),
    "https://quran.test/api/recitation/audio/husary/2",
    "https://everyayah.com/data/Husary_128kbps/003001.mp3",
    "https://elsewhere.test/radio/mix#radio=station",
  ];
  for (const url of sounds) expect(ask(url, "bytes=0-1"), url).toBeUndefined();
});
