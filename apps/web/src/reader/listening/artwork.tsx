/**
 * The surah's cover, as an album has one (native `listening/SurahArtwork.kt`): a medallion in the middle of an
 * eight-pointed rosette on the palette's light, with «سورة …» in the mushaf's surah-title font and the surah's
 * number under it.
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
/** The medallion's radius, and the widest the title may be inside it. */
const medallion = 34;
const titleWidth = 60;
/** The two squares turned against each other and the two smaller ones between them: half side and angle. */
const squares = [
  [30, 0],
  [30, 45],
  [21, 22.5],
  [21, 67.5],
] as const;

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
 * The scalloped circle of Material's nine-sided cookie, in the 0–1 box of `objectBoundingBox`: the expressive shape
 * the native screen clips the artwork to.
 */
const cookiePath = (() => {
  const points: string[] = [];
  const steps = 180;
  for (let i = 0; i <= steps; i++) {
    const angle = (i / steps) * Math.PI * 2;
    const radius = 0.5 * (0.92 + 0.08 * Math.cos(angle * 9));
    const x = 0.5 + radius * Math.sin(angle);
    const y = 0.5 - radius * Math.cos(angle);
    points.push(`${i === 0 ? "M" : "L"}${x.toFixed(4)} ${y.toFixed(4)}`);
  }
  return `${points.join("")}Z`;
})();

/**
 * The artwork of [surah] filling its box, clipped to the cookie when [cookie]. Decoration only: the title beside
 * it says the same.
 */
export function SurahArtwork({
  catalog,
  surah,
  cookie,
  className,
}: {
  catalog: Catalog;
  surah: number;
  cookie?: boolean;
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
        {cookie && (
          <clipPath id={`${id}c`} clipPathUnits="objectBoundingBox">
            <path d={cookiePath} />
          </clipPath>
        )}
      </defs>
      <g clipPath={cookie ? `url(#${id}c)` : undefined}>
        <rect width="100" height="100" fill={`url(#${id}l)`} />
        <g fill="none" stroke={accent} strokeOpacity="0.5" strokeWidth="0.6">
          {squares.map(([half, angle]) => (
            <rect
              key={angle}
              x={50 - half}
              y={50 - half}
              width={half * 2}
              height={half * 2}
              transform={`rotate(${angle} 50 50)`}
            />
          ))}
          <circle cx="50" cy="50" r="38" />
          <circle cx="50" cy="50" r="44" strokeWidth="0.8" strokeDasharray="0.6 1.8" />
        </g>
        <circle
          cx="50"
          cy="50"
          r={medallion}
          fill={mix(mid, base, 0.55)}
          stroke={accent}
          strokeOpacity="0.7"
          strokeWidth="0.6"
        />
        <text
          x="50"
          y="50"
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
          y="86"
          textAnchor="middle"
          dominantBaseline="central"
          fill={accent}
          fontSize="7"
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
  context.strokeStyle = accent;
  context.globalAlpha = 0.5;
  context.lineWidth = 0.6 * unit;
  for (const [half, angle] of squares) {
    context.save();
    context.translate(middle, middle);
    context.rotate((angle * Math.PI) / 180);
    context.strokeRect(-half * unit, -half * unit, half * 2 * unit, half * 2 * unit);
    context.restore();
  }
  context.beginPath();
  context.arc(middle, middle, 38 * unit, 0, Math.PI * 2);
  context.stroke();
  context.setLineDash([0.6 * unit, 1.8 * unit]);
  context.lineWidth = 0.8 * unit;
  context.beginPath();
  context.arc(middle, middle, 44 * unit, 0, Math.PI * 2);
  context.stroke();
  context.setLineDash([]);
  context.globalAlpha = 1;
  context.beginPath();
  context.arc(middle, middle, medallion * unit, 0, Math.PI * 2);
  context.fillStyle = mix(mid, base, 0.55);
  context.fill();
  context.globalAlpha = 0.7;
  context.lineWidth = 0.6 * unit;
  context.stroke();
  context.globalAlpha = 1;
  context.textAlign = "center";
  context.textBaseline = "middle";
  context.direction = "rtl";
  context.fillStyle = "#fff7de";
  context.font = fontOf(title, titleSize(title, side));
  context.fillText(title.text, middle, middle);
  context.fillStyle = accent;
  context.font = fontOf({ text: "", calligraphy: false }, 7 * unit);
  context.fillText(formatNumber(surah), middle, 86 * unit);
}

/**
 * The artwork of [surah] as a [side]-pixel square PNG, for the system's media controls. The last few are kept: the
 * system asks again on every ayah, and a recitation stays in one surah for many of them.
 */
const images = new Map<string, string>();
export async function artworkImage(catalog: Catalog, surah: number, side = 512): Promise<string> {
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
