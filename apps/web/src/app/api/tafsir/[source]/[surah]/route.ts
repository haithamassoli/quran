import { wahyBooks } from "@/reader/study/catalog";
import { askUpstream, relayed } from "../../../relay";

/**
 * The wait that [headers] ask for, in whole seconds, or 0. A date counts from the clock of the server that wrote it:
 * only here are both of its headers at hand, since the browser sees the date of our own answer.
 */
function secondsToWait(headers: Headers) {
  const said = headers.get("retry-after") ?? "";
  const since = Date.parse(headers.get("date") ?? "") || Date.now();
  return Math.ceil(Math.max(0, Number(said) || (Date.parse(said) - since) / 1000 || 0));
}

// Wahy's public reader doesn't grant cross-origin access. Only forward a catalog
// ID and canonical chapter number. No reader queries, credentials or pack data.
export async function GET(request: Request, context: RouteContext<"/api/tafsir/[source]/[surah]">) {
  const { source, surah } = await context.params;
  const book = wahyBooks.find((entry) => String(entry.book) === source);
  if (!book || !/^[1-9]\d{0,2}$/.test(surah) || Number(surah) > 114) {
    return new Response(null, { status: 404 });
  }
  try {
    const url = `https://web.wahy.net/api/source/${book.book}/${surah}`;
    // As long as a surah of a recitation gets: several chapters share a slow line, and the browser gives up on one
    // that has stopped (reader/study/wahy.ts), which ends this request too.
    const result = await askUpstream(request, url, 300_000);
    if (result.ok && result.headers.get("content-type")?.startsWith("application/json")) {
      return relayed(result.body, "application/json", 86400);
    }
    // For how long Wahy wants to be left alone: every reader of the web app asks it from here.
    const wait = secondsToWait(result.headers);
    if (wait > 0) {
      return new Response(null, { status: 503, headers: { "Retry-After": String(wait) } });
    }
  } catch {
    // The UI offers a retry without exposing upstream errors.
  }
  return new Response(null, { status: 502 });
}
