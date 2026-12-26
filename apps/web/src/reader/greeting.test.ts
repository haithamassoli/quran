import { expect, test } from "vitest";
import { greeting, NEWS } from "./greeting";

const first = { path: "/", hash: "", back: false, reopens: false, toured: null, news: null };
const updated = { ...first, toured: "1" };

test("a new reader gets the tour, one from before the news gets the news, once", () => {
  expect(greeting(first)).toBe("tour");
  expect(greeting(updated)).toBe("news");
  expect(greeting({ ...updated, news: NEWS })).toBeUndefined();
});

test("a visit that came for something else is not stopped", () => {
  for (const visit of [first, updated]) {
    expect(greeting({ ...visit, path: "/page/2" })).toBeUndefined();
    expect(greeting({ ...visit, hash: "#ayah-2255" })).toBeUndefined();
    expect(greeting({ ...visit, back: true })).toBeUndefined();
  }
  expect(greeting({ ...updated, reopens: true })).toBeUndefined();
});
