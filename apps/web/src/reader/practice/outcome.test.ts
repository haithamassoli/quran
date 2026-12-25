import { expect, it } from "vitest";
import { outcomeOf } from "./outcome";

// The cases of the native test (TakeReviewTest): the same take must not be called clean on one of the two alone.
it("calls clean only a take with nothing noted", () => {
  expect(outcomeOf(1, true, 1, true)).toBe("notes");
  expect(outcomeOf(0, true, 1, true)).toBe("slips");
  expect(outcomeOf(0, true, 0, true)).toBe("noneLeft");
  expect(outcomeOf(0, false, 0, false)).toBe("unheard");
  expect(outcomeOf(0, false, 0, true)).toBe("clean");
  expect(outcomeOf(0, false, undefined, true)).toBe("pending");
  expect(outcomeOf(0, false, undefined, false)).toBe("unheard");
});
