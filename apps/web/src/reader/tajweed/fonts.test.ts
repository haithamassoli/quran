import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

// The index, the digests and the palette are layout.test.ts's: here every font is the right one.
vi.mock("./layout", () => ({
  FIRST_GLYPH: 0xfc41,
  findRow: (_index: string, page: number) => ({ page, digest: "ok", palette: 0, lines: [] }),
  sha256: async () => "ok",
  applyPalette: () => {},
  fontMetrics: () => ({ ascent: 1, height: 2 }),
}));

/** A font face whose loading ends when the test says so. */
class FakeFace {
  static pending: (() => void)[] = [];
  constructor(readonly family: string) {}
  load() {
    return new Promise<this>((resolve) => FakeFace.pending.push(() => resolve(this)));
  }
}

let registered: Set<FakeFace>;
let fontDownloads: AbortSignal[];

beforeEach(() => {
  vi.resetModules();
  FakeFace.pending = [];
  registered = new Set();
  fontDownloads = [];
  vi.stubGlobal("FontFace", FakeFace);
  vi.stubGlobal("fetch", async (url: string, init?: RequestInit) => {
    if (url === "/api/tajweed") return new Response("index");
    if (init?.signal) fontDownloads.push(init.signal);
    return new Response(new Uint8Array(8));
  });
  vi.stubGlobal("document", {
    fonts: {
      add: (face: FakeFace) => registered.add(face),
      delete: (face: FakeFace) => registered.delete(face),
      check: () => true,
    },
    createElement: () => ({
      getContext: () => ({
        measureText: () => ({ width: 50, fontBoundingBoxAscent: 80, fontBoundingBoxDescent: 20 }),
      }),
    }),
  });
});
afterEach(() => {
  vi.unstubAllGlobals();
});

const settle = () => new Promise((resolve) => setTimeout(resolve, 0));
const theme = { night: false, ink: "#000000" };

describe("tajweed fonts", () => {
  it("never registers the font of a page evicted while it loaded", async () => {
    const { loadColouredPage } = await import("./fonts");
    // A fast scroll: thirteen pages asked for before any font is ready, one more than are kept.
    const loads = Array.from({ length: 12 }, (_, i) => loadColouredPage(i + 1, theme));
    await settle();
    expect(fontDownloads).toHaveLength(12);
    loads.push(loadColouredPage(13, theme));
    for (const load of loads) load.catch(() => {});
    // The first page's download stops with its eviction.
    expect(fontDownloads[0]?.aborted).toBe(true);
    await settle();
    for (const finish of FakeFace.pending) finish();
    await settle();

    await expect(loads[0]).rejects.toHaveProperty("name", "AbortError");
    expect(registered.size).toBe(12);
    expect([...registered].some((face) => face.family.startsWith("qcf4-1-"))).toBe(false);
    await expect(loads[12]).resolves.toHaveProperty("family", "qcf4-13-day-000000");
  });

  it("asks again for a page whose load was evicted", async () => {
    const { loadColouredPage } = await import("./fonts");
    const loads = Array.from({ length: 13 }, (_, i) => loadColouredPage(i + 1, theme));
    for (const load of loads) load.catch(() => {});
    await settle();
    const again = loadColouredPage(1, theme);
    await settle();
    for (const finish of FakeFace.pending) finish();
    await expect(again).resolves.toHaveProperty("family", "qcf4-1-day-000000");
    // Page 2 made room for it.
    expect(registered.size).toBe(12);
  });
});
