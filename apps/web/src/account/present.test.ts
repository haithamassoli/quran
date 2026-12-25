import { afterEach, beforeEach, expect, it, vi } from "vitest";

const kept = new Map<string, string>();
const replaced = vi.fn();
beforeEach(() => {
  kept.clear();
  replaced.mockClear();
  vi.resetModules();
  vi.stubEnv("NEXT_PUBLIC_CONVEX_URL", "https://accounts.test");
  vi.stubEnv("NEXT_PUBLIC_CONVEX_SITE_URL", "https://site.accounts.test/");
  vi.stubGlobal("history", { replaceState: replaced });
  vi.stubGlobal("sessionStorage", {
    getItem: (key: string) => kept.get(key) ?? null,
    removeItem: (key: string) => kept.delete(key),
  });
});
afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

/** The page opens at [address]; this tab began a sign-in [ago] minutes before, or none. */
async function opened(address: string, ago?: number, to?: string) {
  const { beganKey, takeReturn } = await import("./present");
  if (ago !== undefined) kept.set(beganKey, JSON.stringify({ at: Date.now() - ago * 60_000, to }));
  vi.stubGlobal("location", { href: `https://quran.test${address}` });
  return takeReturn();
}

it("takes a session's token only in the tab that asked for it, and out of the address either way", async () => {
  expect(await opened("/?account=in&ott=abc", 1)).toEqual({ by: "in", token: "abc" });
  expect(replaced).toHaveBeenLastCalledWith(null, "", "/");
  vi.resetModules();
  // A link with the token of someone else's account would otherwise take this reader's notes there.
  expect(await opened("/?account=in&ott=abc")).toBeUndefined();
  expect(replaced).toHaveBeenLastCalledWith(null, "", "/");
  vi.resetModules();
  expect(await opened("/?account=in&ott=abc", 30)).toBeUndefined();
  vi.resetModules();
  expect(await opened("/?account=in&ott=abc", 1, "reader")).toEqual({
    by: "link",
    token: "abc",
    to: "reader",
  });
});

it("says what came to nothing at the provider's page", async () => {
  expect(await opened("/?account=failed&error=access_denied", 1)).toEqual({
    by: "failed",
    what: "sign-in",
  });
  vi.resetModules();
  expect(await opened("/?account=failed&error=access_denied", 1, "reader")).toEqual({
    by: "failed",
    what: "linking",
  });
});
