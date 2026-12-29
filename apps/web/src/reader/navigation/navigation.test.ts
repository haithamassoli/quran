import { describe, expect, it } from "vitest";
import type { Annotation } from "../annotations/store";
import {
  allNotes,
  highlights,
  isOn,
  lastUsedSlot,
  marksOf,
  placeOn,
  putBack,
  recordPage,
  type Slot,
  savedMark,
  slotOn,
  toggledOn,
  upsertAyah,
  validSaved,
} from "./library";
import { markGroups } from "./mark-groups";
import { noteGroups, viewWithin } from "./note-groups";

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

describe("marks on a tafsir", () => {
  const ayah = { key: 2067, page: 10 };

  it("loads rows saved before tafsirs had marks as the ayah's own, and refuses a malformed book", () => {
    const old = { key: 2067, page: 10, at: 5, note: "قديمة" };
    expect(validSaved(old)).toBe(true);
    expect(marksOf([old], 2067).note).toBe(old);
    expect(marksOf([old], 2067, 1).note).toBeUndefined();
    expect(validSaved({ ...old, book: 1.5 })).toBe(false);
    expect(validSaved({ ...old, book: -1 })).toBe(true);
  });

  it("keeps a tafsir's star and note apart from the ayah's, and from another tafsir's", () => {
    const own = { ...ayah, at: 1 };
    const tafsir = { ...placeOn(ayah, 1, 2), note: "على المختصر" };
    const irab = placeOn(ayah, 0, 3);
    let saved = upsertAyah(upsertAyah(upsertAyah([], own), tafsir), irab);
    expect(saved).toHaveLength(3);
    saved = upsertAyah(saved, { ...tafsir, note: "تعديل", at: 4 });
    expect(saved).toHaveLength(3);
    expect(marksOf(saved, 2067)).toEqual({ favorite: own, note: undefined });
    expect(marksOf(saved, 2067, 1).note?.note).toBe("تعديل");
    expect(marksOf(saved, 2067, 0)).toEqual({ favorite: irab, note: undefined });
  });

  it("writes a book only on a tafsir's place", () => {
    expect(JSON.parse(JSON.stringify(placeOn(ayah, undefined, 7)))).toEqual({ ...ayah, at: 7 });
    expect(placeOn(ayah, -1, 7)).toEqual({ ...ayah, at: 7, book: -1 });
  });

  it("leaves the ayah untinted for a tafsir's star or note, but tints it for a bookmark on the tafsir", () => {
    const placed = placeOn(ayah, 1, 9);
    const slots = [
      { id: 1, name: "", color: "blue" as const, placed },
      { id: 2, name: "", color: "red" as const },
    ];
    const tints = highlights(slots, [
      { key: 2068, page: 10, at: 1, book: 1 },
      { key: 2069, page: 10, at: 2, book: 1, note: "ملاحظة" },
    ]);
    expect(tints.get(2067)).toBe("var(--highlight-blue)");
    expect(tints.has(2068)).toBe(false);
    expect(tints.has(2069)).toBe(false);
    expect(slotOn(slots, 2067, 1)?.id).toBe(1);
    expect(slotOn(slots, 2067)).toBeUndefined();
    expect(JSON.parse(JSON.stringify(slots[0]))).toEqual(slots[0]);
  });
});

describe("the bookmark offered at once on an ayah", () => {
  const ayah = { page: 3, key: 2005 };
  const slots: Slot[] = [
    { id: 1, name: "", color: "red" },
    { id: 2, name: "", color: "green", placed: { key: 1007, page: 1, at: 300 } },
    { id: 3, name: "", color: "blue", placed: { key: 2005, page: 3, at: 100 } },
  ];

  it("is the one placed last, or the first before any is placed", () => {
    expect(lastUsedSlot(slots)?.id).toBe(2);
    expect(lastUsedSlot(slots.map(({ placed: _, ...slot }) => slot))?.id).toBe(1);
    expect(lastUsedSlot([])).toBeUndefined();
  });

  it("moves to the ayah from elsewhere and comes off it on a second press", () => {
    const [, green, blue] = slots as [Slot, Slot, Slot];
    const moved = toggledOn(green, ayah, undefined, 400);
    expect(moved.placed).toEqual({ key: 2005, page: 3, at: 400 });
    expect(isOn(moved, 2005)).toBe(true);
    expect(toggledOn(moved, ayah, undefined, 500).placed).toBeUndefined();
    expect(toggledOn(blue, ayah).placed).toBeUndefined();
  });

  it("moves from one of the ayah's tafsirs to the ayah, and comes off when pressed on that tafsir", () => {
    const onTafsir: Slot = {
      id: 4,
      name: "",
      color: "yellow",
      placed: { ...ayah, at: 1, book: 0 },
    };
    expect(isOn(onTafsir, 2005)).toBe(false);
    expect(toggledOn(onTafsir, ayah, undefined, 2).placed).toEqual({ key: 2005, page: 3, at: 2 });
    expect(toggledOn(onTafsir, ayah, 0).placed).toBeUndefined();
  });
});

describe("a bookmark put back where it was", () => {
  const before: Slot = {
    id: 2,
    name: "",
    color: "green",
    placed: { key: 1007, page: 1, at: 300, book: 1 },
  };
  const other: Slot = { id: 1, name: "", color: "red" };
  const moved = toggledOn(before, { page: 3, key: 2005 }, undefined, 400);

  it("has its tafsir and its time again, and keeps the name given to it since", () => {
    expect(putBack([other, { ...moved, name: "ختمتي" }], moved, before)).toEqual([
      other,
      { ...before, name: "ختمتي" },
    ]);
    const taken = toggledOn(before, { page: 1, key: 1007 }, 1);
    expect(putBack([taken], taken, before)).toEqual([before]);
  });

  it("stays where it is once it was moved again, or is gone", () => {
    const again = toggledOn(moved, { page: 4, key: 2020 }, undefined, 500);
    expect(putBack([again], moved, before)).toBeUndefined();
    expect(putBack([other], moved, before)).toBeUndefined();
    // Taken off, deleted by a sync, and its number given to a bookmark made on another device.
    const taken: Slot = { ...before, uid: "mine", placed: undefined };
    expect(putBack([{ ...taken, uid: "theirs" }], taken, before)).toBeUndefined();
  });
});

it("lists the notes on tafsir passages, coloured or not, among the others by date", () => {
  const own = { key: 1001, page: 1, at: 20, note: "على الآية" };
  const passage = (id: string, updatedAt: number, note: string | null) =>
    ({ id, key: 2001, page: 2, book: 1, color: null, note, createdAt: 1, updatedAt }) as Annotation;
  const notes = allNotes(
    [own, { key: 1002, page: 1, at: 40 }],
    [passage("new", 30, "على الجملة"), passage("old", 10, "أقدم"), passage("bare", 50, null)],
  );
  expect(notes.map((row) => row.passage?.id ?? row.key)).toEqual(["new", 1001, "old"]);
  expect(notes[0]).toMatchObject({ page: 2, key: 2001, book: 1, note: "على الجملة", at: 30 });
});

describe("the notes' filters and orders", () => {
  const passage = (book: number, color: Annotation["color"]) => ({ book, color }) as Annotation;
  const ayah = { key: 18010, page: 294, at: 50, note: "على الآية" };
  const whole = { key: 2186, page: 28, at: 40, note: "على التفسير", book: 0 };
  const review = {
    key: 13028,
    page: 252,
    at: 30,
    note: "",
    book: 1,
    passage: passage(1, "review"),
  };
  const plain = { key: 7001, page: 151, at: 20, note: "", book: 1, passage: passage(1, null) };
  const benefit = {
    key: 2186,
    page: 28,
    at: 10,
    note: "",
    book: 0,
    passage: passage(0, "benefit"),
  };
  const notes = [ayah, whole, review, plain, benefit];
  const day = (at: number) => (at > 25 ? "اليوم" : "أمس");

  it("counts a note on a passage as its tafsir's, «إعراب الآية» (0) included", () => {
    const shown = (view: Parameters<typeof noteGroups>[1]) =>
      noteGroups(notes, view, day).flatMap((group) => group.rows);
    expect(shown({ scope: "ayahs", order: "newest" })).toEqual([ayah]);
    expect(shown({ scope: "tafsirs", order: "newest" })).toEqual([whole, review, plain, benefit]);
    expect(shown({ scope: "tafsirs", book: 0, order: "newest" })).toEqual([whole, benefit]);
  });

  it("heads the newest by their day, and the colours by theirs, those without one last", () => {
    expect(noteGroups(notes, { scope: "all", order: "newest" }, day)).toEqual([
      { day: "اليوم", rows: [ayah, whole, review] },
      { day: "أمس", rows: [plain, benefit] },
    ]);
    expect(noteGroups(notes, { scope: "all", order: "color" }, day)).toEqual([
      { color: "benefit", rows: [benefit] },
      { color: "review", rows: [review] },
      { color: null, rows: [ayah, whole, plain] },
    ]);
    expect(noteGroups(notes, { scope: "all", order: "mushaf" }, day)).toEqual([
      { rows: [whole, benefit, plain, review, ayah] },
    ]);
  });

  it("puts a highlight changed today above those made after it", () => {
    const rows = [
      { key: 2, at: 10 },
      { key: 1, at: 30 },
    ];
    expect(markGroups(rows, "newest", day, (row) => row)).toEqual([
      { day: "اليوم", rows: [rows[1]] },
      { day: "أمس", rows: [rows[0]] },
    ]);
  });

  it("drops a choice the notes no longer offer", () => {
    const view = { scope: "tafsirs", book: 0, order: "color" } as const;
    expect(viewWithin(view, notes)).toEqual(view);
    expect(viewWithin(view, [ayah, plain])).toEqual({ scope: "tafsirs", order: "newest" });
    expect(viewWithin(view, [ayah])).toEqual({ scope: "all", order: "newest" });
  });
});
