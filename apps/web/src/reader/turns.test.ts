import { describe, expect, it } from "vitest";
import { firstOf, readingKey, viewOf } from "./turns";

describe("the reading keys", () => {
  it("turn forward with the left arrow, as a page read from the right", () => {
    expect(readingKey({ key: "ArrowLeft", shiftKey: false })).toBe("next");
    expect(readingKey({ key: "ArrowRight", shiftKey: false })).toBe("previous");
  });

  it("go back with Shift and Space, and on with Space alone", () => {
    expect(readingKey({ key: " ", shiftKey: false })).toBe("next");
    expect(readingKey({ key: " ", shiftKey: true })).toBe("previous");
    expect(readingKey({ key: "a", shiftKey: false })).toBeUndefined();
  });
});

describe("the views of the turning pages", () => {
  it("put an odd page on the right of two facing pages, and keep a link to the left one in the same view", () => {
    expect(viewOf(3, 2)).toBe(1);
    expect(viewOf(4, 2)).toBe(1);
    expect(firstOf(viewOf(4, 2), 2)).toBe(3);
    expect(viewOf(604, 2)).toBe(301);
  });

  it("give every page a view of its own one page at a time", () => {
    expect(viewOf(1, 1)).toBe(0);
    expect(firstOf(viewOf(604, 1), 1)).toBe(604);
  });
});
