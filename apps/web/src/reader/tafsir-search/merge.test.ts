import { expect, it } from "vitest";
import { mergeHits } from "./merge";
import type { TafsirHit } from "./query";

const hit = (key: number, book: number, others: number[] = [], found = true): TafsirHit => ({
  key,
  page: book < 7 ? 1 : undefined,
  book,
  others,
  snippet: {
    text: "نص",
    highlights: found ? [0, 2] : [],
    cutStart: false,
    cutEnd: false,
    segment: null,
  },
});

it("makes one hit of an ayah both places found, by the better one, with the books and the page of both", () => {
  const { rows, total } = mergeHits([
    { ranking: [2275, 10, 3130, 9], hits: [hit(2275, 1, [2]), hit(3130, 1)] },
    { ranking: [3130, 12, 30039, 4], hits: [hit(3130, 81), hit(30039, 81)] },
  ]);
  // 12 + 9 / 2 comes before 10.
  expect(rows.map(({ key }) => key)).toEqual([3130, 2275, 30039]);
  expect(rows[0]).toMatchObject({ book: 81, others: [1], page: 1 });
  expect(total).toBe(3);
});

it("prefers a book that says the words to one whose ayah matched by its subjects alone", () => {
  const { rows } = mergeHits([
    { ranking: [2275, 10], hits: [hit(2275, 1, [], false)] },
    { ranking: [2275, 3], hits: [hit(2275, 81)] },
  ]);
  expect(rows[0]).toMatchObject({ book: 81, others: [] });
});

it("stops at the first ayah not read yet and names the place to read on, so that no row moves later", () => {
  const server = { ranking: [1001, 9, 1002, 8, 1003, 7], hits: [hit(1001, 1)] };
  const device = { ranking: [1004, 7.5], hits: [hit(1004, 81)] };
  const first = mergeHits([server, device]);
  expect(first.rows.map(({ key }) => key)).toEqual([1001]);
  expect(first.next).toBe(0);
  const all = mergeHits([{ ...server, hits: [hit(1001, 1), hit(1002, 1), hit(1003, 1)] }, device]);
  expect(all.rows.map(({ key }) => key)).toEqual([1001, 1002, 1004, 1003]);
  expect(all.next).toBeUndefined();
});
