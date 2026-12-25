import { afterEach, expect, it, vi } from "vitest";
import { TakeMetrics } from "./metrics";
import { usePracticeSettings } from "./settings";

// Read each snapshot synchronously so the test can exercise the store without a browser.
vi.mock("react", async (original) => ({
  ...(await original<typeof import("react")>()),
  useSyncExternalStore: (_subscribe: unknown, snapshot: () => unknown) => snapshot(),
}));

afterEach(() => vi.unstubAllGlobals());

it("keeps a failed report save retryable while ordinary practice settings still work in memory", () => {
  const setItem = vi.fn().mockImplementation(() => {
    throw new Error("storage full");
  });
  let stored: string | null = null;
  vi.stubGlobal("localStorage", { getItem: () => stored, setItem });
  vi.stubGlobal("window", new EventTarget());
  const report = new TakeMetrics().result({ surah: 1, fromAyah: 1, toAyah: 1 }, []);

  expect(usePracticeSettings().update({ byWord: true })).toBe(false);
  expect(usePracticeSettings().byWord).toBe(true);
  expect(usePracticeSettings().update({ reports: [report] })).toBe(false);
  expect(usePracticeSettings().reports).toBeUndefined();

  setItem.mockImplementation((_key: string, value: string) => {
    stored = value;
  });
  expect(usePracticeSettings().update({ reports: [report] })).toBe(true);
  expect(usePracticeSettings().reports).toEqual([report]);
  expect(JSON.parse(setItem.mock.lastCall?.[1])).toMatchObject({ byWord: true, reports: [report] });
});
