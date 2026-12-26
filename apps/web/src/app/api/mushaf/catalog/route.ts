import { connection } from "next/server";
import { env } from "@/env";
import { openPack, packHeaders, packRoot } from "@/reader/pack";

// The pack the build reads is the one the deployment serves (QURAN_PACK_BUNDLE).
const bundled = env.QURAN_PACK_BUNDLE === "1";

/**
 * The index of the mushaf: its surahs, juz, quarters and books, or null from a server without a pack.
 *
 * Apart from the rest of the pack (../[...path]) because every visit waits for it, as for the data of its page: a build
 * that bundles its pack writes it here, and any other server reads its pack as each request comes (../page/[page]).
 */
export async function GET() {
  if (!bundled) await connection();
  const pack = openPack();
  if (pack) return Response.json(pack.catalog(), { headers: packHeaders });
  // The build would write this answer for every reader of the deployment, so it has to fail instead.
  if (bundled) throw new Error(`QURAN_PACK_BUNDLE is 1, and there is no pack at ${packRoot()}`);
  return Response.json(null);
}
