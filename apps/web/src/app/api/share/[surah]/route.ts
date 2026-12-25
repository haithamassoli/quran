import { coreDatabase } from "@/reader/ayah-texts";
import { opensWithBasmala } from "@/reader/basmala";

// The texts the share page («مشاركة») needs and the mushaf route does not serve: every ayah of one surah in Uthmani
// and in imla'i spelling, the latter for «التشكيل», with its page (the bundled tafsirs are read by page), and the
// basmala the image draws above a surah's first ayah. One surah per response, so that stepping through a range
// does not ask again, and the response can be cached like the pages.

export async function GET(_request: Request, context: RouteContext<"/api/share/[surah]">) {
  const { surah } = await context.params;
  if (!/^[1-9]\d{0,2}$/.test(surah) || Number(surah) > 114) {
    return new Response(null, { status: 404 });
  }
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
  return Response.json(
    { ayahs, basmala },
    { headers: { "Cache-Control": "public, max-age=86400, stale-while-revalidate=3600" } },
  );
}
