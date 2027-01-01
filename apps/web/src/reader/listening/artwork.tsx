/**
 * The surah's cover, as an album has one (native `listening/SurahArtwork.kt`): three cookies of nine soft lobes
 * inside each other on the palette's light, with «سورة …» in the mushaf's surah-title font and the surah's number
 * in the innermost.
 *
 * The system's media controls show it, as a square PNG ([artworkImage]): an SVG image could not use the title font.
 * Every length is a fraction of the side, written in hundredths.
 *
 * Nothing about the artwork is stored: it comes from the surah's number, its palette and the pack's title font,
 * and without that font (offline before it was cached, or no glyph in the catalog) from the plain name.
 */
import { formatNumber } from "@/lib/format";
import { cookie } from "../cookie";
import { loadTitle, type SurahTitle, titleFont, titleGlyph } from "../surah-title";
import type { Catalog } from "../types";
import { mix, type SurahPalette, surahPalette } from "./palettes";

/** The widest the title may be inside the medallion, and the heights of the title and the number. */
const titleWidth = 56;
const titleMiddle = 47;
const numberMiddle = 65;
const numberSize = 7.8;

/** Two see-through cookies turned half a lobe against each other, so that their edges weave, and the medallion. */
export const layers = [
  { path: cookie(47.2, 1.8), opacity: 0.1 },
  { path: cookie(41, -1.7), opacity: 0.15 },
] as const;
export const medallion = cookie(34.6, 1.5);
/** The scalloped circle of Material's nine-sided cookie: the shape the native screen clips the artwork to. */
export const frame = cookie(46, 4);

function fontOf(title: SurahTitle, size: number) {
  if (title.calligraphy) return `${size}px ${titleFont}`;
  return `bold ${size}px ${getComputedStyle(document.body).fontFamily}`;
}

let measuring: CanvasRenderingContext2D | null | undefined;

/** The title's size on a [side]-wide artwork: the largest that keeps it inside the medallion. */
function titleSize(title: SurahTitle, side: number): number {
  const size = side * (title.calligraphy ? 0.2 : 0.15);
  measuring ??= document.createElement("canvas").getContext("2d");
  if (!measuring) return size;
  measuring.font = fontOf(title, size);
  const width = measuring.measureText(title.text).width;
  const widest = (side * titleWidth) / 100;
  return width > widest ? (size * widest) / width : size;
}

/** The ground of a cover in the colours of a palette, on which its words or its sign stand. */
export function paintGround(
  context: CanvasRenderingContext2D,
  { base, mid, accent }: SurahPalette,
  side: number,
) {
  const unit = side / 100;
  const middle = side / 2;
  const light = context.createRadialGradient(middle, 42 * unit, 0, middle, 42 * unit, 75 * unit);
  light.addColorStop(0, mid);
  light.addColorStop(1, base);
  context.fillStyle = light;
  context.fillRect(0, 0, side, side);
  context.save();
  context.scale(unit, unit);
  context.fillStyle = accent;
  for (const { path, opacity } of layers) {
    context.globalAlpha = opacity;
    context.fill(new Path2D(path));
  }
  context.globalAlpha = 1;
  context.fillStyle = mix(mid, base, 0.6);
  context.fill(new Path2D(medallion));
  context.restore();
}

/** The artwork painted on [context], [side] pixels square. */
function paintArtwork(
  context: CanvasRenderingContext2D,
  surah: number,
  title: SurahTitle,
  side: number,
) {
  const palette = surahPalette(surah);
  paintGround(context, palette, side);
  const unit = side / 100;
  const middle = side / 2;
  context.textAlign = "center";
  context.textBaseline = "middle";
  context.direction = "rtl";
  context.fillStyle = "#fff7de";
  context.font = fontOf(title, titleSize(title, side));
  context.fillText(title.text, middle, titleMiddle * unit);
  context.fillStyle = palette.accent;
  context.font = fontOf({ text: "", calligraphy: false }, numberSize * unit);
  context.fillText(formatNumber(surah), middle, numberMiddle * unit);
}

/**
 * The artwork of [surah] as a [side]-pixel square PNG, for the system's media controls. The last few are kept: the
 * system asks again on every ayah, and a recitation stays in one surah for many of them.
 */
const images = new Map<string, string>();
export async function artworkImage(catalog: Catalog, surah: number, side: number): Promise<string> {
  const key = `${surah}:${side}`;
  const kept = images.get(key);
  if (kept) return kept;
  const title = await loadTitle(catalog, surah);
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = side;
  const context = canvas.getContext("2d");
  if (!context) throw new Error("No 2D canvas");
  paintArtwork(context, surah, title, side);
  const url = canvas.toDataURL("image/png");
  // A plain-name image is replaced once the title font arrives.
  if (title.calligraphy || !titleGlyph(catalog, surah)) {
    images.set(key, url);
    if (images.size > 3) images.delete(images.keys().next().value as string);
  }
  return url;
}
