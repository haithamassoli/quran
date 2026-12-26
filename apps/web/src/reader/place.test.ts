import { expect, it } from "vitest";
import { fakeBrowser } from "./fake-browser";
import { leftPage, pageKey, pageTimeKey, rememberPage } from "./place";

const stored = fakeBrowser();

it("dates a page only when the reader turns to it, so that opening the site outdoes no other device", () => {
  // A new browser opens on the first page by itself.
  expect(leftPage()).toBe(1);
  rememberPage(1);
  expect(stored.size).toBe(0);

  stored.set(pageKey, "50").set(pageTimeKey, "1000");
  expect(leftPage()).toBe(50);
  // The sync brought the place of another device before the reader touched anything.
  stored.set(pageKey, "90").set(pageTimeKey, "2000");
  rememberPage(50);
  expect([stored.get(pageKey), stored.get(pageTimeKey)]).toEqual(["90", "2000"]);
  rememberPage(51);
  expect(stored.get(pageKey)).toBe("51");
  expect(Number(stored.get(pageTimeKey))).toBeGreaterThan(2000);
});
