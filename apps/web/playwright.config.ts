import { defineConfig, devices } from "@playwright/test";

// PLAYWRIGHT_E2E_PORT lets two worktrees run their tests side by side (turbo passes PLAYWRIGHT_* through).
const PORT = Number(process.env.PLAYWRIGHT_E2E_PORT || 3100);
if (!Number.isInteger(PORT) || PORT <= 0 || PORT > 65535) {
  throw new Error(
    `PLAYWRIGHT_E2E_PORT must be a port number, not "${process.env.PLAYWRIGHT_E2E_PORT}"`,
  );
}
const baseURL = `http://localhost:${PORT}`;
const isCI = Boolean(process.env.CI);

/** Runs against the production build: run `next build` first (the turbo `e2e` task does). */
export default defineConfig({
  testDir: "./e2e",
  outputDir: "./test-results",
  fullyParallel: true,
  forbidOnly: isCI,
  // A test that passes only on a retry fails CI instead of hiding in the report: a flaky test is a bug, in the test
  // or in the app. The retries stay, so that the failing run records its trace (`on-first-retry` below).
  failOnFlakyTests: isCI,
  retries: isCI ? 2 : 0,
  // No test here is about speed. With Playwright's 5 seconds for a wait and 30 for a test, a machine that is busy for
  // half a minute fails whatever runs then. A wait still ends as soon as the page is there.
  expect: { timeout: 20_000 },
  timeout: 90_000,
  reporter: isCI ? [["github"], ["html", { open: "never" }]] : "list",
  use: {
    baseURL,
    trace: "on-first-retry",
    // The site's service worker fetches pack and chunk requests itself, and page.route() does not see a worker's
    // requests: the specs that stub the network would reach the server instead. pwa.spec.ts allows it.
    serviceWorkers: "block",
    // The tests that say the tour is over are about something else: «ما الجديد» would cover the page in each of them.
    // Its own tests take this away.
    storageState: {
      cookies: [],
      origins: [{ origin: baseURL, localStorage: [{ name: "reader-news", value: "1" }] }],
    },
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: {
    command: `pnpm exec next start --port ${PORT}`,
    url: baseURL,
    // Never reuse a server that is already up: it may be another worktree's build, and the tests would pass
    // or fail against code that is not this one. A busy port fails the run instead; pick another port above.
    reuseExistingServer: false,
    timeout: 60_000,
  },
});
