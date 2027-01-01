import { existsSync } from "node:fs";
import { expect, type Page, test, webkit } from "@playwright/test";

// What a first visit shows before its code is there. Safari draws nothing at all until a page holds 200 letters or a
// picture of more than 32 by 32 pixels, or its code and fonts have come: the line that says that the reader loads is
// shorter, so the loading view has a picture that draws nothing (src/reader/reader.tsx).

/** An address of each route that opens the reader, and the modes that an address can open. */
const paths = ["/", "/page/51", "/page/51?mode=practice", "/surah/2", "/surah/2/255"];

/** Opens [path] while its scripts are on their way, and stay there. */
async function openWithoutCode(page: Page, path: string) {
  await page.route(/\/_next\/static\/.*\.js/, () => {});
  await page.goto(path, { waitUntil: "commit" });
  await expect(page.getByRole("status")).toHaveText("جارٍ فتح المصحف…");
}

test("the loading view has a picture that Safari counts and nobody sees or hears", async ({
  page,
}) => {
  for (const path of paths) {
    await openWithoutCode(page, path);
    const status = page.getByRole("status");
    const picture = page.locator(".reader:has(> [role='status']) > svg");
    await expect(picture, path).toBeAttached();
    const box = await picture.boundingBox();
    expect((box?.width ?? 0) * (box?.height ?? 0), path).toBeGreaterThan(32 * 32);
    await expect(picture, path).toBeEmpty();
    await expect(picture, path).toHaveAttribute("aria-hidden", "true");
    // The line stands where it would without it, in the middle.
    const line = await status.boundingBox();
    const height = page.viewportSize()?.height ?? 0;
    expect((line?.y ?? 0) + (line?.height ?? 0) / 2, path).toBeCloseTo(height / 2, 0);
  }
});

test("Safari draws the loading view before the page's code is there", async ({ baseURL }) => {
  // CI installs Chromium alone: there the test above is the guard.
  test.skip(!existsSync(webkit.executablePath()), "Playwright's WebKit is not installed");
  const browser = await webkit.launch();
  for (const path of paths) {
    const page = await browser.newPage({ baseURL, serviceWorkers: "block" });
    await openWithoutCode(page, path);
    await expect
      .poll(() =>
        page.evaluate(() => performance.getEntriesByName("first-contentful-paint").length),
      )
      .toBe(1);
    await page.close();
  }
  await browser.close();
});
