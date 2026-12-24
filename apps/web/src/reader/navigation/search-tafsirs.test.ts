import { expect, it, vi } from "vitest";
import { snippetPieces } from "./search-tafsirs";

vi.mock("next/font/google", () => ({ Alexandria: () => ({}), Amiri: () => ({}) }));

const quoted = (text: string, highlights: number[] = []) =>
  snippetPieces({ text, highlights }).flatMap(({ quote, text }) => (quote ? [text] : []));

it("sets the quotations of a snippet apart, with those its cut left without a bracket", () => {
  expect(quoted("أي ﴿الربا﴾ وهو")).toEqual(["﴿الربا﴾"]);
  expect(quoted("الربا﴾ وهو ﴿الزيادة")).toEqual(["الربا﴾", "﴿الزيادة"]);
  // Text without any bracket is the book's own.
  expect(quoted("الربا هو الزيادة")).toEqual([]);
});

it("keeps the words found inside a quotation in it, and the whole text in order", () => {
  const text = "أي ﴿يأكلون الربا﴾ وهو";
  const at = text.indexOf("الربا");
  const pieces = snippetPieces({ text, highlights: [at, at + 5] });
  expect(pieces.map((piece) => piece.text).join("")).toBe(text);
  expect(pieces.filter(({ found }) => found)).toEqual([
    { start: at, text: "الربا", quote: true, found: true },
  ]);
});
