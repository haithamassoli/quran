import { extraBooks } from "@/reader/study/catalog";

// Wahy's public reader doesn't grant cross-origin access. Only forward a catalog
// ID and canonical chapter number. No reader queries, credentials or pack data.
export async function GET(request: Request, context: RouteContext<"/api/tafsir/[source]/[surah]">) {
  const { source, surah } = await context.params;
  const book = extraBooks.find((entry) => String(entry.book) === source);
  if (!book || !/^[1-9]\d{0,2}$/.test(surah) || Number(surah) > 114) {
    return new Response(null, { status: 404 });
  }
  try {
    const result = await fetch(`https://web.wahy.net/api/source/${book.book}/${surah}`, {
      redirect: "error",
      signal: AbortSignal.any([request.signal, AbortSignal.timeout(60_000)]),
    });
    if (result.ok && result.headers.get("content-type")?.startsWith("application/json")) {
      return new Response(result.body, {
        headers: {
          "Content-Type": "application/json",
          "Cache-Control": "public, max-age=86400",
          "X-Content-Type-Options": "nosniff",
        },
      });
    }
  } catch {
    // The UI offers a retry without exposing upstream errors.
  }
  return new Response(null, { status: 502 });
}
