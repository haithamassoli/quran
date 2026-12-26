/**
 * The shared picture, drawn on a canvas as native `study/share/AyahShareImage.kt` lays it out: the surah's name in the
 * pack's title font inside the mushaf's chapter frame, the basmala before a surah's first ayah, the ayahs in the Hafs
 * font, centred, each closed by its number (Hafs draws a run of Arabic-Indic digits as the mushaf's medallion), and,
 * unless the reader hides it, the app's icon over «بواسطة تطبيق آي وبيان».
 *
 * The picture is 1080 pixels wide whatever the screen, the native layout's 360 dp at a density of three, so a phone
 * and a desktop share the same image; every size below is native's in dp times [density]. The preview shows this
 * canvas scaled down, so it cannot differ from what is sent.
 */
import { formatNumber } from "@/lib/format";
import { type Ornaments, papers, surahFrame } from "../ornaments";
import type { ShareAyah } from "./text";

export interface ImageContent {
  /** The ayahs drawn, in order: the range, or as much of its start as a picture holds. */
  ayahs: ShareAyah[];
  /** «سورة …» in words, written in Hafs when the title font is missing. */
  surahTitle: string;
  /** The glyph of «سورة …» in the title font (`Catalog.surahs[].title`). */
  title: number;
  /** Drawn when the range starts at the surah's first ayah. */
  basmala?: string;
  theme: "light" | "dark";
  /** The frames the reader chose for the mushaf, which the picture wears too. */
  ornaments: Ornaments;
  showAppName: boolean;
  /** «بواسطة تطبيق آي وبيان». */
  byApp: string;
}

export interface ImageAssets {
  frame: HTMLImageElement | null;
  /** The title font loaded; without it the surah's name is written in Hafs. */
  titles: boolean;
  /** The interface font, for the app's name. */
  ui: string;
}

const density = 3;
const width = 360 * density;
const side = 20 * density;
const quranSize = 21 * density;
const quranLine = 2 * quranSize;
const titleSize = 20 * density;
const logoSize = 28 * density;
const byAppSize = 11 * density;

/** Native's `LightAyahColors` and `DarkAyahColors`: the ink of the page and the header's colour in each «السمة». */
const colors = {
  light: {
    ink: "#000000",
    classic: "#AD865A",
    green: "#567A66",
    blue: "#3A6E85",
    lapis: "#835F26",
    purple: "#6D578A",
    pink: "#894E65",
    red: "#944A48",
    onyx: "#7D6030",
    turquoise: "#2F726D",
  },
  dark: {
    ink: "#DEDFE1",
    classic: "#717680",
    green: "#7F9A8A",
    blue: "#7E9BA8",
    lapis: "#AB926C",
    purple: "#9D92AF",
    pink: "#AE8E9A",
    red: "#B58D8A",
    onyx: "#AD946A",
    turquoise: "#7D9E9A",
  },
};

const titleFamily = "AywabayanTitles";
let titleFont: Promise<boolean> | undefined;

/** The title font, under a name of its own: the reader's stylesheet does not declare it. */
function loadTitles(): Promise<boolean> {
  titleFont ??= new FontFace(titleFamily, "url(/api/mushaf/fonts/quran_titles.ttf)")
    .load()
    .then((face) => {
      document.fonts.add(face);
      return true;
    })
    .catch(() => {
      titleFont = undefined;
      return false;
    });
  return titleFont;
}

async function loadFrame(dark: boolean, ornaments: Ornaments): Promise<HTMLImageElement | null> {
  const image = new Image();
  image.src = surahFrame(ornaments, dark);
  return image.decode().then(
    () => image,
    () => null,
  );
}

/**
 * Waits for what the picture is drawn with: a picture drawn before its fonts would be shared in the system font.
 * Rejects only when Hafs cannot be loaded; the frame and the title font are drawn without when missing.
 */
export async function loadAssets(dark: boolean, ornaments: Ornaments): Promise<ImageAssets> {
  const ui = getComputedStyle(document.body).fontFamily;
  const [frame, titles] = await Promise.all([
    loadFrame(dark, ornaments),
    loadTitles(),
    document.fonts.load(`${quranSize}px Hafs`, "بِسۡمِ"),
    document.fonts.load(`600 ${byAppSize}px ${ui}`, "آي وبيان").catch(() => []),
  ]);
  if (!document.fonts.check(`${quranSize}px Hafs`, "بِسۡمِ")) throw new Error("No Hafs font");
  return { frame, titles, ui };
}

/** Breaks [text] into lines no wider than [max], at spaces only. */
function wrap(context: CanvasRenderingContext2D, text: string, max: number): string[] {
  const lines: string[] = [];
  let line = "";
  for (const word of text.split(" ")) {
    const candidate = line ? `${line} ${word}` : word;
    if (line && context.measureText(candidate).width > max) {
      lines.push(line);
      line = word;
    } else {
      line = candidate;
    }
  }
  if (line) lines.push(line);
  return lines;
}

/** The ayahs one after another, each closed by its number; a no-break space keeps it with the ayah it closes. */
function withMarkers(ayahs: ShareAyah[]): string {
  return ayahs.map((ayah) => `${ayah.uthmani}\u00a0${formatNumber(ayah.ayah)}`).join(" ");
}

/** The app's icon (`src/app/icon.svg`) in a box of [size] at ([x], [y]). */
function drawLogo(context: CanvasRenderingContext2D, x: number, y: number, size: number) {
  context.save();
  context.translate(x, y);
  context.scale(size / 100, size / 100);
  context.fillStyle = "#1B6B4F";
  context.beginPath();
  context.roundRect(0, 0, 100, 100, 22);
  context.fill();
  context.fillStyle = "#FFF8E7";
  context.fill(
    new Path2D(
      "M58.25 42.04C58.83 40.3 59.51 37.93 59.51 35.87C59.51 32.5 57.46 31.02 54.45 31.02C47.76 31.02 39.48 38.24 39.48 46.94C39.48 51.05 41.33 53.58 45.7 54.53L56.51 56.85C51.71 58.86 42.96 60.65 37.01 60.65C31.26 60.65 26.36 58.49 26.36 51.53C26.36 49.26 27.1 45.99 27.89 43.04H26.83C24.93 48.26 24.09 53.48 24.09 57.12C24.09 66.76 30.05 70.61 37.27 70.61C43.33 70.61 51.24 67.87 55.67 64.5L57.67 55.59C58.25 53 57.35 48.95 51.19 47.52L40.33 45.04L40.59 44.73C41.75 43.41 47.29 39.62 51.98 39.62C53.82 39.62 55.88 40.2 57.51 42.04ZM70.85 25.38H69.79L65 31.29L66.79 63.13H67.84L70.64 54.48C71.27 52.48 71.59 50.42 71.59 48.31V38.4L73.69 35.93Z",
    ),
  );
  context.fillStyle = "#E2C27A";
  context.fill(
    new Path2D(
      "M45.55 79.57C45.6 79.52 45.6 78.83 45.55 78.78L41.12 74.35L37.16 78.31L33.21 74.35L28.73 78.83V79.52L33.21 84L37.16 80.05L41.12 84ZM60.99 21.53 61.57 22.11 64.21 20.85C65.79 20.85 68.69 23.12 70.8 23.12C73.27 23.12 74.43 21.06 75.91 16.47L75.17 16C74.12 17.9 73.17 19.06 71.8 19.06C69.85 19.06 67.63 16.69 65.63 16.69C64.84 16.69 64.1 17.05 63.42 18.06Z",
    ),
  );
  context.restore();
}

/**
 * Lays [content] out, sizes [canvas] to it and draws it. Laid out twice in effect, measured then drawn, because a
 * canvas loses its drawing state when its height changes.
 */
export function drawShareImage(
  canvas: HTMLCanvasElement,
  content: ImageContent,
  assets: ImageAssets,
) {
  const context = canvas.getContext("2d");
  if (!context) return;
  const palette = colors[content.theme];
  const quranFont = `${quranSize}px Hafs`;
  const max = width - 2 * side;
  context.font = quranFont;
  const basmala =
    content.basmala && content.ayahs[0]?.ayah === 1 ? wrap(context, content.basmala, max) : [];
  const ayahs = wrap(context, withMarkers(content.ayahs), max);
  const metrics = context.measureText("بِسۡمِ");
  const ascent = metrics.fontBoundingBoxAscent;
  const descent = metrics.fontBoundingBoxDescent;
  const frameHeight = assets.frame
    ? (max * assets.frame.naturalHeight) / assets.frame.naturalWidth
    : quranLine;
  const gap = 12 * density;
  const height =
    24 * density +
    frameHeight +
    (basmala.length ? gap + basmala.length * quranLine : 0) +
    gap +
    ayahs.length * quranLine +
    (content.showAppName ? 20 * density + logoSize + 6 * density + byAppSize * 1.5 : 0) +
    (content.showAppName ? 20 : 28) * density;

  canvas.width = width;
  canvas.height = Math.ceil(height);
  context.fillStyle = papers[content.ornaments][content.theme];
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.direction = "rtl";
  context.textAlign = "center";
  const center = width / 2;
  let y = 24 * density;

  if (assets.frame) context.drawImage(assets.frame, side, y, max, frameHeight);
  context.fillStyle = palette.ink;
  context.textBaseline = "middle";
  if (assets.titles) {
    context.font = `${titleSize}px ${titleFamily}`;
    context.fillText(String.fromCharCode(content.title), center, y + frameHeight / 2);
  } else {
    context.font = quranFont;
    context.fillText(content.surahTitle, center, y + frameHeight / 2);
  }
  y += frameHeight;

  context.font = quranFont;
  context.textBaseline = "alphabetic";
  // Each line centred in its 2 em, as Compose places a line in a taller line height.
  const lineBaseline = (quranLine - (ascent + descent)) / 2 + ascent;
  for (const lines of [basmala, ayahs]) {
    if (!lines.length) continue;
    y += gap;
    for (const line of lines) {
      context.fillText(line, center, y + lineBaseline);
      y += quranLine;
    }
  }

  if (content.showAppName) {
    y += 20 * density;
    drawLogo(context, center - logoSize / 2, y, logoSize);
    y += logoSize + 6 * density;
    context.font = `600 ${byAppSize}px ${assets.ui}`;
    context.fillStyle = palette[content.ornaments];
    context.textBaseline = "top";
    context.fillText(content.byApp, center, y);
  }
}

/** The canvas as a PNG file, named for the ayahs it holds. */
export function toPng(canvas: HTMLCanvasElement, name: string): Promise<File> {
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => {
      if (blob) resolve(new File([blob], `${name}.png`, { type: "image/png" }));
      else reject(new Error("No image"));
    }, "image/png"),
  );
}
