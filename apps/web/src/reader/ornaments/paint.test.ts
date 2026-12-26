import { copyFile, mkdir, mkdtemp, rm, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import sharp from "sharp";
import { afterAll, beforeAll, expect, it, vi } from "vitest";
import { GET } from "@/app/api/mushaf/frames/[style]/[file]/route";
import { paintedStyles } from ".";

// Both need a running Next.js server.
vi.mock("next/cache", () => ({ cacheLife: () => {} }));
vi.mock("next/server", () => ({ connection: async () => {} }));

let pack: string;
beforeAll(async () => {
  pack = await mkdtemp(join(tmpdir(), "frames-"));
  await mkdir(join(pack, "quran-data", "ornaments"), { recursive: true });
  // The outer petals' colour in the pack, which the core knows, on a frame of an odd size.
  const petals = { width: 7, height: 5, channels: 4, background: "#dfccb6" } as const;
  await writeFile(
    join(pack, "quran-data", "ornaments", "verse_marker.png"),
    await sharp({ create: petals }).png().toBuffer(),
  );
  vi.stubEnv("QURAN_PACK_DIR", pack);
});
afterAll(async () => {
  vi.unstubAllEnvs();
  await rm(pack, { recursive: true });
});

const request = (style: string, file: string) =>
  GET(new Request("https://quran.test"), { params: Promise.resolve({ style, file }) });

it("paints the pack's frame in each theme, by day and by night", async () => {
  const colours: Record<string, string> = {};
  for (const style of paintedStyles)
    for (const file of ["ayah.webp", "ayah_night.webp"]) {
      const response = await request(style, file);
      expect(response.headers.get("Content-Type")).toBe("image/webp");
      const { data, info } = await sharp(await response.arrayBuffer())
        .ensureAlpha()
        .raw()
        .toBuffer({ resolveWithObject: true });
      expect([info.width, info.height]).toEqual([7, 5]);
      colours[`${style}/${file}`] = data.subarray(-4).toString("hex");
    }
  expect(colours).toEqual({
    "green/ayah.webp": "f48fc3ff",
    "green/ayah_night.webp": "8f4d6eff",
    "blue/ayah.webp": "a4c6d5ff",
    "blue/ayah_night.webp": "4d7f98ff",
    "lapis/ayah.webp": "e2c27fff",
    "lapis/ayah_night.webp": "9a8050ff",
    "purple/ayah.webp": "c9bbdfff",
    "purple/ayah_night.webp": "7f6f96ff",
    "pink/ayah.webp": "e0b5c4ff",
    "pink/ayah_night.webp": "94697aff",
    "red/ayah.webp": "dabe91ff",
    "red/ayah_night.webp": "8c734cff",
    "onyx/ayah.webp": "e2c27fff",
    "onyx/ayah_night.webp": "a5874fff",
    "turquoise/ayah.webp": "f3b79fff",
    "turquoise/ayah_night.webp": "a06a55ff",
  });
});

it("answers 404 for a frame that does not exist", async () => {
  for (const [style, file] of [
    ["classic", "ayah.webp"],
    ["green", "../ayah.webp"],
    ["green", "toString"],
  ] as const)
    expect((await request(style, file)).status).toBe(404);
});

it("lets nothing keep the answer while the pack's frame cannot be read, and paints it afterwards", async () => {
  const failed = await request("green", "page.webp");
  expect(failed.status).toBe(503);
  expect(failed.headers.get("Cache-Control")).toBe("no-store");
  const ornaments = join(pack, "quran-data", "ornaments");
  await copyFile(join(ornaments, "verse_marker.png"), join(ornaments, "page_marker.png"));
  expect((await request("green", "page.webp")).status).toBe(200);
});
