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
};

export default withNextIntl(nextConfig);
