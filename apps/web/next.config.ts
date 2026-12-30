import type { NextConfig } from "next";
import createNextIntlPlugin from "next-intl/plugin";

// Importing the module validates the environment variables at build time.
import { env } from "./src/env";
import { APP_LINKS } from "./src/lib/links";

const withNextIntl = createNextIntlPlugin({
  requestConfig: "./src/i18n/request.ts",
  experimental: {
    // The build parses the ICU messages, so the browser gets them ready to format, without the parser (10 KB) every
    // page loaded for it. An imported ar.json holds those parsed messages, not text: read one with a translator.
    messages: {
      path: "./messages",
      format: "json",
      locales: ["ar"],
      sourceLocale: "ar",
      precompile: true,
    },
  },
});

/**
 * The shared link, /app, leads a phone straight to its own store. Decided here, before the page and any cache, so the
 * page stays static, and a phone's browser hands the store's address to the store app as it does for a link. Temporary
 * (307), so no browser or cache keeps one device's answer. An iPad that calls itself a Mac is the page's to find.
 *
 * What reads a page for a preview or a search index also comes as a phone, and gets the page. Next.js matches a
 * header's whole value, and the case of its letters: hence the `.*` on both sides.
 */
const storeRedirects = [
  { device: "iPhone|iPad|iPod", store: APP_LINKS.ios },
  { device: "Android", store: APP_LINKS.android },
].map(({ device, store }) => ({
  source: "/app",
  has: [{ type: "header" as const, key: "user-agent", value: `.*(?:${device}).*` }],
  missing: [
    {
      type: "header" as const,
      key: "user-agent",
      value:
        ".*(?:[Bb]ot[/;-]|[Ss]pider|GoogleOther|facebookexternalhit|Google-InspectionTool|Lighthouse).*",
    },
  ],
  destination: store,
  permanent: false,
}));

const bundledPack = env.QURAN_PACK_BUNDLE === "1";

const nextConfig: NextConfig = {
  // A name for this build in the code itself, another one each time: what the sync noted at an earlier visit counts
  // only for the code that noted it (src/account/agreed.ts). Development has none, for its code changes as it runs.
  env: process.env.NODE_ENV === "production" ? { WEB_BUILD: crypto.randomUUID() } : {},
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
  typedRoutes: true,
  // Next.js renders a page anew, past every cache, for the visitors this names, by default the crawlers, the link
  // previews of the chats and Lighthouse: a page may stream its metadata after the <head>, where they do not look.
  // None does here (`ensureStatic` in app/layout.tsx), so it names nobody. `/.*/`, which the guide has for a site
  // without streamed metadata, names everybody, and no reader would get a page from a cache. A page that ever
  // streams needs the default back.
  htmlLimitedBots: /no visitor needs a page of its own/,
  // Internal packages ship TypeScript source.
  transpilePackages: ["@aywabayan/ui"],
  // Files that a function reads by their path, which the build cannot see by itself. The patterns are resolved from
  // apps/web, the folder the functions run in.
  outputFileTracingIncludes: {
    // What the pictures of links are drawn from (reader/share/card.ts).
    "/og/**": [
      "./src/reader/share/card-band.webp",
      "../../shared/ui/src/commonMain/composeResources/font/thmanyah_sans_{bold,medium}.otf",
      ...(bundledPack ? ["../../build/quran-pack/quran-data/quran-core.db"] : []),
    ],
    // A serverless host has no pack mount, so the build copies the two databases next to the mushaf route; the images
    // and fonts stay out of the bundle (QURAN_ASSETS_URL). The pattern matches pack.ts's default location. The route
    // is named to the letter: the build writes the catalog and the pages (/api/mushaf/page/[page]), whose functions
    // must not take 190 MB as well.
    ...(bundledPack && {
      "/api/mushaf/\\[...path\\]": [
        "../../build/quran-pack/quran-data/quran-{core,study}.db",
        // The indexes of the search in the tafsirs, 18 MB (scripts/build-tafsir-index.mjs).
        "../../build/quran-pack/quran-data/tafsir-search/*",
      ],
      // The preview of an ayah's page needs an ayah's text alone, as its picture does. The share page's texts are
      // written by the build too (/api/share/[surah]).
      "/surah/\\[id\\]/\\[ayahs\\]": ["../../build/quran-pack/quran-data/quran-core.db"],
    }),
  },
  // The service worker must reach every visitor as soon as it changes: no cache along the way may keep an old one.
  // Its scope is the whole site, which a worker at the root has without a Service-Worker-Allowed header.
  async headers() {
    return [
      {
        source: "/sw.js",
        headers: [
          { key: "Cache-Control", value: "no-cache, no-store, must-revalidate" },
          { key: "Content-Type", value: "application/javascript; charset=utf-8" },
        ],
      },
    ];
  },
  // The site was in Arabic and English under /ar and /en; it is Arabic only now, without a language prefix.
  // Old links and search results keep working.
  async redirects() {
    // `/:path*` would send the bare `/ar` to an empty location, so it has a rule of its own.
    const unprefixed = ["ar", "en"].flatMap((locale) => [
      { source: `/${locale}`, destination: "/", permanent: true },
      { source: `/${locale}/:path+`, destination: "/:path+", permanent: true },
    ]);
    return [...unprefixed, ...storeRedirects];
  },
  // With QURAN_ASSETS_URL the pack's images and fonts come from that host, behind the same paths: the pages, the
  // stylesheet and the offline copy keep same-origin URLs, so neither CORS nor the service worker changes. The
  // array form runs before dynamic routes, so the mushaf route never sees these paths.
  async rewrites() {
    if (!env.QURAN_ASSETS_URL) return [];
    return [
      {
        source: "/api/mushaf/:folder(lines|ornaments|fonts)/:file*",
        destination: `${env.QURAN_ASSETS_URL}/:folder/:file*`,
      },
    ];
  },
};

export default withNextIntl(nextConfig);
