import { afterEach, beforeEach, expect, it, vi } from "vitest";

vi.mock("@/env", () => ({ env: { QURAN_ASSETS_URL: "https://assets.test" } }));
vi.mock("@/reader/pack", async (original) => ({
  ...(await original<typeof import("@/reader/pack")>()),
  openPack: () => ({ page: (page: number) => ({ page, lines: [{ line: 1 }, { line: 2 }] }) }),
}));

let refused: string | undefined;
beforeEach(() => {
  refused = undefined;
  vi.stubGlobal("fetch", async (url: string) =>
    url === refused ? new Response(null, { status: 429 }) : new Response("png"),
  );
});
afterEach(() => vi.unstubAllGlobals());

async function print(page: number) {
  const { GET } = await import("./route");
  return GET(new Request(`https://quran.test/api/mushaf/print/${page}`), {
    params: Promise.resolve({ path: ["print", String(page)] }),
  });
}

it("lets Vercel keep a whole page of the download", async () => {
  const response = await print(7);
  expect(response.headers.get("Vercel-CDN-Cache-Control")).toMatch(/^max-age=\d+$/);
  const { lines } = await response.json();
  expect(lines[1].image).toMatch(/^data:image\/png;base64,/);
});

it("lets nobody keep a page that lacks an image, and says that it may come later", async () => {
  refused = "https://assets.test/lines/7/2.png";
  const response = await print(7);
  expect(response.status).toBe(503);
  expect(response.headers.get("Cache-Control")).toContain("no-store");
  expect(response.headers.get("Vercel-CDN-Cache-Control")).toBeNull();
});
