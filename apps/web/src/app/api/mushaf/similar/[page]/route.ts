import { connection } from "next/server";
import { env } from "@/env";
import { openPack } from "@/reader/pack";
import { similarPages } from "@/reader/similar/pages";
import { nativeRows, rowHeaders } from "../../../native-rows";

const PAGES = 604;
// The pack the build reads is the one the deployment serves (QURAN_PACK_BUNDLE).
const bundled = env.QURAN_PACK_BUNDLE === "1";

export function generateStaticParams() {
  // One at least, which Next.js asks for; without a bundled pack it is not written either (GET).
  return Array.from({ length: bundled ? PAGES : 1 }, (_, i) => ({ page: String(i + 1) }));
}

let answer: ReturnType<typeof similarPages> | undefined;

/**
 * What the cards and the suggestions of one page's ayahs need, 10 KB: an ayah's sheet leads to its own cards alone, for
 * which a browser had to load the whole table (/api/similar/table) and every ayah, 650 KB, and index their wording.
 *
 * A build that bundles its pack writes them, as it writes the pages (../../page/[page]). Where there is none the reader
 * falls back on the whole, as it does in a mushaf downloaded for offline, which has no copy of these.
 */
export async function GET(
  _request: Request,
  { params }: RouteContext<"/api/mushaf/similar/[page]">,
) {
  const { page } = await params;
  if (!/^[1-9]\d{0,2}$/.test(page) || Number(page) > PAGES) {
    return new Response(null, { status: 404 });
  }
  // Only for one there is: a deployment runs without the flag, and would answer any other with an error here.
  if (!bundled) await connection();
  const pack = openPack();
  if (!pack) return new Response(null, { status: 404 });
  try {
    answer ??= similarPages(pack.ayahs(), nativeRows("search/similar.tsv"));
  } catch {
    return new Response(null, { status: 404 });
  }
  return Response.json(answer(Number(page)), { headers: rowHeaders });
}
