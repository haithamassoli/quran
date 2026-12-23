import { expect, test } from "vitest";
import { createFelt, Suspicions } from "./suspicions";

// When a doubt counts is tested with the teacher (teacher.test.ts); this is a take without one.
const word = (n: number) => 2_006_000 + n;
const omission = { id: "a", state: "suspected", errorClass: "omitted_word" } as const;

test("a word left out counts two words later, and one that is read after all does not", () => {
  const suspicions = new Suspicions();
  const read = (n: number) =>
    suspicions.move(word(n)) ? suspicions.overdue(word(n)).map((missed) => missed.word) : [];
  for (const n of [1, 2, 3, 4, 6]) read(n);
  suspicions.check(omission, word(5));
  expect(read(6)).toEqual([]);
  expect(read(7)).toEqual([word(5)]);

  suspicions.check({ ...omission, state: "resolved" }, word(5));
  expect(read(8)).toEqual([]);
});

test("a mistake in the words is felt once, and a note on pronunciation is not", () => {
  const isFelt = createFelt(false);
  expect(isFelt({ word: word(5), kind: "madd_natural" })).toBe(false);
  expect(isFelt({ word: word(5), kind: "omitted_word" })).toBe(true);
  expect(isFelt({ word: word(5), kind: "wrong_word" })).toBe(false);
  expect(isFelt({ word: word(6), kind: "added_word" })).toBe(true);
});

test("the teacher alerts to what it stops at, which an added word is not", () => {
  const isFelt = createFelt(true);
  expect(isFelt({ word: word(5), kind: "omitted_word" })).toBe(false);
  expect(isFelt({ word: word(5), kind: "added_word" })).toBe(true);
});
