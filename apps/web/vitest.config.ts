import { defineConfig } from "vitest/config";

export default defineConfig({
  resolve: {
    // Reads the "@/*" alias from tsconfig.json.
    tsconfigPaths: true,
  },
  test: {
    environment: "node",
    include: ["src/**/*.test.ts"],
    env: {
      // Fixed origin (with a trailing slash, which env.ts must strip) so URL assertions are stable.
      NEXT_PUBLIC_SITE_URL: "https://quran.test/",
    },
  },
});
