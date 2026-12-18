import { describe, expect, it } from "vitest";
import { anchorOf, segmentStudyText } from "../study/segments";
import {
  type EntryTarget,
  placeAnnotations,
  quotation,
  type Selection,
  selectSegment,
  stepSelection,
} from "./selection";
import type { Annotation } from "./store";

const text = segmentStudyText("الأول. الثاني. الثالث. الرابع. الخامس. السادس.");
const target: EntryTarget = {
  key: 1001,
  book: 1,
  page: 1,
  name: "كتاب",
  reference: "الفاتحة: ١",
  text,
};

function annotation(id: string, segment: number, count: number, at = 1): Annotation {
  return {
    id,
    key: 1001,
    page: 1,
    book: 1,
    ...anchorOf(text, segment, count),
    color: "benefit",
    note: null,
    createdAt: at,
    updatedAt: at,
  };
}

// The fourth and fifth segments are highlighted already.
const placed = placeAnnotations(text, [annotation("a", 3, 2)]);
const tap = (current: Selection | undefined, segment: number, other = target) =>
  selectSegment(current, "page", other, segment, placed);
const span = (selection?: Selection) =>
  selection && [selection.start, selection.count, selection.annotation];

describe("selecting segments", () => {
  it("selects a whole annotation from any of its segments", () => {
    expect(span(tap(undefined, 4))).toEqual([3, 2, "a"]);
  });

  it("extends to the run between, never across an annotation", () => {
    const first = tap(undefined, 0);
    expect(span(tap(first, 2))).toEqual([0, 3, undefined]);
    // From before the annotation to after it: the tapped segment starts again on its own.
    expect(span(tap(first, 5))).toEqual([5, 1, undefined]);
    // A selected annotation does not grow: a plain segment next to it is a selection of its own.
    expect(span(tap(tap(undefined, 3), 2))).toEqual([2, 1, undefined]);
  });

  it("lets go of a lone segment tapped again, and starts again in another entry", () => {
    expect(tap(tap(undefined, 1), 1)).toBeUndefined();
    expect(span(tap(tap(undefined, 1), 2, { ...target, book: 2 }))).toEqual([2, 1, undefined]);
  });

  it("steps and grows with the keyboard, entering an annotation whole", () => {
    const first = tap(undefined, 1) as Selection;
    expect(span(stepSelection(first, 1, true, placed, 6))).toEqual([1, 2, undefined]);
    expect(span(stepSelection(first, -1, false, placed, 6))).toEqual([0, 1, undefined]);
    const before = tap(undefined, 2) as Selection;
    expect(span(stepSelection(before, 1, true, placed, 6))).toEqual([3, 2, "a"]);
    const last = tap(undefined, 5) as Selection;
    expect(stepSelection(last, 1, false, placed, 6)).toBe(last);
  });
});

describe("finding annotations", () => {
  it("finds them by their text when the entry changed, and draws the older of two that collide", () => {
    const edited = segmentStudyText("مقدمة جديدة. الأول. الثاني. الثالث. الرابع. الخامس. السادس.");
    const found = placeAnnotations(edited, [annotation("b", 3, 1, 2), annotation("a", 3, 2, 1)]);
    expect(found.map((item) => [item.annotation.id, item.start])).toEqual([["a", 4]]);
    // A passage that is gone is not drawn.
    expect(placeAnnotations(segmentStudyText("نص آخر."), [annotation("a", 3, 2)])).toEqual([]);
  });
});

it("quotes a passage with its tafsir and reference", () => {
  expect(quotation("﴿الحمد لله﴾ هو الثناء.", "تفسير السعدي", "الفاتحة: ٢")).toBe(
    "«﴿الحمد لله﴾ هو الثناء.» — تفسير السعدي [الفاتحة: ٢]",
  );
});
