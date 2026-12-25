/**
 * The surah's cover, as an album has one (native `listening/SurahArtwork.kt`): three cookies of nine soft lobes
 * inside each other on the palette's light, with «سورة …» in the mushaf's surah-title font and the surah's number
 * in the innermost.
 *
 * It is drawn twice from the same geometry: as SVG on the listening screen ([SurahArtwork]), and on a canvas as a
 * square PNG for the system's media controls ([artworkImage]), where an SVG image could not use the title font.
 * Every length is a fraction of the side, written in hundredths: the SVG's viewBox is 100 wide.
 *
 * Nothing about the artwork is stored: it comes from the surah's number, its palette and the pack's title font,
 * and without that font (offline before it was cached, or no glyph in the catalog) from the plain name.
 */
import { useEffect, useId, useState } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";
import { mix, surahPalette } from "./palettes";

/** The font-face of listening.css for the pack's `quran_titles.ttf`. */
const titleFont = "QuranTitles";
/** The widest the title may be inside the medallion, and the heights of the title and the number. */
const titleWidth = 56;
const titleMiddle = 47;
const numberMiddle = 65;
const numberSize = 7.8;

/**
 * A circle of [radius] around the middle that swells and shrinks by [wave] nine times, as a path that SVG and
 * canvas both take; a negative wave turns it by half a lobe.
 */
function cookie(radius: number, wave: number) {
  const points: string[] = [];
  const steps = 360;
  for (let i = 0; i < steps; i++) {
    const angle = (i / steps) * Math.PI * 2;
    const reach = radius + wave * Math.cos(angle * 9);
    const x = 50 + reach * Math.sin(angle);
    const y = 50 - reach * Math.cos(angle);
    points.push(`${i === 0 ? "M" : "L"}${x.toFixed(2)} ${y.toFixed(2)}`);
  }
  return `${points.join("")}Z`;
}

/** Two see-through cookies turned half a lobe against each other, so that their edges weave, and the medallion. */
const layers = [
  { path: cookie(47.2, 1.8), opacity: 0.1 },
  { path: cookie(41, -1.7), opacity: 0.15 },
] as const;
const medallion = cookie(34.6, 1.5);
/** The scalloped circle of Material's nine-sided cookie: the shape the native screen clips the artwork to. */
const frame = cookie(46, 4);

/** How a surah is named on its artwork: the calligraphic glyph of the title font, or the plain name in bold. */
export interface ArtworkTitle {
  text: string;
  calligraphy: boolean;
}

function glyphOf(catalog: Catalog, surah: number) {
  const code = catalog.surahs[surah - 1]?.title;
  return code ? String.fromCodePoint(code) : undefined;
}

function plainTitle(catalog: Catalog, surah: number): ArtworkTitle {
  return { text: catalog.surahs[surah - 1]?.name ?? "", calligraphy: false };
}

/** The title once its font is ready, so a glyph is never drawn as an empty box. */
async function loadTitle(catalog: Catalog, surah: number): Promise<ArtworkTitle> {
  const glyph = glyphOf(catalog, surah);
  if (!glyph || typeof document === "undefined" || !document.fonts)
    return plainTitle(catalog, surah);
  try {
    const faces = await document.fonts.load(`20px ${titleFont}`, glyph);
    if (faces.length > 0) return { text: glyph, calligraphy: true };
  } catch {
    // The font could not load (offline before it was cached): the plain name says the same.
  }
  return plainTitle(catalog, surah);
}

/** The title as far as the font already allows, without waiting. */
function readyTitle(catalog: Catalog, surah: number): ArtworkTitle {
  const glyph = glyphOf(catalog, surah);
  const ready =
    glyph && typeof document !== "undefined" && document.fonts?.check(`20px ${titleFont}`, glyph);
  return ready ? { text: glyph, calligraphy: true } : plainTitle(catalog, surah);
}

/** The title of [surah], the plain name first when the title font is not loaded yet. */
function useArtworkTitle(catalog: Catalog, surah: number): ArtworkTitle {
  const [loaded, setLoaded] = useState<{ surah: number; title: ArtworkTitle }>();
  useEffect(() => {
    let current = true;
    void loadTitle(catalog, surah).then((title) => {
      if (current) setLoaded({ surah, title });
    });
    return () => {
      current = false;
    };
  }, [catalog, surah]);
  // Never the previous surah's title over the new number and colours while the new one loads.
  return loaded?.surah === surah ? loaded.title : readyTitle(catalog, surah);
}

function fontOf(title: ArtworkTitle, size: number) {
  if (title.calligraphy) return `${size}px ${titleFont}`;
  const family =
    typeof document === "undefined" ? "sans-serif" : getComputedStyle(document.body).fontFamily;
  return `bold ${size}px ${family}`;
}

let measuring: CanvasRenderingContext2D | null | undefined;

/** The title's size on a [side]-wide artwork: the largest that keeps it inside the medallion. */
function titleSize(title: ArtworkTitle, side: number): number {
  const size = side * (title.calligraphy ? 0.2 : 0.15);
  if (typeof document === "undefined") return size;
  measuring ??= document.createElement("canvas").getContext("2d");
  if (!measuring) return size;
  measuring.font = fontOf(title, size);
  const width = measuring.measureText(title.text).width;
  const widest = (side * titleWidth) / 100;
  return width > widest ? (size * widest) / width : size;
}

/**
 * The artwork of [surah] filling its box, clipped to the cookie. Decoration only: the title beside it says the same.
 */
export function SurahArtwork({
  catalog,
  surah,
  className,
}: {
  catalog: Catalog;
  surah: number;
  className?: string;
}) {
  const id = useId().replace(/[^a-zA-Z0-9]/g, "");
  const title = useArtworkTitle(catalog, surah);
  const { base, mid, accent } = surahPalette(surah);
  const size = titleSize(title, 100);
  return (
    <svg
      viewBox="0 0 100 100"
      className={className}
      aria-hidden="true"
      focusable="false"
      // The surah's number keeps its place whatever the direction of the page.
      direction="ltr"
    >
      <defs>
        <radialGradient id={`${id}l`} cx="50" cy="42" r="75" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor={mid} />
          <stop offset="1" stopColor={base} />
        </radialGradient>
        <clipPath id={`${id}c`}>
          <path d={frame} />
        </clipPath>
      </defs>
      <g clipPath={`url(#${id}c)`}>
        <rect width="100" height="100" fill={`url(#${id}l)`} />
        {layers.map(({ path, opacity }) => (
          <path key={opacity} d={path} fill={accent} fillOpacity={opacity} />
        ))}
        <path d={medallion} fill={mix(mid, base, 0.6)} />
        <text
          x="50"
          y={titleMiddle}
          textAnchor="middle"
          dominantBaseline="central"
          fill="#fff7de"
          fontSize={size}
          fontFamily={title.calligraphy ? titleFont : undefined}
          fontWeight={title.calligraphy ? undefined : 700}
          direction="rtl"
        >
          {title.text}
        </text>
        <text
          x="50"
          y={numberMiddle}
          textAnchor="middle"
          dominantBaseline="central"
          fill={accent}
          fontSize={numberSize}
          fontWeight="700"
        >
          {formatNumber(surah)}
        </text>
      </g>
    </svg>
  );
}

/** The same artwork painted on [context], [side] pixels square. */
function paintArtwork(
  context: CanvasRenderingContext2D,
  surah: number,
  title: ArtworkTitle,
  side: number,
) {
  const { base, mid, accent } = surahPalette(surah);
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
  context.textAlign = "center";
  context.textBaseline = "middle";
  context.direction = "rtl";
  context.fillStyle = "#fff7de";
  context.font = fontOf(title, titleSize(title, side));
  context.fillText(title.text, middle, titleMiddle * unit);
  context.fillStyle = accent;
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
  if (title.calligraphy || !glyphOf(catalog, surah)) {
    images.set(key, url);
    if (images.size > 3) images.delete(images.keys().next().value as string);
  }
  return url;
}
