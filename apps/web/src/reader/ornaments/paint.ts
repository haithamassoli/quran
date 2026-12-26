/**
 * The frames of the painted themes, painted on the server from the pack's day frames by the shared core (shared/core
 * `paintFrame`), as Android and iOS paint theirs. In the browser it would cost every visitor the Kotlin core before
 * their first page had its frames.
 */
import { readFile } from "node:fs/promises";
import { join } from "node:path";
import { cacheLife } from "next/cache";
import sharp from "sharp";
import { env } from "@/env";
import { paintFrame } from "@/lib/quran";
import { packRoot } from "../pack";
import { frameFiles, type PaintedOrnaments } from ".";

/** A day frame of the pack, from the asset host when the deployment has one (next.config.ts), otherwise from disk. */
async function dayFrame(name: string) {
  if (!env.QURAN_ASSETS_URL) return readFile(join(packRoot(), "ornaments", name));
  const response = await fetch(`${env.QURAN_ASSETS_URL}/ornaments/${name}`);
  if (!response.ok) throw new Error(`ornaments/${name}: ${response.status}`);
  return Buffer.from(await response.arrayBuffer());
}

/**
 * The frame [file] in [style] as a WebP in Base64, painted once.
 *
 * Its flat areas keep their colours, and the 1,500 or so of their soft edges take the nearest of 256: half the bytes,
 * for a picture that every visit to a surah's first page waits for. No difference shows, not even three times enlarged.
 */
export async function paintedFrame(
  style: PaintedOrnaments,
  file: keyof typeof frameFiles,
): Promise<string> {
  "use cache";
  cacheLife("max");
  const { frame, night, day } = frameFiles[file];
  const { data, info } = await sharp(await dayFrame(day))
    .ensureAlpha()
    .raw()
    .toBuffer({ resolveWithObject: true });
  // A copy of its own: the core paints whole pixels in place, which a view into a shared buffer may not be aligned to.
  const pixels = new Int32Array(new Uint8Array(data).buffer);
  paintFrame(pixels, info.width, frame, style, night);
  const flat = await sharp(Buffer.from(pixels.buffer), {
    raw: { width: info.width, height: info.height, channels: 4 },
  })
    .png({ palette: true, quality: 97, dither: 0, effort: 10 })
    .toBuffer();
  const picture = await sharp(flat).ensureAlpha().webp({ lossless: true }).toBuffer();
  return picture.toString("base64");
}
