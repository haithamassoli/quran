import shareImage from "@/assets/og-image.jpg";
import { findLink } from "@/lib/quran";
import { packHeaders } from "@/reader/pack";
import { linkCard } from "@/reader/share/card";

/**
 * The picture of a link's preview, at the link's own path: `/og/surah/2/255.jpg`. Outside /api, and with a file name,
 * because some of the crawlers that fetch it judge an address by its looks. Drawn when it is first asked for: the
 * ranges of a surah are too many to draw ahead, and the CDN keeps each one (`packHeaders`).
 */
export async function GET(request: Request) {
  // The path as it was asked for: the decoded one could hide a `?`, and each query would be another copy.
  const { pathname, search } = new URL(request.url);
  const path = pathname.slice("/og".length);
  const link = path.endsWith(".jpg") ? findLink(path.slice(0, -4)) : undefined;
  // One address for a picture: another spelling of the same place would be drawn and kept again.
  if (!link || `${link.path}.jpg` !== path) return new Response(null, { status: 404 });
  if (search)
    return new Response(null, {
      status: 308,
      headers: { Location: new URL(pathname, request.url).href },
    });
  const card = await linkCard(link).catch((error: unknown) => {
    console.error("Could not draw the picture of", path, error);
    return undefined;
  });
  // Without the pack the link still has a picture: the site's own. Nothing keeps that answer.
  if (!card)
    return new Response(null, {
      status: 307,
      headers: {
        Location: new URL(shareImage.src, request.url).href,
        "Cache-Control": "no-store",
      },
    });
  return new Response(new Uint8Array(card), {
    headers: { ...packHeaders, "Content-Type": "image/jpeg" },
  });
}
