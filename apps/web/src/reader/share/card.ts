/**
 * The picture beside a shared link in a chat: 1200 × 630, in the black and gold of the site's own picture
 * (assets/og-image.jpg) and of the store images, over the band of their mushaf frame. The ayahs are in the mushaf's
 * Hafs, which draws a run of Arabic-Indic digits as the mushaf's medallion; every other word is in Thmanyah, the
 * titles as outlines (card-title.ts) and the small lines in the sans file that the apps ship.
 *
 * Drawn on the server by Pango (sharp), which shapes the marks of the Quran's text as a browser does. Ayahs that do
 * not fit at a size one can read in a chat are never cut: the card then names the place alone.
 */
import { access, mkdtemp, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import type { DatabaseSync } from "node:sqlite";
import { getTranslations } from "next-intl/server";
import sharp from "sharp";
import { env } from "@/env";
import type { Place } from "@/lib/address";
import { formatNumber } from "@/lib/format";
import type { FoundLink } from "@/lib/quran";
import { coreDatabase, uthmaniAyahs } from "../ayah-texts";
import { packRoot } from "../pack";
import { ayahsLabel, cardText, type Span } from "./card-text";
import { titleGroup } from "./card-title";
import { dots, letters } from "./logo";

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
const cream = "#F6EEDC";
const gold = "#E2C27A";
/** The side margin of the top row, and the height of the band at the foot. */
const margin = 60;
const band = 81;

/** The box of the ayahs, between the top row and the band. */
const box = { width: 1080, height: 385, top: 130, bottom: height - band - 22 };
/** The sizes tried in it from the largest: under the last one a chat shows only grey. */
const sizes = [84, 76, 68, 62, 56, 50, 44, 39];
/** Ayahs that fit on one line at this size or a larger one stay on it, rather than leave a word alone on a second. */
const oneLine = 68;

const faces = {
  hafs: "KFGQPC HAFS Uthmanic Script",
  bold: "thmanyah sans Bold",
  medium: "thmanyah sans Med",
} as const;

/**
 * The files of this repository that a card is drawn from, which a serverless build has to be told of
 * (`outputFileTracingIncludes` in next.config.ts). Pango does not read the web's own WOFF2 of the face.
 */
const own = {
  bold: "../../shared/ui/src/commonMain/composeResources/font/thmanyah_sans_bold.otf",
  medium: "../../shared/ui/src/commonMain/composeResources/font/thmanyah_sans_medium.otf",
  band: "src/reader/share/card-band.webp",
};
const ownFile = (name: keyof typeof own) => resolve(/* turbopackIgnore: true */ own[name]);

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

/** From the site's own asset host (`QURAN_ASSETS_URL`) and under a name of the pack's: no request chooses either. */
async function fetchFont(url: string, name: string): Promise<string> {
  const response = await fetch(url);
  if (!response.ok) throw new Error(`${name}: ${response.status}`);
  // Without the comment the build cannot tell where this is, and copies the whole of apps/web into the function.
  const file = join(/* turbopackIgnore: true */ await ownFolder(), name);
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
  // Pango breaks a line by the advances of its letters, and their ink may reach a few pixels past them.
  wrap = box.width - 10,
): Promise<Drawn> {
  await preparePango();
  const fontfile = face === "hafs" ? await fontFile("Hafs_18.ttf") : ownFile(face);
  // Pango draws a missing face as boxes instead of failing.
  await access(fontfile);
  const { data, info } = await sharp({
    text: {
      text: `<span foreground="${color}">${text}</span>`,
      font: `${faces[face]} ${size}`,
      fontfile,
      width: wrap,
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
  const length = ayahs.reduce((sum, { text }) => sum + text.length, 0);
  // Far more than any card holds: not worth laying out.
  if (length > 900) return undefined;
  const text = ayahs
    .map(({ ayah, text }) => `${text}\u00a0<span foreground="${gold}">${formatNumber(ayah)}</span>`)
    .join(" ");
  // Nor is a text on one line that is far longer than one.
  if (length < 120)
    for (const size of sizes.filter((size) => size >= oneLine)) {
      const drawn = await write(text, "hafs", size, cream, 4 * box.width);
      if (drawn.width <= box.width) return drawn;
    }
  for (const size of sizes) {
    const drawn = await write(text, "hafs", size, cream);
    if (drawn.height <= box.height && drawn.width <= box.width) return drawn;
  }
  return undefined;
}

/** The app's name and icon in the left corner, on the black. */
function ground(siteName: string, title = "") {
  const name = titleGroup(siteName, { x: margin, y: 85, size: 38, maxWidth: 300, align: "left" });
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}">
<rect width="100%" height="100%" fill="#171614"/>
<g fill="${cream}">${name.svg}${title}</g>
<g transform="translate(${margin + name.width + 18} 44) scale(0.6)"><rect width="100" height="100" rx="22" fill="#1B6B4F"/>
<path d="${letters}" fill="#FFF8E7"/>
<path d="${dots}" fill="${gold}"/></g>
</svg>`;
}

/** What a page, a juz or a hizb (four quarters) is called in the table of the ayahs. */
const spans = { page: "page=?", juz: "juz=?", hizb: "(quarter+3)/4=?" };

function spanOf(core: DatabaseSync, { kind, number }: Place): Span | undefined {
  if (kind === "surah" || kind === "ayahs") return undefined;
  return core
    .prepare(`SELECT min(surah) first,max(surah) last,min(juz) juz FROM ayah WHERE ${spans[kind]}`)
    .get(number) as unknown as Span;
}

/**
 * The picture of a link as a JPEG, a tenth of what a chat still fetches; undefined without the pack's text or fonts.
 */
export async function linkCard({ address: { place } }: FoundLink) {
  const core = coreDatabase();
  if (!core) return undefined;
  const t = await getTranslations();
  const ayahs =
    place.kind === "ayahs"
      ? await writeAyahs(uthmaniAyahs(place.number, place.first, place.last) ?? [])
      : undefined;
  const middle = width / 2;
  const at = (drawn: Drawn, left: number, centre: number) => ({
    input: drawn.data,
    left: Math.round(left),
    top: Math.round(centre - drawn.height / 2),
  });
  let title: string | undefined;
  const drawn = [];
  if (place.kind === "ayahs" && ayahs) {
    const label = await write(ayahsLabel(t, place), "bold", 38, gold);
    drawn.push(
      at(label, width - margin - label.width, 74),
      at(ayahs, middle - ayahs.width / 2, (box.top + box.bottom) / 2),
    );
  } else {
    const text = cardText(t, place, spanOf(core, place));
    title = titleGroup(text.title, { x: middle, y: 340, size: 160, maxWidth: box.width }).svg;
    if (text.detail) {
      const detail = await write(text.detail, "medium", 46, gold);
      drawn.push(at(detail, middle - detail.width / 2, 446));
    }
  }
  return sharp(Buffer.from(ground(t("Site.name"), title)))
    .composite([{ input: ownFile("band"), left: 0, top: height - band }, ...drawn])
    .jpeg({ quality: 86, mozjpeg: true })
    .toBuffer();
}
