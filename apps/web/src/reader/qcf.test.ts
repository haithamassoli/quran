import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { pageFont, pageFontIndex } from "../../e2e/page-font";

/*
 * The font of a page is asked for beside the row of the index that says which bytes it has: nothing of it may be kept,
 * registered or handed on before those bytes were checked, whichever of the two comes first. The digests are real here;
 * fonts.test.ts has the faces a reader keeps.
 */

const index = "/api/tajweed/1";
type Reply = { answer: (response: Response) => void; fail: (reason: Error) => void };
/** The requests that wait for their answer, by address, and what was asked for in all. */
let waiting: Map<string, Reply>;
let asked: string[];
let stopped: string[];
let kept: Map<string, Response>;
let registered: string[];

beforeEach(() => {
  vi.resetModules();
  waiting = new Map();
  asked = [];
  stopped = [];
  kept = new Map();
  registered = [];
  vi.stubGlobal("fetch", (url: string, init?: RequestInit) => {
    const name = url === index ? url : (url.split("/").at(-1) ?? "");
    asked.push(name);
    return new Promise<Response>((answer, fail) => {
      waiting.set(name, { answer, fail });
      init?.signal?.addEventListener("abort", () => {
        stopped.push(name);
        waiting.delete(name);
        fail(init.signal?.reason);
      });
    });
  });
  vi.stubGlobal("caches", {
    open: async () => ({
      match: async (url: string) => kept.get(url)?.clone(),
      put: async (url: string, response: Response) => void kept.set(url, response),
    }),
  });
  vi.stubGlobal(
    "FontFace",
    class {
      constructor(readonly family: string) {}
      load = async () => this;
    },
  );
  vi.stubGlobal("document", {
    fonts: {
      add: (face: { family: string }) => registered.push(face.family),
      delete: () => {},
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

const settle = () => new Promise((resolve) => setTimeout(resolve, 20));
const rows = () => new Response(pageFontIndex);
const answer = async (name: string, response: Response) => {
  await vi.waitFor(() => expect(waiting.has(name)).toBe(true));
  waiting.get(name)?.answer(response);
  waiting.delete(name);
  await settle();
};
const font = (bytes = pageFont) => new Response(new Uint8Array(bytes));
const keptFonts = () => [...kept.keys()].filter((url) => url.endsWith(".ttf"));

/** Page 5 for the plain and the tajweed mushaf at once, which share one download. Says how each ended. */
async function twoReaders() {
  const { pageFaces } = await import("./qcf");
  const ends: string[] = [];
  const both = ["plain", "coloured"].map((face) =>
    pageFaces(16)
      .load(face, 5, face, () => {})
      .then(
        () => ends.push("drawn"),
        (error) => ends.push(`${error.name}: ${error.message}`),
      ),
  );
  return { ends, both: Promise.all(both) };
}

it("holds a font that came before its row until the row has checked it", async () => {
  const { ends, both } = await twoReaders();
  await answer("p5.ttf", font());
  expect(asked.toSorted()).toEqual([index, "p5.ttf"]);
  expect([ends, registered, keptFonts()]).toEqual([[], [], []]);
  await answer(index, rows());
  await both;
  expect(ends).toEqual(["drawn", "drawn"]);
  expect(registered).toHaveLength(2);
  expect(keptFonts()).toHaveLength(1);
  expect(asked).toHaveLength(2);
});

const damaged = Uint8Array.from(pageFont);
damaged[damaged.length - 1] = 1 + (damaged.at(-1) ?? 0);
it.each([
  ["was cut short", pageFont.subarray(0, -4)],
  ["has another byte", Buffer.from(damaged)],
  ["is empty", Buffer.alloc(0)],
])("neither draws with nor keeps a font that %s, whichever comes first", async (_, bytes) => {
  for (const order of [
    ["p5.ttf", index],
    [index, "p5.ttf"],
  ]) {
    vi.resetModules();
    const { ends, both } = await twoReaders();
    for (const name of order) await answer(name, name === index ? rows() : font(bytes));
    // Asked for once more, past the browser's copy.
    await answer("p5.ttf", font(bytes));
    await both;
    const refused = "Error: Unexpected QCF font for page 5";
    expect(ends).toEqual([refused, refused]);
    expect([registered, keptFonts()]).toEqual([[], []]);
  }
});

it("stops the font when the index fails, and asks for the next one only once the index has answered", async () => {
  const { ends, both } = await twoReaders();
  await vi.waitFor(() => expect(asked).toContain("p5.ttf"));
  await answer(index, new Response(null, { status: 500 }));
  await both;
  // Not an `AbortError`, after which the tajweed mushaf would ask again by itself, on and on (tajweed/page.tsx).
  expect(ends).toEqual(["Error: Tajweed index: 500", "Error: Tajweed index: 500"]);
  await settle();
  expect(asked.toSorted()).toEqual([index, "p5.ttf"]);
  expect(stopped).toEqual(["p5.ttf"]);

  asked = [];
  const again = await twoReaders();
  await settle();
  expect(asked).toEqual([index]);
  await answer(index, rows());
  await answer("p5.ttf", font());
  await again.both;
  expect(again.ends).toEqual(["drawn", "drawn"]);
  expect(asked).toEqual([index, "p5.ttf"]);
});

it("asks for both side by side again after a connection that dropped", async () => {
  const { ends, both } = await twoReaders();
  await vi.waitFor(() => expect(asked).toContain("p5.ttf"));
  for (const name of [index, "p5.ttf"]) waiting.get(name)?.fail(new TypeError("Failed to fetch"));
  await both;
  expect(ends).toEqual(["TypeError: Failed to fetch", "TypeError: Failed to fetch"]);
  waiting.clear();
  asked = [];
  const again = await twoReaders();
  await settle();
  expect(asked.toSorted()).toEqual([index, "p5.ttf"]);
  await answer(index, rows());
  await answer("p5.ttf", font());
  await again.both;
  expect(again.ends).toEqual(["drawn", "drawn"]);
});

it("asks for no font whose kept copy the index still names", async () => {
  const first = await twoReaders();
  await answer(index, rows());
  await answer("p5.ttf", font());
  await first.both;
  vi.resetModules();
  asked = [];
  const next = await twoReaders();
  await settle();
  expect(asked).toEqual([index]);
  await answer(index, rows());
  await next.both;
  expect(next.ends).toEqual(["drawn", "drawn"]);
  expect(asked).toEqual([index]);
});
