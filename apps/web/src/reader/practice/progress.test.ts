import type { PositionEvent } from "@tilawa/core";
import { describe, expect, it } from "vitest";
import { TakeMetrics } from "./metrics";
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
  it("rejects invalid plans from storage before invoking the shared scheduler", () => {
    expect(
      training.safeParse({
        plan: { start: 605, fresh: 0, near: 2, far: 3, since: 100, day: 100, done: [] },
      }).success,
    ).toBe(false);
  });
});

it("counts distinct ayahs, withdrawals, hints and ambiguity without storing audio", () => {
  const log = new TakeMetrics();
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
    { word: { key: 1002002 }, kind: "omitted_word" },
  ]);
  expect(report).toEqual({
    surah: 1,
    fromAyah: 1,
    toAyah: 3,
    verses: 1,
    similar: [1001],
    notes: [{ key: 1002002, reason: "missing" }],
    date: expect.any(Number),
    seconds: expect.any(Number),
    hints: 1,
  });
});
