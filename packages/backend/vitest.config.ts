import { defineConfig } from "vitest/config";

export default defineConfig({
  test: {
    environment: "node",
    include: ["test/**/*.test.ts"],
    // Convex's component is TypeScript as published, and its own tests' modules are found by Vite.
    server: { deps: { inline: ["@convex-dev/better-auth", "convex-test"] } },
    env: {
      CONVEX_SITE_URL: "https://server.test",
      SITE_URL: "https://quran.test",
      BETTER_AUTH_SECRET: "0123456789abcdef0123456789abcdef",
      GOOGLE_CLIENT_IDS: "web.google.test",
      GOOGLE_CLIENT_SECRET: "secret",
      APPLE_SERVICE_ID: "service.apple.test",
      APPLE_CLIENT_SECRET: "secret",
      APPLE_BUNDLE_IDS: "app.apple.test",
      SIGN_IN_TEST: "1",
    },
  },
});
