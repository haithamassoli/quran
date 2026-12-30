import { expect, it, vi } from "vitest";
import { fakeBrowser } from "../fake-browser";
import { type Offer, offerNow } from "./model";

fakeBrowser();
/** The store of a tab of its own. */
async function tab() {
  vi.resetModules();
  return import("./store");
}

it("offers a khatma begun in another tab its own page, not the one chosen before for a new one", async () => {
  const [first, second] = [await tab(), await tab()];
  const { wirdOffers } = await import("@/lib/quran");
  const today = 20_000;
  const month = (at?: number) =>
    offerNow(JSON.parse(wirdOffers(first.wirdBook(), today)) as Offer[], "month", at)?.command;
  expect(month(50)).toMatchObject({ type: "khatma", at: 50 });
  second.sendWird({ type: "khatma", plan: { rate: 4 }, from: today, at: 100, first: 1, last: 604 });
  const command = month(50);
  expect(command?.type).toBe("plan");
  if (command) first.sendWird(command);
  expect(first.outlookOf(first.wirdBook(), { type: "plan", plan: { rate: 4 } }, today)?.at).toBe(
    100,
  );
});
