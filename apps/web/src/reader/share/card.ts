/**
 * The picture beside a shared link in a chat: 1200 × 630, on the green of the site's own picture
 * (assets/og-image.jpg), with the ayahs in the mushaf's Hafs and the surah's name in its title font. Every word on it
 * is drawn by those two faces, so a deployment needs no other font: Hafs draws a run of Arabic-Indic digits as the
 * mushaf's medallion, which is how the card says a number.
 *
 * Drawn on the server by Pango (sharp), which shapes the marks of the Quran's text as a browser does. Ayahs that do
 * not fit at a size one can read in a chat are never cut: the card then names the place alone.
 */
import { access, mkdtemp, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import sharp from "sharp";
import { env } from "@/env";
import type { Place } from "@/lib/address";
import { formatNumber } from "@/lib/format";
import type { FoundLink } from "@/lib/quran";
import { coreDatabase, uthmaniAyahs } from "../ayah-texts";
import { packRoot } from "../pack";

/** A folder of this process alone: under a name one could guess, another user of the machine could put files first. */
let folder: Promise<string> | undefined;
function ownFolder(): Promise<string> {
  folder ??= mkdtemp(join(tmpdir(), "aywabayan-cards-"));
  folder.catch(() => {
    folder = undefined;
  });
  return folder;
}

let prepared: Promise<void> | undefined;

/**
 * Tells Pango to look for faces only in the files it is given, before it draws its first text. Without a
 * configuration fontconfig reads every font of the machine first, which took 26 seconds on a Mac.
 */
function preparePango(): Promise<void> {
  prepared ??= (async () => {
    const own = await ownFolder();
    const config = join(own, "fonts.conf");
    await writeFile(
      config,
      `<?xml version="1.0"?><!DOCTYPE fontconfig SYSTEM "urn:fontconfig:fonts.dtd"><fontconfig><cachedir>${join(own, "cache")}</cachedir></fontconfig>`,
    );
    process.env.FONTCONFIG_FILE = config;
    // Pango on macOS asks the system for its faces by default, never fontconfig; Linux has no other way.
    process.env.PANGOCAIRO_BACKEND = "fontconfig";
  })();
  prepared.catch(() => {
    prepared = undefined;
  });
  return prepared;
}

const width = 1200;
const height = 630;
const cream = "#F8EFD9";
const gold = "#E2C27A";

/** The box of the ayahs, and the sizes tried in it from the largest: under the last one a chat shows only grey. */
const box = { width: 1040, height: 350 };
const sizes = [66, 58, 50, 44, 39];

const faces = {
  hafs: { file: "Hafs_18.ttf", family: "KFGQPC HAFS Uthmanic Script" },
  titles: { file: "quran_titles.ttf", family: "QuranTitles" },
} as const;

const fetched = new Map<string, Promise<string>>();

/** The path of a face of the pack: on disk, or fetched once from the asset host, as Pango reads files only. */
function fontFile(name: string): Promise<string> {
  if (!env.QURAN_ASSETS_URL) return Promise.resolve(join(packRoot(), "fonts", name));
  let file = fetched.get(name);
  if (!file) {
    file = fetchFont(`${env.QURAN_ASSETS_URL}/fonts/${name}`, name);
    // A host that was down for a moment is asked again by the next picture.
    file.catch(() => fetched.delete(name));
    fetched.set(name, file);
  }
  return file;
}

/** From the site's own asset host (`QURAN_ASSETS_URL`) and under a name of [faces]: no request chooses either. */
async function fetchFont(url: string, name: string): Promise<string> {
  const response = await fetch(url);
  if (!response.ok) throw new Error(`${name}: ${response.status}`);
  const file = join(await ownFolder(), name);
  await writeFile(file, Buffer.from(await response.arrayBuffer()));
  return file;
}

interface Drawn {
  data: Buffer;
  width: number;
  height: number;
}

async function write(
  text: string,
  face: keyof typeof faces,
  size: number,
  color: string,
): Promise<Drawn> {
  const { file, family } = faces[face];
  await preparePango();
  const fontfile = await fontFile(file);
  // Pango draws a missing face as boxes instead of failing.
  await access(fontfile);
  const { data, info } = await sharp({
    text: {
      text: `<span foreground="${color}">${text}</span>`,
      font: `${family} ${size}`,
      fontfile,
      width: box.width,
      align: "centre",
      rgba: true,
      dpi: 72,
      spacing: Math.round(size / 5),
    },
  })
    .png()
    .toBuffer({ resolveWithObject: true });
  return { data, width: info.width, height: info.height };
}

/** The ayahs at the largest size that holds them all, or undefined when none does. */
async function writeAyahs(ayahs: { ayah: number; text: string }[]): Promise<Drawn | undefined> {
  // Far more than any card holds: not worth laying out.
  if (ayahs.reduce((sum, { text }) => sum + text.length, 0) > 900) return undefined;
  const text = ayahs.map(({ ayah, text }) => `${text}\u00a0${formatNumber(ayah)}`).join(" ");
  for (const size of sizes) {
    const drawn = await write(text, "hafs", size, cream);
    if (drawn.height <= box.height && drawn.width <= box.width) return drawn;
  }
  return undefined;
}

/** The place in words, for a card without its ayahs. */
function placeName(place: Place): string | undefined {
  switch (place.kind) {
    case "surah":
      return undefined;
    case "page":
      return `الصفحة ${formatNumber(place.number)}`;
    case "juz":
      return `الجزء ${formatNumber(place.number)}`;
    case "hizb":
      return `الحزب ${formatNumber(place.number)}`;
    case "ayahs":
      return place.first === place.last
        ? `الآية ${formatNumber(place.first)}`
        : `الآيات ${formatNumber(place.first)} إلى ${formatNumber(place.last)}`;
  }
}

const background = `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}">
<defs><radialGradient id="g" cx="0.75" cy="0.2" r="1"><stop offset="0" stop-color="#1D7355"/><stop offset="1" stop-color="#114A38"/></radialGradient></defs>
<rect width="100%" height="100%" fill="url(#g)"/>
<g fill="none" stroke="${gold}"><rect x="22.5" y="22.5" width="1155" height="585" rx="8" stroke-opacity="0.45"/><rect x="29.5" y="29.5" width="1141" height="571" rx="4" stroke-opacity="0.2"/></g>
<g stroke="${gold}" stroke-width="1.5" stroke-opacity="0.8"><path d="M420 543H550M650 543H780"/></g>
<g transform="translate(566 509) scale(0.68)"><rect width="100" height="100" rx="22" fill="#1B6B4F" stroke="${gold}" stroke-opacity="0.6" stroke-width="1.5"/>
<path d="M58.25 42.04C58.83 40.3 59.51 37.93 59.51 35.87C59.51 32.5 57.46 31.02 54.45 31.02C47.76 31.02 39.48 38.24 39.48 46.94C39.48 51.05 41.33 53.58 45.7 54.53L56.51 56.85C51.71 58.86 42.96 60.65 37.01 60.65C31.26 60.65 26.36 58.49 26.36 51.53C26.36 49.26 27.1 45.99 27.89 43.04H26.83C24.93 48.26 24.09 53.48 24.09 57.12C24.09 66.76 30.05 70.61 37.27 70.61C43.33 70.61 51.24 67.87 55.67 64.5L57.67 55.59C58.25 53 57.35 48.95 51.19 47.52L40.33 45.04L40.59 44.73C41.75 43.41 47.29 39.62 51.98 39.62C53.82 39.62 55.88 40.2 57.51 42.04ZM70.85 25.38H69.79L65 31.29L66.79 63.13H67.84L70.64 54.48C71.27 52.48 71.59 50.42 71.59 48.31V38.4L73.69 35.93Z" fill="#FFF8E7"/>
<path d="M45.55 79.57C45.6 79.52 45.6 78.83 45.55 78.78L41.12 74.35L37.16 78.31L33.21 74.35L28.73 78.83V79.52L33.21 84L37.16 80.05L41.12 84ZM60.99 21.53 61.57 22.11 64.21 20.85C65.79 20.85 68.69 23.12 70.8 23.12C73.27 23.12 74.43 21.06 75.91 16.47L75.17 16C74.12 17.9 73.17 19.06 71.8 19.06C69.85 19.06 67.63 16.69 65.63 16.69C64.84 16.69 64.1 17.05 63.42 18.06Z" fill="${gold}"/></g>
</svg>`;

/** The space the title and the text share, between the frame and the app's icon. */
const middle = { top: 50, bottom: 495 };

/**
 * The picture of a link as a JPEG, a tenth of what a chat still fetches; undefined without the pack's text or fonts.
 */
export async function linkCard({ address: { place }, page }: FoundLink) {
  const core = coreDatabase();
  if (!core) return undefined;
  const surah =
    place.kind === "surah" || place.kind === "ayahs"
      ? place.number
      : Number(
          core.prepare("SELECT surah FROM ayah WHERE page=? ORDER BY ayah_key LIMIT 1").get(page)
            ?.surah,
        );
  const title = Number(
    core.prepare("SELECT title_code_point code FROM surah WHERE surah=?").get(surah)?.code,
  );
  const ayahs =
    place.kind === "ayahs"
      ? await writeAyahs(uthmaniAyahs(place.number, place.first, place.last) ?? [])
      : undefined;
  const name = placeName(place);
  const heading = await write(
    String.fromCodePoint(title),
    "titles",
    ayahs ? 62 : name ? 130 : 170,
    ayahs ? gold : cream,
  );
  const body = ayahs ?? (name ? await write(name, "hafs", 66, gold) : undefined);
  const gap = ayahs ? 34 : 50;
  const total = heading.height + (body ? gap + body.height : 0);
  const top = Math.round(middle.top + (middle.bottom - middle.top - total) / 2);
  const centred = (drawn: Drawn, y: number) => ({
    input: drawn.data,
    left: Math.round((width - drawn.width) / 2),
    top: Math.max(0, y),
  });
  return sharp(Buffer.from(background))
    .composite([
      centred(heading, top),
      ...(body ? [centred(body, top + heading.height + gap)] : []),
    ])
    .jpeg({ quality: 86, mozjpeg: true })
    .toBuffer();
}
