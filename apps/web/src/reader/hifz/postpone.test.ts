import { expect, test } from "vitest";
import type { Question } from "./model";
import { type Deck, postponable, postpone, returned, takeBack, waiting } from "./postpone";

const questions = [1, 2, 3].map(
  (ayah): Question => ({ kind: "complete", ayah, first: ayah, last: ayah, options: [] }),
);
const order = (deck: Deck) => deck.questions.map(({ ayah }) => ayah);

test("a question put off is asked once more after the others, and only once", () => {
  const start: Deck = { questions, postponed: 0 };
  const once = postpone(start, 0);
  expect(order(once)).toEqual([2, 3, 1]);
  expect(order(takeBack(once, 0))).toEqual([1, 2, 3]);
  expect(takeBack(once, 0).postponed).toBe(0);

  const twice = postpone(once, 0);
  expect(order(twice)).toEqual([3, 1, 2]);
  expect([returned(twice, 0), returned(twice, 1), returned(twice, 2)]).toEqual([false, true, true]);
  expect(postponable(twice, 1)).toBe(false);
  expect(postpone(twice, 1)).toBe(twice);
  // What a reader who ends the test here never answered of them.
  expect([0, 1, 2, 3].map((answered) => waiting(twice, answered))).toEqual([2, 2, 1, 0]);
  // The one taken back is the last one put off, and the first waits on.
  expect(order(takeBack(twice, 0))).toEqual([2, 3, 1]);
});

test("the only question left cannot be put off", () => {
  expect(postponable({ questions, postponed: 0 }, 2)).toBe(false);
});
