import { describe, expect, it } from "vitest";
import { shownTab } from "./tabs";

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
