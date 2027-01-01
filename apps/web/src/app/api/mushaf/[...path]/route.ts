import { readFile } from "node:fs/promises";
import { join } from "node:path";
import { env } from "@/env";
import { packHeaders as headers, openPack, packRoot } from "@/reader/pack";
import { searchAyahs } from "@/reader/search";
import { readParams } from "@/reader/tafsir-search/query";

const missing = () => new Response(null, { status: 404 });
// What a reader searches for is kept by no cache.
const uncached = { "Cache-Control": "private, no-store" };
const json = (body: unknown) => (body === undefined ? missing() : Response.json(body, { headers }));

// A line image of the print view, from the asset host when the deployment has one (next.config.ts rewrites the
// other image requests there), otherwise from the pack on disk.
async function lineImage(root: string, page: number, line: number) {
  const file = `lines/${page}/${line}.png`;
  if (!env.QURAN_ASSETS_URL) return readFile(join(root, file));
  const response = await fetch(`${env.QURAN_ASSETS_URL}/${file}`);
  if (!response.ok) throw new Error(`${file}: ${response.status}`);
  return Buffer.from(await response.arrayBuffer());
}

// Only explicitly listed assets and bounded numeric identifiers cross the filesystem boundary.
export async function GET(request: Request, context: RouteContext<"/api/mushaf/[...path]">) {
  const { path } = await context.params;
  const root = packRoot();
  const resource = path.join("/");
  const pack = openPack();
  if (!pack) return missing();
  if (
    /^lines\/[1-9]\d{0,2}\/(?:[1-9]|1[0-5])\.png$/.test(resource) ||
    /^ornaments\/(?:chapter_header|verse_marker|page_marker|quarter_marker_(?:left|right))(?:_night)?\.png$/.test(
      resource,
    ) ||
    /^ornaments\/chapter_header(?:_night)?\.webp$/.test(resource) ||
    /^fonts\/(?:Hafs_18|quran_numbers|quran_titles)\.ttf$/.test(resource)
  ) {
    try {
      const file = await readFile(join(root, resource));
      return new Response(file, {
        headers: {
          ...headers,
          "Content-Type": resource.endsWith(".png")
            ? "image/png"
            : resource.endsWith(".webp")
              ? "image/webp"
              : "font/ttf",
        },
      });
    } catch {
      return missing();
    }
  }
  if (/^print\/[1-9]\d{0,2}$/.test(resource)) {
    const page = pack.page(Number(path[1]));
    if (!page) return missing();
    try {
      await Promise.all(
        page.lines.map(async (line) => {
          if (line.empty) return;
          const png = await lineImage(root, page.page, line.line);
          line.image = `data:image/png;base64,${png.toString("base64")}`;
        }),
      );
    } catch {
      // Not a page that is missing, and not for a cache: the offline download asks for it again (lasting.ts).
      return new Response(null, { status: 503, headers: uncached });
    }
    // The slowest answer of the pack, up to a second for its fifteen images, and the same for everybody: Vercel's cache
    // spares the next reader's download the wait. The browser keeps no copy beside its own (`no-store` in offline.tsx).
    return json(page);
  }
  if (/^study\/(?:word|ayah|page|surah)\/[1-9]\d{0,8}$/.test(resource))
    return json(pack.details(String(path[1]), Number(path[2])));
  if (/^words\/\d{6,9}(,\d{6,9}){0,63}$/.test(resource))
    return json(pack.words(String(path[1]).split(",").map(Number)));
  // The first tafsir has a route of its own (../tafsir/1/[page]).
  if (/^tafsir\/(?:-1|[02-6])\/[1-9]\d{0,2}$/.test(resource) && Number(path[2]) <= 604)
    return json(pack.tafsir(Number(path[1]), Number(path[2])));
  if (resource === "lookup") return json(pack.searchIndex());
  if (resource === "search") {
    const params = new URL(request.url).searchParams;
    const q = params.get("q") ?? "";
    const offset = Number(params.get("offset") ?? 0);
    if (q.length > 512 || !Number.isSafeInteger(offset) || offset < 0)
      return new Response(null, { status: 400 });
    return Response.json(searchAyahs(pack.searchIndex(), q, offset), {
      headers: uncached,
    });
  }
  if (resource === "tafsir-search") {
    const query = readParams(new URL(request.url).searchParams);
    if (!query) return new Response(null, { status: 400 });
    return Response.json(await pack.searchTafsirs(query), { headers: uncached });
  }
  // Asked when the search opens (reader/navigation/search.tsx), for a server that was idle: it answers nothing.
  if (resource === "tafsir-search/ready") {
    await pack.prepareSearches();
    return new Response(null, { status: 204, headers: uncached });
  }
  if (resource === "tafsir-search/dictionary") {
    const dictionary = pack.dictionary();
    if (dictionary === undefined) return missing();
    return new Response(dictionary, {
      headers: { ...headers, "Content-Type": "text/plain; charset=utf-8" },
    });
  }
  return missing();
}
