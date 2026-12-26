import { connection } from "next/server";
import { env } from "@/env";
import { frameFiles, type PaintedOrnaments, paintedStyles } from "@/reader/ornaments";
import { paintedFrame } from "@/reader/ornaments/paint";
import { packHeaders } from "@/reader/pack";

// The deployment that bundles its pack names the host of that pack's images too (QURAN_ASSETS_URL).
const bundled = env.QURAN_PACK_BUNDLE === "1";

export function generateStaticParams() {
  const all = paintedStyles.flatMap((style) =>
    Object.keys(frameFiles).map((file) => ({ style, file })),
  );
  // One at least, which Next.js asks for; without a bundled pack it is not written either (GET).
  return bundled ? all : all.slice(0, 1);
}

/**
 * A frame of the mushaf in the colours of a painted theme («السمة»).
 *
 * Most visitors read with the green frames, so they are ready pictures like the pack's own: a build that bundles its
 * pack writes all of them here, as it writes the pages (../../../page/[page]). Any other server paints each one when
 * it is first asked for.
 */
export async function GET(
  _request: Request,
  { params }: RouteContext<"/api/mushaf/frames/[style]/[file]">,
) {
  const { style, file } = await params;
  if (!paintedStyles.includes(style as PaintedOrnaments) || !Object.hasOwn(frameFiles, file))
    return new Response(null, { status: 404 });
  // Only for one there is: a deployment runs without the flag, and would answer any other with an error here.
  if (!bundled) await connection();
  let picture: string;
  try {
    picture = await paintedFrame(style as PaintedOrnaments, file as keyof typeof frameFiles);
  } catch (error) {
    // A deployment without its frames must fail in the build, not in front of a reader.
    if (bundled) throw error;
    // The pack may not be mounted yet, or its image host may be down for a moment: nothing may keep this answer.
    return new Response(null, { status: 503, headers: { "Cache-Control": "no-store" } });
  }
  return new Response(Buffer.from(picture, "base64"), {
    headers: { ...packHeaders, "Content-Type": "image/webp" },
  });
}
