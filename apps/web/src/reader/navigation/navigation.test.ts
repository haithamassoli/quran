import { describe, expect, it } from "vitest";
import { highlights, recordPage, savedMark, upsertAyah } from "./library";

describe("reading history", () => {
  it("turns within a session, starts another on a jump and resumes the old one", () => {
    const start = recordPage([], null, 4, 1);
    const next = recordPage(start, 4, 5, 2);
    expect(next).toEqual([{ start: 4, page: 5, at: 2 }]);
    const jumped = recordPage(next, 5, 100, 3);
    expect(jumped).toEqual([{ start: 100, page: 100, at: 3 }, ...next]);
    expect(recordPage(jumped, 100, 5, 4)).toEqual([{ start: 4, page: 5, at: 4 }, jumped[0]]);
  });

  it("keeps the most recent twenty sessions", () => {
    let rows = recordPage([], null, 1, 1);
    for (let i = 3; i <= 45; i += 2) rows = recordPage(rows, i - 2, i, i);
    expect(rows).toHaveLength(20);
    expect(rows.at(-1)?.page).toBe(7);
  });
});

it("tints each ayah with its last placed bookmark, regardless of slot order", () => {
  const colors = highlights([
    { id: 1, name: "", color: "green", placed: { key: 1001, page: 1, at: 200 } },
    { id: 2, name: "", color: "yellow" },
    { id: 3, name: "", color: "red", placed: { key: 1001, page: 1, at: 100 } },
  ]);
  expect(colors.size).toBe(1);
  expect(colors.get(1001)).toBe("var(--highlight-green)");
});

it("edits one note without changing the favorite or keeping a stale draft", () => {
  const favorite = { key: 1001, page: 1, at: 1 };
  const note = { ...favorite, note: "first draft", at: 2 };
  const other = { key: 1002, page: 1, at: 3 };
  const edit = { ...note, note: "new draft", at: 4 };
  const saved = upsertAyah([other, note, favorite], edit);
  expect(saved).toEqual([edit, other, favorite]);
});

it("marks a favorite gold and a note teal, a bookmark over both and a note over a star", () => {
  const colors = highlights(
    [{ id: 1, name: "", color: "blue", placed: { key: 1003, page: 1, at: 50 } }],
    [
      { key: 1001, page: 1, at: 1 },
      { key: 1002, page: 1, at: 2 },
      { key: 1002, page: 1, at: 3, note: "تدبّر" },
      { key: 1003, page: 1, at: 4, note: "مراجعة" },
    ],
  );
  expect(colors.get(1001)).toBe("var(--highlight-favorite)");
  expect(colors.get(1002)).toBe("var(--highlight-note)");
  expect(colors.get(1003)).toBe("var(--highlight-blue)");
  expect([1001, 1002, 1003].map((key) => savedMark(colors.get(key) ?? ""))).toEqual([
    "favorite",
    "note",
    "bookmark",
  ]);
});
