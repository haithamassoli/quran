import { connection } from "next/server";
import { env } from "@/env";
import { coreDatabase } from "@/reader/ayah-texts";
import { opensWithBasmala } from "@/reader/basmala";
import { packHeaders } from "@/reader/pack";

const SURAHS = 114;
// The pack the build reads is the one the deployment serves (QURAN_PACK_BUNDLE).
const bundled = env.QURAN_PACK_BUNDLE === "1";

export function generateStaticParams() {
  // One at least, which Next.js asks for; without a bundled pack it is not written either (GET).
  return Array.from({ length: bundled ? SURAHS : 1 }, (_, i) => ({ surah: String(i + 1) }));
}

/**
 * The texts the share page («مشاركة») needs and the mushaf route does not serve: every ayah of one surah in Uthmani
 * and in imla'i spelling, the latter for «التشكيل», with its page (the bundled tafsirs are read by page), and the
 * basmala the image draws above a surah's first ayah. One surah per response, so that stepping through a range does
 * not ask again.
 *
 * The image waits for them, so a build that bundles its pack writes all 114, as it writes the pages
 * (../../mushaf/page/[page]).
 */
export async function GET(_request: Request, context: RouteContext<"/api/share/[surah]">) {
  const { surah } = await context.params;
  if (!/^[1-9]\d{0,2}$/.test(surah) || Number(surah) > SURAHS) {
    return new Response(null, { status: 404 });
  }
  // Only for one there is: a deployment runs without the flag, and would answer any other with an error here.
  if (!bundled) await connection();
  const core = coreDatabase();
  if (!core) return new Response(null, { status: 404 });
  const number = Number(surah);
  const ayahs = core
    .prepare(
      "SELECT ayah,page,text_uthmani uthmani,text_imlaei imlaei FROM ayah WHERE surah=? ORDER BY ayah",
    )
    .all(number);
  const basmala = opensWithBasmala(number)
    ? core.prepare("SELECT text_uthmani FROM ayah WHERE ayah_key=1001").get()?.text_uthmani
    : undefined;
  return Response.json({ ayahs, basmala }, { headers: packHeaders });
}
