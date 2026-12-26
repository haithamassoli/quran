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
 * The first tafsir of the pack on one page of the mushaf, by the keys of the ayahs.
 *
 * Every sheet of an ayah quotes it (navigation/actions.tsx), whichever book the reader studies in, and it is the
 * shortest: a build that bundles its pack writes it, 2 MB, as it writes the pages (../../../page/[page]). The others
 * are fifty times as much, and a function answers for them (../../../[...path]).
 */
export async function GET(
  _request: Request,
  { params }: RouteContext<"/api/mushaf/tafsir/1/[page]">,
) {
  const { page } = await params;
  if (!/^[1-9]\d{0,2}$/.test(page) || Number(page) > PAGES) {
    return new Response(null, { status: 404 });
  }
  // Only for one there is: a deployment runs without the flag, and would answer any other with an error here.
  if (!bundled) await connection();
  const texts = openPack()?.tafsir(1, Number(page));
  return texts
    ? Response.json(texts, { headers: packHeaders })
    : new Response(null, { status: 404 });
}
