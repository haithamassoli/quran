import type { NextConfig } from "next";
import createNextIntlPlugin from "next-intl/plugin";

// Validates environment variables at build time.
import "./src/env";

const withNextIntl = createNextIntlPlugin("./src/i18n/request.ts");

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
  typedRoutes: true,
  // Internal packages ship TypeScript source.
  transpilePackages: ["@aywabayan/ui"],
  // The site was in Arabic and English under /ar and /en; it is Arabic only now, without a language prefix.
  // Old links and search results keep working.
  async redirects() {
    // `/:path*` would send the bare `/ar` to an empty location, so it has a rule of its own.
    return ["ar", "en"].flatMap((locale) => [
      { source: `/${locale}`, destination: "/", permanent: true },
      { source: `/${locale}/:path+`, destination: "/:path+", permanent: true },
    ]);
  },
};

export default withNextIntl(nextConfig);
