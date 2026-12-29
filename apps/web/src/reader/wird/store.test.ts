import { expect, it, vi } from "vitest";
import { fakeBrowser } from "../fake-browser";
import { type Offer, offerNow, type WirdRecord } from "./model";

const stored = fakeBrowser();
/** The store of a tab of its own. */
async function tab() {
  vi.resetModules();
  return import("./store");
}
const reading = (amount: number) => ({
  type: "goal" as const,
  kind: "reading" as const,
  unit: "pages" as const,
  amounts: Array(7).fill(amount),
});
const added = (pages: number) => ({ type: "add" as const, day: 20_000, pages });
const record = (book: { record(): string }) => JSON.parse(book.record()) as WirdRecord;

it("adds to what another tab wrote meanwhile", async () => {
  const [first, second] = [await tab(), await tab()];
  first.sendWird(reading(5));
  second.sendWird(added(2));
  first.sendWird(added(3));
  for (const { wirdBook } of [first, second]) {
    const { reading: goals, days } = record(wirdBook());
    expect(goals.at(-1)?.amounts).toEqual(Array(7).fill(5));
    expect(days.find(({ day }) => day === 20_000)?.handPages).toBe(5);
  }
});

it("copies a record it cannot read aside, before the first change takes its place", async () => {
  const { wirdBook, sendWird } = await tab();
  const unreadableKey = "aywabayan.wird.unreadable";
  const { wirdKey } = await import("./present");
  stored.set(wirdKey, '{"goals": broken');
  expect(record(wirdBook()).days).toEqual([]);
  expect(stored.has(unreadableKey)).toBe(false);
  sendWird(reading(4));
  sendWird(reading(6));
  expect(stored.get(unreadableKey)).toBe('{"goals": broken');
  expect(record(wirdBook()).reading.at(-1)?.amounts[0]).toBe(6);
});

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
