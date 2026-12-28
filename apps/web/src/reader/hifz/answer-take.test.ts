import type { CheckerEvent, PositionEvent } from "@tilawa/core";
import { expect, test } from "vitest";
import { AnswerTake, AnswerWords } from "./answer-take";
import type { Question } from "./model";

// What is made of the words is tested in shared/core (HifzHeardTest), and an exam's stops in full on the apps' copy
// (AnswerTakeTest.kt); this keeps the way from the engine's events to both in step with them.
const row = (ayah: number, text: string) => ({
  key: 89_000 + ayah,
  surah: 89,
  ayah,
  page: 593,
  section: 1,
  text,
});
const rows = [row(2, "ا ب ج د"), row(3, "ه و ز"), row(4, "ح ط ي")];
const words = new AnswerWords(rows, 2);
const question: Question = { kind: "complete", ayah: 5995, first: 5995, last: 5997, options: [] };

const ref = (ayah: number, word: number) => ({ surah: 89, ayah, word });
const heard = (from: [number, number], to: [number, number]) =>
  ({
    type: "position",
    state: "locked",
    observed: [{ word: ref(...to), span: { start: ref(...from), end: ref(...to) } }],
  }) as unknown as PositionEvent;
const check = (id: string, state: string, at: [number, number], errorClass = "omitted_word") =>
  ({
    type: "checker",
    id,
    state,
    errorClass,
    due: true,
    location: ref(...at),
  }) as unknown as CheckerEvent;

function reciting(...events: Parameters<AnswerTake["receive"]>[0][]) {
  const take = new AnswerTake(words, false);
  for (const event of events) take.receive(event);
  return take.heard(question, 3);
}

test("an answer is judged by its words across ayahs, without those the question gave", () => {
  const whole = reciting(heard([2, 1], [4, 3]), check("a", "confirmed", [2, 1]));
  expect(whole).toMatchObject({ grade: "strong", faults: [], unheard: [] });
  // The fifth word of the line is the first of the second ayah.
  const slip = reciting(heard([2, 1], [4, 3]), check("a", "confirmed", [3, 1], "wrong_word"));
  expect(slip).toMatchObject({ grade: "fair", faults: [4], ayahs: [5996] });
});

test("only what the engine still says at the end is a mistake, and an added word leaves its neighbour right", () => {
  const taken = reciting(
    heard([2, 1], [4, 3]),
    check("a", "confirmed", [3, 1]),
    check("a", "resolved", [3, 1]),
    check("b", "suspected", [3, 2]),
    check("c", "confirmed", [3, 3], "added_word"),
  );
  expect(taken).toMatchObject({ grade: "strong", faults: [] });
});

test("silence is no mistake", () => {
  expect(reciting().grade).toBeNull();
});

test("an exam stops at a missed word but not at one on the screen, and gives it when asked", () => {
  let stops = 0;
  const take = new AnswerTake(words, true, () => {
    stops++;
  });
  take.receive(check("a", "confirmed", [2, 2], "wrong_word"));
  expect([stops, take.stopped]).toEqual([0, undefined]);
  take.receive(heard([2, 1], [2, 4]));
  take.receive(check("b", "confirmed", [3, 1], "wrong_word"));
  expect([stops, take.stopped]).toEqual([1, 4]);
  expect(words.before(4)).toBe("ب ج د");
  take.tell();
  expect([take.stopped, take.told]).toEqual([undefined, 4]);
  take.receive(heard([3, 1], [4, 3]));
  expect(take.told).toBeUndefined();
  take.finish();
  expect(take.heard(question, 3)).toMatchObject({ faults: [4], prompts: 0, openings: 1 });
});

test("the words come out as they are read, a gap stays hidden, and the end of what was asked ends the take", () => {
  const take = new AnswerTake(words, false);
  take.receive(heard([2, 1], [2, 4]));
  take.receive(heard([3, 2], [3, 3]));
  expect([take.read, take.at]).toEqual([[0, 1, 2, 3, 5, 6], 6]);
  expect(take.through(question, 2, 3)).toBe(false);
  take.receive(heard([4, 1], [4, 3]));
  expect(take.through(question, 2, 3)).toBe(true);
  expect([3, 4, 9].map((place) => words.endOf(place))).toEqual([2, undefined, 4]);
});
