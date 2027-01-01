import { describe, expect, it } from "vitest";
import { parseTiming } from "./timing";

// Responses as Wahy serves them: Maher Al-Muaiqly's own alignment of an-Nas (verse-timing/17/114) and Quran.com's
// timings of Abdul Basit's mujawwad al-Fatihah (timing/1/1), its word segments shortened.
const wahyNas =
  '{"ayas":[[1,0],[2,8384],[3,11182],[4,13515],[5,18018],[6,22449]],"start":null,"end":29143}';
const quranComFatihah = JSON.stringify({
  url: "https://download.quranicaudio.com/qdc/abdul_baset/mujawwad/1.mp3",
  ayas: [
    [1, 0, 6300, 1, [[1, 0, 960]]],
    [2, 6300, 16440, 5, [[1, 8000, 8790]]],
    [3, 16440, 25120, 9, [[1, 17820, 20780]]],
    [4, 25120, 32440, 11, [[1, 30770, 32370]]],
    [5, 32440, 43990, 14, [[1, 34140, 35250]]],
    [6, 43990, 53400, 18, [[1, 44840, 45580]]],
    [7, 53400, 78410, 21, [[1, 54950, 56390]]],
  ],
});

describe("parseTiming", () => {
  it("runs each ayah of Wahy's alignment into the next and the last to its end", () => {
    expect(parseTiming("wahy", wahyNas, 6)).toEqual([
      { start: 0, end: 8384 },
      { start: 8384, end: 11182 },
      { start: 11182, end: 13515 },
      { start: 13515, end: 18018 },
      { start: 18018, end: 22449 },
      { start: 22449, end: 29143 },
    ]);
  });

  it("starts the first ayah at an opening Wahy marks", () => {
    const spans = parseTiming("wahy", '{"ayas":[[1,4000],[2,9000]],"start":2500,"end":null}', 2);
    expect(spans).toEqual([
      { start: 2500, end: 9000 },
      { start: 9000, end: null },
    ]);
  });

  it("ends Quran.com's last ayah where it says, skipping the word segments", () => {
    const spans = parseTiming("qurancom", quranComFatihah, 7);
    expect(spans[0]).toEqual({ start: 0, end: 6300 });
    expect(spans[6]).toEqual({ start: 53400, end: 78410 });
  });

  it("gives a skipped ayah the stretch of the one before it", () => {
    const skipped =
      '{"ayas":[[1,0],[2,8384],[4,13515],[5,18018],[6,22449]],"start":null,"end":29143}';
    const spans = parseTiming("wahy", skipped, 6);
    expect(spans[1]).toEqual({ start: 8384, end: 13515 });
    expect(spans[2]).toBe(spans[1]);
    expect(spans[3]).toEqual({ start: 13515, end: 18018 });
  });

  it("plays a skipped last ayah to the end of the file", () => {
    const wahy = parseTiming("wahy", '{"ayas":[[1,0],[2,5003]],"start":null,"end":null}', 3);
    expect(wahy[2]).toEqual({ start: 5003, end: null });
    // Quran.com's last timed ayah ends before the untimed one: the file's end is used instead.
    const quranCom = parseTiming("qurancom", '{"ayas":[[1,0,4000],[2,4000,8000]]}', 3);
    expect(quranCom[1]).toEqual({ start: 4000, end: null });
    expect(quranCom[2]).toBe(quranCom[1]);
  });

  it("takes MP3Quran's ayah zero for the opening and its own end for the last", () => {
    const text = JSON.stringify([
      { ayah: 0, start_time: 0, end_time: 3503 },
      { ayah: 1, start_time: 3920, end_time: 6061, x: null },
      { ayah: 2, start_time: 6460, end_time: 8140 },
    ]);
    expect(parseTiming("mp3quran", text, 2)).toEqual([
      { start: 0, end: 6460 },
      { start: 6460, end: 8140 },
    ]);
    expect(() => parseTiming("mp3quran", text.replace(',"end_time":8140', ""), 2)).toThrow();
    expect(() => parseTiming("mp3quran", '{"error":"none"}', 2)).toThrow();
  });

  it("hears what the reciter repeats with the ayahs around it", () => {
    const parse = (rows: number[][], ayahs: number) =>
      parseTiming("mp3quran", JSON.stringify({ data: { surah: 1, ayahs: rows }, meta: {} }), ayahs);
    // The isti'adha, the basmala, and the second ayah once more after the third.
    const rows = [
      [-1, 0, 900],
      [0, 900, 2000],
      [1, 2100, 3000],
      [2, 3000, 4000],
      [3, 4000, 5000],
      [2, 5000, 6000],
      [3, 6000, 7000],
    ];
    expect(parse(rows, 3)).toEqual([
      { start: 0, end: 3000 },
      { start: 3000, end: 4000 },
      { start: 4000, end: 7000 },
    ]);
    expect(parse([...rows, [4, 8000, 9000]], 4)[2]).toEqual({ start: 4000, end: 8000 });
    // An ayah heard for the first time after a later one is not a repetition.
    expect(() =>
      parse(
        [
          [1, 0, 1000],
          [3, 1000, 2000],
          [2, 2000, 3000],
        ],
        3,
      ),
    ).toThrow();
    // Without the basmala aloud the first ayah timed is the second: both are heard from the beginning.
    const silent = parse(
      [
        [2, 900, 2000],
        [3, 2000, 3000],
      ],
      3,
    );
    expect(silent[0]).toEqual({ start: 0, end: 2000 });
    expect(silent[1]).toBe(silent[0]);
  });

  it("reads Itqan's ayahs by their keys", () => {
    const text = JSON.stringify({
      results: [
        {
          surah_number: 112,
          ayahs_timings: [
            { ayah_key: "112:1", start_ms: 11910, end_ms: 14670, duration_ms: 2760 },
            { ayah_key: "112:2", start_ms: 14670, end_ms: 17363 },
          ],
        },
      ],
      count: 1,
    });
    expect(parseTiming("itqan", text, 2)).toEqual([
      { start: 0, end: 14670 },
      { start: 14670, end: 17363 },
    ]);
    expect(() => parseTiming("itqan", text.replace('"112:2"', "null"), 2)).toThrow();
    expect(() => parseTiming("itqan", '{"results":[]}', 2)).toThrow();
  });

  it("cuts a recitation of Warsh at the ayahs of the mushaf", () => {
    const fatihah = (first: number) =>
      JSON.stringify({
        ayas: [first, 2000, 3000, 4000, 5000, 6000, 7000].map((at, i) => [i + 1, at]),
        start: null,
        end: 9000,
      });
    const openings = [2, 3, 4, 5, 6, 7, 0];
    // The basmala is what comes before the first ayah, and the last ayah of Hafs holds two of Warsh.
    const spans = parseTiming("wahy", fatihah(1000), 7, openings);
    expect(spans.slice(0, 2)).toEqual([
      { start: 0, end: 1000 },
      { start: 1000, end: 2000 },
    ]);
    expect(spans[6]).toEqual({ start: 6000, end: 9000 });
    // MP3Quran also times the end, which the last ayah takes from the one of Warsh inside it.
    const timed = openings.map((_, i) => ({
      ayah: i + 1,
      start_time: (i + 1) * 1000,
      end_time: (i + 1) * 1000 + 900,
    }));
    const last = parseTiming("mp3quran", JSON.stringify(timed), 7, openings)[6];
    expect(last).toEqual({ start: 6000, end: 7900 });
    // Without a time of its own it is heard with the first.
    const joined = parseTiming("wahy", fatihah(0), 7, openings);
    expect(joined[0]).toEqual({ start: 0, end: 2000 });
    expect(joined[1]).toBe(joined[0]);
  });

  it.each([
    ["not JSON", "<html>"],
    ["not an object", "[1,2]"],
    ["no ayahs", '{"ayas":[]}'],
    ["a first ayah missing", '{"ayas":[[2,0],[3,10]]}'],
    ["ayahs out of order", '{"ayas":[[1,0],[3,10],[2,20]]}'],
    ["starts out of order", '{"ayas":[[1,50],[2,10]]}'],
    ["an ayah past the surah", '{"ayas":[[1,0],[2,10],[9,20]]}'],
    ["a fraction", '{"ayas":[[1,0],[2,10.5]]}'],
    ["a row without a start", '{"ayas":[[1,0],[2]]}'],
  ])("refuses %s", (_, text) => {
    expect(() => parseTiming("wahy", text, 3)).toThrow();
  });

  it("refuses an alignment that misses more than three ayahs", () => {
    expect(() => parseTiming("wahy", '{"ayas":[[1,0],[2,10]]}', 6)).toThrow();
    expect(parseTiming("wahy", '{"ayas":[[1,0],[2,10],[3,20]]}', 6)).toHaveLength(6);
  });
});
