import { connection } from "next/server";
import { env } from "@/env";
import { openPack, type Pack, packHeaders } from "@/reader/pack";

// The pack the build reads is the one the deployment serves (QURAN_PACK_BUNDLE).
const bundled = env.QURAN_PACK_BUNDLE === "1";

const texts = {
  /** Every ayah, for the features that need them all and do not search: 370 KB, where the search's index is 620. */
  ayahs: (pack: Pack) => pack.ayahs(),
  /** What each quarter begins with, for the index and the search: 5 KB that every visit waited for in the catalog. */
  quarters: (pack: Pack) => pack.quarterTexts(),
  /** The card of every surah: 13 KB, where the study of a single one may be 75. */
  surahs: (pack: Pack) => pack.surahFacts(),
};

export function generateStaticParams() {
  return Object.keys(texts).map((of) => ({ of }));
}

/**
 * The texts that only some features of the reader ask for. A build that bundles its pack writes them, as it writes the
 * pages (../../page/[page]); any other server reads its pack as each request comes.
 */
export async function GET(_request: Request, { params }: RouteContext<"/api/mushaf/texts/[of]">) {
  const { of } = await params;
  if (!Object.hasOwn(texts, of)) return new Response(null, { status: 404 });
  if (!bundled) await connection();
  const pack = openPack();
  if (!pack) return new Response(null, { status: 404 });
  return Response.json(texts[of as keyof typeof texts](pack), { headers: packHeaders });
}
