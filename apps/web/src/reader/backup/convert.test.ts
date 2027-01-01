import { expect, it } from "vitest";
import { emptyHifz, emptyWird } from "@/lib/quran";
import type { Annotation } from "../annotations/store";
import { training } from "../practice/progress";
import { checked, collect, restore } from "./convert";

const ayah = { key: 2001, page: 2, at: 100 };
const annotation: Annotation = {
  id: "a",
  key: 2001,
  page: 2,
  book: 49,
  segment: 3,
  count: 2,
  quote: "نص",
  quoteKey: "نص",
  beforeKey: "",
  afterKey: "بعد",
  color: "benefit",
  note: "تعليق",
  createdAt: 200,
  updatedAt: 300,
};
const downloads = { tafsirs: ["qurtubi"], reciters: ["husary"] };
const stores: Record<string, string> = {
  "aywabayan.bookmarks": JSON.stringify([
    { id: 0, color: "red", name: "", placed: ayah },
    { id: 1, color: "blue", name: "حفظ" },
    { id: 2, color: "purple", name: "تفسير", placed: { ...ayah, book: 49 } },
  ]),
  "aywabayan.saved": JSON.stringify([
    ayah,
    { ...ayah, note: "تذكير", at: 110 },
    { ...ayah, book: 0 },
    { ...ayah, book: -1, note: "سبب" },
    { ...ayah, book: 49 },
  ]),
  "aywabayan.history": JSON.stringify([{ start: 1, page: 2, at: 50 }]),
  "reader-page": "2",
  "reader-mode": "tafsir",
  "aywabayan.practice": JSON.stringify({
    seconds: 1.3,
    color: "gray",
    byWord: true,
    hideNumbers: true,
    teacher: true,
    vibration: false,
    checks: ["letters", "madd"],
    pages: { 2: { at: 120, words: 40, mistakes: 1, hints: 2 } },
    marks: { 2001001: { page: 2, color: "blue" } },
    comparisons: { "1002|2001": "حفظ" },
    items: { 2001: { peeks: { 1: 3 }, retries: 2, confirmed: [0, 1] }, 1002: { mastered: true } },
    plan: { start: 10, since: 20000, fresh: 1, near: 3, far: 5, day: 20001, done: [11] },
    reports: [
      {
        surah: 2,
        fromAyah: 1,
        toAyah: 3,
        date: 123,
        seconds: 20,
        verses: 2,
        hints: 1,
        notes: [
          { key: 2001001, reason: "missing" },
          {
            key: 2001002,
            reason: "wrong",
            kind: "consonant_qaf_kaf",
            expected: "ق",
            heard: "ك",
          },
          { key: 2001003, reason: "wrong", kind: "madd_natural", madd: "muttasil", held: 3 },
        ],
        similar: [2002],
      },
    ],
  }),
  "aywabayan.hifz": emptyHifz()
    .after(JSON.stringify({ type: "know", known: [{ unit: 5, strength: "fair" }] }), 20000)
    .stored(),
  "aywabayan.wird": emptyWird()
    .after(
      JSON.stringify({
        type: "goal",
        kind: "reading",
        unit: "pages",
        amounts: [5, 5, 5, 5, 5, 0, 5],
      }),
      20000,
    )
    .after(JSON.stringify({ type: "add", day: 20000, pages: 3 }), 20000)
    .stored(),
  "listening-ayah-2": "2",
  "listening-ayah-114": "6",
  "listening-surah": "114",
  "listening-speed": "1.35",
  "listening-reader": "husary",
  "listening-scene": "ink",
  "listening-shuffle": "reciter",
  "listening-favorite-reciters": JSON.stringify(["husary", "of-a-newer-version"]),
  "listening-favorite-excerpts": JSON.stringify(["tvquran-707"]),
  "radio-favorites": JSON.stringify(["saudi", "of-a-newer-version"]),
  theme: "dark",
  "reader-black": "0",
  "reader-white": "0",
  "reader-cream": "1",
  "reader-ornaments": "blue",
  "reader-tajweed-focus": "qalqalah",
  "reader-textScale": "1.25",
  "reader-tafsirScale": "1.5",
  "reader-topics": "1",
  "reader-similarMarks": "1",
  "reader-similarEverywhere": "1",
  "reader-wake": "1",
  "reader-vertical": "0",
  "aywabayan.tafsir": JSON.stringify({ books: [1, 0, -1, 49] }),
  "aywabayan.share": JSON.stringify({
    format: "text",
    script: "partial",
    tafsir: 49,
    imageTheme: "dark",
    showAppName: false,
    link: false,
  }),
};
const exportWeb = () => collect((key) => stores[key] ?? null, [annotation], downloads);

it("round-trips the web stores through the phone validator without conflating marks on the same ayah", () => {
  const { backup } = checked(JSON.stringify(exportWeb()));
  expect(backup.saved.map((row) => row.source)).toEqual([
    null,
    null,
    "@irab",
    "@nozool",
    "qurtubi",
  ]);
  expect(backup.display).toMatchObject({
    compactSpread: null,
    blackBackground: false,
    whiteBackground: false,
    creamBackground: true,
    ornaments: "blue",
    tajweedFocus: "qalqalah",
    tafsirSelection: ["mokhtasar", "@irab", "@nozool", "qurtubi"],
  });
  expect(backup.listening).toMatchObject({ speed: 135, positions: { "2": 2, "114": 6 } });
  expect(backup.memorization).toMatchObject({
    tenths: 13,
    // An app without the groups reads this one instead.
    pronunciation: true,
    checks: ["letters", "madd"],
    pages: [{ page: 2, at: 120, words: 40, mistakes: 1, hints: 2 }],
    hideGuides: false,
    hideNumbers: true,
    teacher: true,
    vibration: false,
    marks: { "2:1:1": { page: 2, color: "blue" } },
    comparisons: { "1:2|2:1": "حفظ" },
    review: {
      peeks: { "2:1:1": 3 },
      confirmed: ["2:1", "2:1:1"],
      retries: { "2:1": 2 },
      mastered: ["1:2"],
    },
    reports: [
      {
        first: null,
        range: { surah: 2, fromAyah: 1, toAyah: 3 },
        warnings: [
          { word: "2:1:1", kind: "omitted_word", expected: null, heard: null, madd: null },
          { word: "2:1:2", kind: "consonant_qaf_kaf", expected: "ق", heard: "ك" },
          { word: "2:1:3", kind: "madd_natural", expected: null, madd: "muttasil", held: 3 },
        ],
      },
    ],
  });
  expect(backup.downloads).toEqual(downloads);
  const { local, annotations, skipped } = restore(backup);
  expect(skipped).toBe(0);
  expect(annotations).toEqual([annotation]);
  expect(local["listening-ayah-1"]).toBeNull();
  for (const [key, value] of Object.entries(stores)) {
    if (key.startsWith("aywabayan."))
      expect(JSON.parse(local[key] ?? "null"), key).toEqual(JSON.parse(value));
    else expect(local[key], key).toBe(value);
  }
});

it("keeps a phone report's first ayah and detailed warnings even beside a broken report", () => {
  const phone = exportWeb();
  phone.source = "android";
  phone.memorization.pronunciation = true;
  const report = {
    timestamp: 999,
    first: "2:1",
    range: null,
    seconds: 10,
    ayahs: 1,
    hints: 0,
    warnings: [
      {
        word: "2:1:1",
        kind: "short_vowel",
        expected: "\u064E",
        heard: null,
        madd: null,
        held: null,
      },
      { word: "2:1:2", kind: "future_kind", expected: null, heard: null, madd: "lazim", held: 1 },
    ],
    ambiguous: ["2:2"],
  };
  phone.memorization.reports = [report];
  const { local, annotations } = restore(checked(JSON.stringify(phone)).backup);
  const progress = JSON.parse(local["aywabayan.practice"] ?? "{}");
  progress.reports.unshift({ date: "invalid" });
  const parsed = training.parse(progress);
  expect(parsed.reports).toHaveLength(1);
  expect(parsed.reports?.[0]?.first).toBe(2001);
  expect(parsed.plan?.done).toEqual([11]);
  expect(parsed.items?.[2001]?.retries).toBe(2);
  const again = collect((key) => local[key] ?? null, annotations, downloads);
  expect(checked(JSON.stringify(again)).backup.memorization.reports).toEqual([report]);
});

it.each([
  [true, ["letters", "vowels", "madd", "tafkheem", "ghunna", "qalqalah"]],
  [false, undefined],
])(
  "reads the one pronunciation choice of an older file (%s) as groups",
  (pronunciation, checks) => {
    const old = exportWeb();
    Object.assign(old.memorization, { pronunciation, checks: undefined, pages: undefined });
    const { local } = restore(checked(JSON.stringify(old)).backup);
    const progress = JSON.parse(local["aywabayan.practice"] ?? "{}");
    expect(progress.checks).toEqual(checks);
    expect(progress.pages).toBeUndefined();
  },
);

it("starts the record again from its pages when an older file has none, or this one cannot be read", () => {
  const old = exportWeb();
  Object.assign(old.memorization, { hifz: undefined });
  Object.assign(old.reading, { wird: undefined });
  const { local } = restore(checked(JSON.stringify(old)).backup);
  expect(local["aywabayan.hifz"]).toBeNull();
  // Unlike the record of memorization, «وردي» cannot be rebuilt from anything: this browser's own stays.
  expect(local).not.toHaveProperty("aywabayan.wird");
  // An empty one says as little, except in the copy that undoes an import: this browser had none.
  Object.assign(old.reading, { wird: {} });
  const empty = checked(JSON.stringify(old)).backup;
  expect(restore(empty).local).not.toHaveProperty("aywabayan.wird");
  expect(restore(empty, true).local["aywabayan.wird"]).toBeNull();
  const damaged = { ...stores, "aywabayan.hifz": '{"units":' };
  const file = collect((key) => (damaged as typeof stores)[key] ?? null, [], downloads);
  expect(checked(JSON.stringify(file)).backup.memorization.hifz ?? null).toBeNull();
});

it("leaves the stars of the voices alone when an older file says nothing of them", () => {
  const old = exportWeb();
  Object.assign(old.listening, {
    favoriteReciters: undefined,
    favoriteExcerpts: [],
    favoriteRadio: null,
  });
  const { local } = restore(checked(JSON.stringify(old)).backup);
  expect(local).not.toHaveProperty("listening-favorite-reciters");
  expect(local["listening-favorite-excerpts"]).toBe("[]");
  expect(local).not.toHaveProperty("radio-favorites");
});

it("skips an unsupported tafsir without turning its note into an ayah note", () => {
  const phone = exportWeb();
  phone.source = "ios";
  phone.saved.push({
    ayah: "2:1",
    page: 2,
    source: "future-tafsir",
    note: "تفسير",
    updatedAt: 222,
  });
  const { local, skipped } = restore(checked(JSON.stringify(phone)).backup);
  expect(skipped).toBe(1);
  expect(JSON.parse(local["aywabayan.saved"] ?? "null")).toEqual(
    JSON.parse(stores["aywabayan.saved"] ?? "null"),
  );
});
