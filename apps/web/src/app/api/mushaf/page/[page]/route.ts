import { connection } from "next/server";
import { env } from "@/env";
import { openPack, packHeaders } from "@/reader/pack";

const PAGES = 604;
// The pack the build reads is the one the deployment serves (QURAN_PACK_BUNDLE).
const bundled = env.QURAN_PACK_BUNDLE === "1";

export function generateStaticParams() {
  // One at least, which Next.js asks for; without a bundled pack it is not written either (GET).
  return Array.from({ length: bundled ? PAGES : 1 }, (_, i) => ({ page: String(i + 1) }));
}

/**
 * The data of one page of the mushaf: its words' boxes, its lines, markers and ayahs.
 *
 * Apart from the rest of the pack (../../[...path]) because every visit waits for one: a build that bundles its pack
 * writes all 604 here, where the function took more than a second to answer when it had been idle. Any other server
 * reads its pack as each request comes, since the pack may be mounted, or changed, after the build.
 */
export async function GET(_request: Request, { params }: RouteContext<"/api/mushaf/page/[page]">) {
  if (!bundled) await connection();
  const { page } = await params;
  const data = /^[1-9]\d{0,2}$/.test(page) ? openPack()?.page(Number(page)) : undefined;
  return data ? Response.json(data, { headers: packHeaders }) : new Response(null, { status: 404 });
}
