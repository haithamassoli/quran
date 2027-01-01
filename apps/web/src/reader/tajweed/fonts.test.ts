import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const fake = vi.hoisted(() => ({
  /** The digest of a font by its first byte; "ok" is the one the index names. */
  digest: (_first: number): string => "ok",
}));

// The index, the digests and the palette are layout.test.ts's: here every font is the right one, unless a test says.
vi.mock("./layout", () => ({
  FIRST_GLYPH: 0xfc41,
  findRow: (index: string, page: number) => {
    // "1": an answer with the first page's row alone.
    if (index !== "index\n" && index !== `${page}\n`) throw new Error("Malformed tajweed row");
    return { page, digest: "ok", palette: 0, lines: [] };
  },
  sha256: async (bytes: ArrayBuffer) => fake.digest(new Uint8Array(bytes)[0] ?? 0),
  applyPalette: () => {},
  hideColour: () => {},
  inkReader: () => () => ({ left: 0, width: 1 }),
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
/** The font downloads in flight, each answered when the test says so. */
let answers: (() => void)[];

beforeEach(() => {
  vi.resetModules();
  FakeFace.pending = [];
  registered = new Set();
  fontDownloads = [];
  answers = [];
  fake.digest = () => "ok";
  vi.stubGlobal("FontFace", FakeFace);
  vi.stubGlobal("fetch", async (url: string, init?: RequestInit) => {
    if (url.startsWith("/api/tajweed/")) return new Response("index\n");
    if (init?.signal) fontDownloads.push(init.signal);
    return new Promise<Response>((resolve) =>
      answers.push(() => resolve(new Response(new Uint8Array(8)))),
    );
  });
  vi.stubGlobal("document", {
    fonts: {
      add: (face: FakeFace) => registered.add(face),
      delete: (face: FakeFace) => registered.delete(face),
      check: () => true,
    },
    createElement: () => ({
      getContext: () => ({
        measureText: () => ({ fontBoundingBoxAscent: 80, fontBoundingBoxDescent: 20 }),
      }),
    }),
  });
});
afterEach(() => {
  vi.unstubAllGlobals();
});

const settle = () => new Promise((resolve) => setTimeout(resolve, 0));
/** Answers every download and lets every face load, until no load waits any more. */
async function finishAll() {
  await settle();
  while (answers.length || FakeFace.pending.length) {
    for (const answer of answers.splice(0)) answer();
    for (const finish of FakeFace.pending.splice(0)) finish();
    await settle();
  }
}
const theme = { night: false, ink: "#000000", focus: "all" as const };

describe("tajweed fonts", () => {
  it("never registers the font of a page evicted while it loaded", async () => {
    const { loadColouredPage } = await import("./fonts");
    // A fast scroll: seventeen pages asked for before any font is ready, one more than are kept.
    const loads = Array.from({ length: 16 }, (_, i) => loadColouredPage(i + 1, theme));
    await settle();
    expect(fontDownloads).toHaveLength(16);
    loads.push(loadColouredPage(17, theme));
    for (const load of loads) load.catch(() => {});
    // The first page's download stops with its eviction.
    expect(fontDownloads[0]?.aborted).toBe(true);
    await finishAll();

    await expect(loads[0]).rejects.toHaveProperty("name", "AbortError");
    expect(registered.size).toBe(16);
    expect([...registered].some((face) => face.family.startsWith("qcf4-1-"))).toBe(false);
    await expect(loads[16]).resolves.toHaveProperty("family", "qcf4-17-day-000000-all");
  });

  it("keeps the face on screen however many a change of focus adds", async () => {
    const { cachedPage, holdPage, loadColouredPage } = await import("./fonts");
    const loads = [loadColouredPage(1, theme)];
    await finishAll();
    const release = holdPage(1, theme);
    const focused = { ...theme, focus: "qalqalah" as const };
    const load = async (from: number) => {
      for (let i = 0; i < 16; i++) loads.push(loadColouredPage(from + i, focused));
      for (const each of loads) each.catch(() => {});
      await finishAll();
    };
    await load(1);
    expect(cachedPage(1, theme)?.family).toBe("qcf4-1-day-000000-all");
    release();
    await load(30);
    expect(cachedPage(1, theme)).toBeUndefined();
  });

  it("asks again for a page whose load was evicted", async () => {
    const { loadColouredPage } = await import("./fonts");
    const loads = Array.from({ length: 17 }, (_, i) => loadColouredPage(i + 1, theme));
    for (const load of loads) load.catch(() => {});
    await settle();
    const again = loadColouredPage(1, theme);
    await finishAll();
    await expect(again).resolves.toHaveProperty("family", "qcf4-1-day-000000-all");
    // Page 2 made room for it.
    expect(registered.size).toBe(16);
  });

  it("downloads a page once for its plain and its coloured face", async () => {
    const { loadColouredPage } = await import("./fonts");
    const { loadPlainPage } = await import("../qcf");
    const plain = loadPlainPage(5);
    const coloured = loadColouredPage(5, theme);
    await finishAll();
    await expect(plain).resolves.toHaveProperty("family", "qcf4-5-plain");
    await expect(coloured).resolves.toHaveProperty("family", "qcf4-5-day-000000-all");
    expect(fontDownloads).toHaveLength(1);
  });

  it.each([
    ["is not the index", "<html>\n"],
    ["was cut after a row", "1\n"],
    ["was cut inside its last row", "index"],
  ])("asks again after an answer that %s", async (_, body) => {
    const answer = fetch;
    const login = vi.fn(async (_url: string) => new Response(body));
    vi.stubGlobal("fetch", login);
    const { loadPlainPage } = await import("../qcf");
    await expect(loadPlainPage(1)).rejects.toThrow(/index|row/);
    // The font is asked for beside the index (qcf.test.ts), and neither a second time.
    expect(login.mock.calls.map(([url]) => url.split("/").at(-1))).toEqual(["1", "p1.ttf"]);
    vi.stubGlobal("fetch", answer);
    const again = loadPlainPage(1);
    await finishAll();
    await expect(again).resolves.toHaveProperty("family", "qcf4-1-plain");
  });

  it("gets a corrected font past the browser's copy of the old one", async () => {
    fake.digest = (first) => (first === 1 ? "ok" : "old");
    const asked: (RequestCache | undefined)[] = [];
    vi.stubGlobal("fetch", async (url: string, init?: RequestInit) => {
      if (url.startsWith("/api/tajweed/")) return new Response("index\n");
      asked.push(init?.cache);
      return new Response(new Uint8Array([init?.cache === "reload" ? 1 : 0]));
    });
    const { loadPlainPage } = await import("../qcf");
    const page = loadPlainPage(55);
    await finishAll();
    await expect(page).resolves.toHaveProperty("family", "qcf4-55-plain");
    expect(asked).toEqual(["default", "reload"]);

    // A font the index does not know is still refused, and asked for no third time.
    fake.digest = () => "unknown";
    await expect(loadPlainPage(56)).rejects.toThrow(/Unexpected QCF font/);
    expect(asked).toHaveLength(4);
  });

  it("never evicts a plain face a page on screen holds", async () => {
    const { holdPlainPage, loadPlainPage, cachedPlainPage } = await import("../qcf");
    const first = loadPlainPage(1);
    await finishAll();
    await first;
    const release = holdPlainPage(1);
    // A long scroll: more pages than are kept, the held one the oldest.
    const loads = Array.from({ length: 20 }, (_, i) => loadPlainPage(i + 2));
    for (const load of loads) load.catch(() => {});
    await finishAll();
    const held = () => [...registered].some((face) => face.family === "qcf4-1-plain");
    expect(held()).toBe(true);
    expect(registered.size).toBe(16);
    // Let go, it is the oldest page and leaves with the next one.
    release();
    const next = loadPlainPage(30);
    await finishAll();
    await next;
    expect(held()).toBe(false);
    expect(cachedPlainPage(1)).toBeUndefined();
  });
});
