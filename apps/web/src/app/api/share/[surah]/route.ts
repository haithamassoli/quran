import { existsSync } from "node:fs";
import { join } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { packRoot } from "@/reader/pack";

// The texts the share page («مشاركة») needs and the mushaf route does not serve: every ayah of one surah in Uthmani
// and in imla'i spelling, the latter for «التشكيل», with its page (the bundled tafsirs are read by page), and the
// basmala the image draws above a surah's first ayah. One surah per response, so that stepping through a range
// does not ask again, and the response can be cached like the pages.

let core: DatabaseSync | undefined;
const fatiha = 1;
const tawbah = 9;

export async function GET(_request: Request, context: RouteContext<"/api/share/[surah]">) {
  const { surah } = await context.params;
  if (!/^[1-9]\d{0,2}$/.test(surah) || Number(surah) > 114) {
    return new Response(null, { status: 404 });
  }
  const file = join(packRoot(), "quran-core.db");
  if (!core && !existsSync(file)) return new Response(null, { status: 404 });
  core ??= new DatabaseSync(file, { readOnly: true });
  const number = Number(surah);
  const ayahs = core
    .prepare(
      "SELECT ayah,page,text_uthmani uthmani,text_imlaei imlaei FROM ayah WHERE surah=? ORDER BY ayah",
    )
    .all(number);
  // The mushaf opens every surah with the basmala but al-Fatiha, where it is the first ayah, and at-Tawbah.
  const basmala =
    number === fatiha || number === tawbah
      ? undefined
      : core.prepare("SELECT text_uthmani FROM ayah WHERE ayah_key=1001").get()?.text_uthmani;
  return Response.json(
    { ayahs, basmala },
    { headers: { "Cache-Control": "public, max-age=86400, stale-while-revalidate=3600" } },
  );
}
