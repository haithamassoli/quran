import { beforeEach, vi } from "vitest";

/** A window and an empty localStorage for each test of the file, and its modules anew. Returns what is stored. */
export function fakeBrowser() {
  const stored = new Map<string, string>();
  beforeEach(() => {
    stored.clear();
    vi.resetModules();
    vi.stubGlobal("window", new EventTarget());
    vi.stubGlobal("localStorage", {
      getItem: (key: string) => stored.get(key) ?? null,
      setItem: (key: string, value: string) => stored.set(key, value),
    });
  });
  return stored;
}
