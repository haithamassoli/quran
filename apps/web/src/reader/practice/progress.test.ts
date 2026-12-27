import type { PositionEvent } from "@tilawa/core";
import { describe, expect, it } from "vitest";
import type { Word } from "../types";
import { missedAyahs, missedNotes, pageResults, reportNote, TakeMetrics } from "./metrics";
import { dueAyahs, record, training } from "./progress";

describe("review reminders", () => {
  it("counts hints by word and closes the whole ayah without deleting marks", () => {
    const a = record({}, "peek", [1001001, 1001002]);
    expect(dueAyahs({ marks: {}, items: a }).size).toBe(0);
    const b = record(a, "peek", [1001001]);
    expect([...dueAyahs({ marks: {}, items: b })]).toEqual([1001]);
    const marks = { 1001004: true };
    const c = record(b, "master", [1001000]);
    expect(dueAyahs({ marks, items: c }).size).toBe(0);
    expect(dueAyahs({ marks, items: record(c, "peek", [1001001]) }).size).toBe(0);
    expect([...dueAyahs({ marks, items: record(c, "confirm", [1001002]) })]).toEqual([1001]);
  });
  it("collects repeated attempts once and keeps pairs available", () => {
    const items = record({}, "repeat", [1002000, 1002000, 1002000, 1003000]);
    expect([...dueAyahs({ items, marks: {}, comparisons: { "1001|1004": "" } })].sort()).toEqual([
      1001, 1002, 1004,
    ]);
  });
});

/** With as many pages a day as a plan may have. */
const plan = { start: 604, fresh: 10, near: 20, far: 30, since: 100, day: 100, done: [1] };
const taken = { date: 5, seconds: 1, verses: 1, hints: 0, notes: [], similar: [] };

it.each([
  { start: 605 },
  { fresh: 0 },
  { fresh: 11 },
  { near: 21 },
  { far: 31 },
  { since: 1.5 },
  { day: -1 },
  { done: [0] },
  { near: "2" },
  { far: undefined },
])("rejects a plan with %j from storage before invoking the shared scheduler", (wrong) => {
  expect(training.safeParse({ plan }).success).toBe(true);
  expect(training.safeParse({ plan: { ...plan, ...wrong } }).success).toBe(false);
});

it.each([
  ["reports of another type", { reports: "x" }, { reports: [] }],
  [
    "a report that ends before it begins",
    { reports: [{ ...taken, surah: 2, fromAyah: 5, toAyah: 4 }, taken] },
    { reports: [taken] },
  ],
  [
    "a report of a surah without its ayahs",
    { reports: [taken, { ...taken, surah: 2 }] },
    { reports: [taken] },
  ],
  ["pages of another type", { pages: [1] }, { pages: {} }],
  ["a check that is no name", { checks: ["madd", 4] }, {}],
  ["what only a later version knows", { later: 1 }, {}],
])("keeps the plan and the words of a record with %s", (_, damaged, left) => {
  const kept = { plan, items: { 1001: { peeks: { 1: 2 }, confirmed: [0] } } };
  expect(training.parse({ ...kept, ...damaged })).toEqual({ ...kept, ...left });
});

const word = { surah: 1, ayah: 1, word: 1 };
const candidate = { word, span: { start: word, end: word }, confidence: 1, cost: 0, per: 0 };
const event: PositionEvent = {
  type: "position",
  v: 1,
  timeMs: 300,
  referenceVersion: "test",
  expected: null,
  observed: [candidate],
  state: "locked",
};

it("counts distinct ayahs, withdrawals and hints, and saves nothing of what the tracker hesitated between", () => {
  const log = new TakeMetrics();
  log.start();
  log.observe(event, [1001001, 1002002]);
  log.observe(event, [1002002, 1002003]);
  log.observe(
    { ...event, withdrawn: [word], state: "ambiguous", hypotheses: [candidate, candidate] },
    [],
  );
  log.hints.add(1002003);
  log.hints.add(1002003);
  log.stop();
  expect([...log.heardAyahs]).toEqual([1002]);
  const report = log.result({ surah: 1, fromAyah: 1, toAyah: 3 }, [
    reportNote(1002002, "omitted_word"),
  ]);
  expect(report).toEqual({
    surah: 1,
    fromAyah: 1,
    toAyah: 3,
    verses: 1,
    similar: [],
    notes: [{ key: 1002002, reason: "missing" }],
    date: expect.any(Number),
    seconds: expect.any(Number),
    hints: 1,
  });
});

it("follows the voice in order, without what was taken back unless it is read again", () => {
  const log = new TakeMetrics();
  const at = (surah: number, ayah: number, word: number) => ({ surah, ayah, word });
  const read = (from: ReturnType<typeof at>, to: ReturnType<typeof at>, rest = {}) => {
    const best = { ...candidate, word: to, span: { start: from, end: to } };
    log.observe({ ...event, observed: [best], ...rest }, []);
  };
  read(at(2, 58, 1), at(2, 58, 3));
  read(at(2, 58, 1), at(2, 58, 5));
  read(at(7, 161, 5), at(7, 161, 6));
  read(at(2, 58, 6), at(2, 58, 8), { withdrawn: [at(7, 161, 5), at(7, 161, 6)] });
  expect(log.read).toEqual({
    stretches: [
      [2058001, 2058005],
      [2058006, 2058008],
    ],
    withdrawn: [7161005, 7161006],
  });
  read(at(7, 161, 6), at(7, 161, 14));
  expect(log.read.stretches.at(-1)).toEqual([7161006, 7161014]);
  expect(log.read.withdrawn).toEqual([7161005]);
});

it("asks again only for the ayahs that went wrong when a passage is repeated", () => {
  const notes = [reportNote(1002002, "omitted_word"), reportNote(1003001, "ghunna")];
  expect(missedAyahs(notes)).toEqual([1002]);
  expect(missedAyahs([])).toEqual([]);
});

it("takes the basmala back with the opening of al-Baqarah", () => {
  const log = new TakeMetrics();
  log.observe(event, [2001001, 2001002, 2001003, 2001004, 2001005]);
  log.observe({ ...event, withdrawn: [{ surah: 2, ayah: 1, word: 1 }] }, []);
  expect(log.heardAyahs.size).toBe(0);
});

it("judges only a page recited whole, by its mistakes of memory, and follows a dismissed note", () => {
  const log = new TakeMetrics();
  const page = (page: number, surah: number) => ({
    page,
    words: Array.from({ length: 20 }, (_, i) => ({ key: surah * 1_000_000 + 1001 + i }) as Word),
  });
  const [read, begun] = [page(603, 109), page(604, 112)];
  const heard = [...read.words, ...begun.words.slice(0, 8)].map(({ key }) => key);
  const missed = 109001005;
  log.observe(
    event,
    heard.filter((key) => key !== missed),
  );
  log.hints.add(109001009);
  const omission = reportNote(missed, "omitted_word");
  const notes = [omission, reportNote(missed, "wrong_word"), reportNote(109001002, "ghunna")];
  const covered = log.covered([read, begun], notes);
  const at = 5;
  expect(pageResults(covered, notes, at)).toEqual({
    603: { at, words: 20, mistakes: 1, hints: 1 },
  });
  expect(pageResults(covered, notes.slice(2), at)).toEqual({
    603: { at, words: 20, mistakes: 0, hints: 1 },
  });
  // The mushaf's last pages hold several surahs: such a take is named by the first ayah heard.
  expect(log.result(undefined, [])).toMatchObject({ first: 109001, notes: [] });
});

it("keeps a miss of the teacher beside a note on how its word was pronounced, once beside one on memory", () => {
  const missed = [
    { word: 1005001, kind: "skipped_passage" as const },
    { word: 1005002, kind: "wrong_word" as const },
  ];
  const notes = [reportNote(1005001, "short_vowel"), reportNote(1005002, "omitted_word")];
  const left = missedNotes(missed, notes);
  expect(left).toEqual([{ key: 1005001, reason: "skipped" }]);
  const covered = [{ page: 1, keys: [1005001, 1005002, 1005003], hints: 0 }];
  expect(pageResults(covered, [...notes, ...left], 5)[1]?.mistakes).toBe(2);
});

it("drops a damaged page result or a damaged slip or madd alone", () => {
  const good = { at: 5, words: 20, mistakes: 1, hints: 0 };
  const note = { key: 1001001, reason: "wrong", kind: "consonant_qaf_kaf" };
  const madd = { key: 1001002, reason: "wrong", kind: "madd_natural" };
  const result = { date: 5, seconds: 1, verses: 1, hints: 0, similar: [] };
  const parsed = training.parse({
    pages: { 5: good, 6: { ...good, words: -1 }, 605: good },
    reports: [
      {
        ...result,
        notes: [
          { ...note, expected: "ق", heard: "ك" },
          { ...note, expected: "<b>", heard: "ك" },
          { ...note, expected: "ق", heard: 4 },
          { ...madd, madd: "lazim", held: 3 },
          { ...madd, madd: "lazim", held: "3" },
          { ...madd, madd: "a_later_rule", held: 3 },
        ],
      },
    ],
  });
  expect(parsed.pages).toEqual({ 5: good });
  expect(parsed.reports?.[0]?.notes).toEqual([
    { ...note, expected: "ق", heard: "ك" },
    note,
    note,
    { ...madd, madd: "lazim", held: 3 },
    madd,
    madd,
  ]);
});
