/**
 * The green and the blue frames, painted in the browser from the pack's day frames by the shared core (shared/core `paintFrame`),
 * as Android and iOS paint theirs. A split point of its own (features.ts): it brings the Kotlin core, which the
 * reader's first load does without, and only a reader who looks at one of these themes needs it.
 */
import { paintFrame } from "@/lib/quran";
import type { PaintedOrnaments } from ".";

/** The day file of each frame reader.css draws, the only colours the core knows how to repaint. */
const files = {
  surah: "chapter_header.webp",
  ayah: "verse_marker.png",
  page: "page_marker.png",
} as const;
type Frame = keyof typeof files;

const painted = new Map<string, Promise<string>>();

/** The [frame] in [style] as the URL of a picture, painted once a visit for the day and once for the night. */
export function paintedFrame(
  style: PaintedOrnaments,
  frame: Frame,
  night: boolean,
): Promise<string> {
  const key = `${style}/${frame}/${night}`;
  let url = painted.get(key);
  if (!url) {
    url = paint(style, frame, night);
    painted.set(key, url);
    // Tried again the next time it is asked for: the network may be back.
    url.catch(() => painted.delete(key));
  }
  return url;
}

async function paint(style: PaintedOrnaments, frame: Frame, night: boolean) {
  const image = new Image();
  // As the boot script asks for the surah's frame (boot.tsx), so that both share one download.
  image.crossOrigin = "anonymous";
  image.src = `/api/mushaf/ornaments/${files[frame]}`;
  await image.decode();
  const canvas = document.createElement("canvas");
  canvas.width = image.naturalWidth;
  canvas.height = image.naturalHeight;
  const context = canvas.getContext("2d", { willReadFrequently: true });
  if (!context) throw new Error("No canvas");
  context.drawImage(image, 0, 0);
  const data = context.getImageData(0, 0, canvas.width, canvas.height);
  paintFrame(new Int32Array(data.data.buffer), canvas.width, frame, style, night);
  context.putImageData(data, 0, 0);
  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, "image/png"));
  if (!blob) throw new Error("No image");
  return URL.createObjectURL(blob);
}
