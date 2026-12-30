import { describe, expect, it } from "vitest";
import { shownTab, swiped } from "./tabs";

describe("the tab a segment shows", () => {
  it("is the one chosen when this item has it", () => {
    expect(shownTab(["المعنى", "الإعراب", "الرسم"], "الإعراب")).toBe("الإعراب");
  });

  it("falls back to the first without changing the choice, which the next item that has it shows", () => {
    const choices = { tabs: { word: "القراءات" } };
    expect(shownTab(["المعنى", "الإعراب"], choices.tabs.word)).toBe("المعنى");
    expect(choices.tabs.word).toBe("القراءات");
    expect(shownTab(["المعنى", "القراءات"], choices.tabs.word)).toBe("القراءات");
  });

  it("is the first before any choice, and none when the item has no tab", () => {
    expect(shownTab(new Map([["المختصر", 1]]).keys())).toBe("المختصر");
    expect(shownTab([], "المعنى")).toBeUndefined();
  });
});

describe("a swipe between the tabs", () => {
  const labels = ["المعنى", "الإعراب", "إحصائيات"];

  it("goes to the tab beside, and over the ends of a segment to the near end of the next one", () => {
    expect(swiped("word", labels, "الإعراب", 1)).toEqual({ label: "إحصائيات" });
    expect(swiped("word", labels, "إحصائيات", 1)).toEqual({ segment: "ayah", edge: "first" });
    expect(swiped("ayah", labels, "المعنى", -1)).toEqual({ segment: "word", edge: "last" });
    expect(shownTab(labels, "الإعراب", "last")).toBe("إحصائيات");
  });

  it("passes over a segment with nothing to show, and stops at the ends of the panel", () => {
    expect(swiped("page", [], undefined, 1)).toEqual({ segment: "surah", edge: "first" });
    expect(swiped("word", labels, "المعنى", -1)).toBeUndefined();
    expect(swiped("surah", labels, "إحصائيات", 1)).toBeUndefined();
  });
});
