import { expect, test } from "vitest";
import { Teacher } from "./teacher";

// The rules are tested in full on the apps' copy (RecitationTest.kt, TeacherTest.kt); this keeps the web's copy in step with it.
const word = (n: number) => 2_006_000 + n;
const omission = (id: string, state: "suspected" | "resolved", due?: true) => ({
  id,
  state,
  due,
  errorClass: "omitted_word" as const,
});

function reading() {
  const teacher = new Teacher();
  for (const n of [1, 2, 3]) teacher.heard(word(1), word(n));
  return teacher;
}

test("a take waits at a missed word until the reader goes back and reads it", () => {
  const teacher = reading();
  expect(teacher.check(omission("a", "suspected"), word(4))).toBeUndefined();
  expect(teacher.heard(word(5), word(5))).toBeUndefined();
  expect(teacher.heard(word(5), word(6))).toBe("stopped");
  expect(teacher.heard(word(5), word(7))).toBeUndefined();
  teacher.heard(word(3), word(3));
  expect(teacher.stop?.word).toBe(word(4));
  teacher.check(omission("a", "resolved"), word(4));
  expect(teacher.heard(word(3), word(5))).toBe("passed");
  expect([...teacher.missed.keys()]).toEqual([word(4)]);
});

test("a reader who pauses soon after the missed word is stopped", () => {
  const teacher = reading();
  teacher.heard(word(5), word(5));
  expect(teacher.check(omission("a", "suspected"), word(4))).toBeUndefined();
  expect(teacher.heard(word(5), word(6))).toBe("stopped");
});

test("a jump of the tracker gives a doubt no head start", () => {
  const teacher = reading();
  teacher.heard(1_002, 1_002);
  teacher.heard(word(5), word(5));
  teacher.check(omission("a", "suspected"), word(4));
  expect(teacher.heard(word(5), word(6))).toBeUndefined();
  teacher.check(omission("a", "resolved"), word(4));
  expect(teacher.heard(word(5), word(7))).toBeUndefined();
});

test("a retry that misses the word again stops again, and a skipped word does not", () => {
  const teacher = reading();
  teacher.heard(word(5), word(5));
  expect(teacher.check(omission("a", "suspected", true), word(4))).toBe("stopped");
  expect(teacher.check(omission("a", "suspected", true), word(4))).toBeUndefined();
  teacher.heard(word(3), word(3));
  expect(teacher.check(omission("b", "suspected", true), word(4))).toBe("stopped");
  teacher.skip();
  expect(teacher.check(omission("c", "suspected", true), word(4))).toBeUndefined();
});

test("a stop ends when the engine takes it back, or the reader goes on for ten words", () => {
  const teacher = reading();
  teacher.check(omission("a", "suspected", true), word(4));
  expect(teacher.check(omission("a", "resolved"), word(4))).toBe("released");
  expect(teacher.missed.size).toBe(0);
  teacher.check(omission("b", "suspected", true), word(5));
  for (let n = 6; n < 15; n++) expect(teacher.heard(word(6), word(n))).toBeUndefined();
  expect(teacher.heard(word(6), word(15))).toBe("released");
  expect(teacher.missed.has(word(5))).toBe(true);
});

test("a doubt that turns into another note under its id no longer stops the reader", () => {
  const teacher = reading();
  teacher.check(omission("a", "suspected", true), word(4));
  const added = { id: "a", state: "confirmed", errorClass: "added_word" } as const;
  expect(teacher.check({ ...added, id: "b" }, word(4))).toBeUndefined();
  expect(teacher.check(added, word(4))).toBe("released");
  for (let n = 5; n < 9; n++) expect(teacher.heard(word(5), word(n))).toBeUndefined();
});

test("a good retry passes when the engine decides on it after the last word", () => {
  const teacher = reading();
  teacher.heard(word(5), word(5));
  teacher.check(omission("a", "suspected", true), word(4));
  teacher.heard(word(3), word(3));
  expect(teacher.heard(word(5), word(5))).toBeUndefined();
  expect(teacher.heard(word(3), word(5))).toBeUndefined();
  expect(teacher.heard(word(6), word(6))).toBeUndefined();
  expect(teacher.check(omission("a", "resolved"), word(4))).toBe("passed");
  expect(teacher.missed.has(word(4))).toBe(true);
});
