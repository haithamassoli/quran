import { defineConfig } from "vitest/config";

export default defineConfig({
  resolve: {
    // Reads the "@/*" alias from tsconfig.json.
    tsconfigPaths: true,
  },
  test: {
    environment: "node",
    // The first test of a file waits for the Kotlin core: on a busy machine longer than the usual 5 seconds.
    testTimeout: 30_000,
    include: ["src/**/*.test.ts"],
    env: {
      // Fixed origin (with a trailing slash, which env.ts must strip) so URL assertions are stable.
      NEXT_PUBLIC_SITE_URL: "https://quran.test/",
    },
    // The Kotlin core is 400 modules (gradle.properties). Node itself loads them, once for each test file: Vitest would
    // run every one of them again when a test starts over with `vi.resetModules()`, as another tab or visit does.
    server: { deps: { external: [/\/shared\/core\/build\//] } },
  },
});
