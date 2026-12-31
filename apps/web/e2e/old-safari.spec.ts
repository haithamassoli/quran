import { expect, test } from "@playwright/test";
import { pageFont, pageFontIndex } from "./page-font";
import { reader } from "./reader";
import { silence } from "./silent-clip";

// An iPhone that stays on iOS 16 has no `AbortSignal.any` (src/lib/any-signal.ts): it is taken away here.
test("without AbortSignal.any a page turned to has its font and an ayah plays", async ({
  page,
}) => {
  await page.addInitScript(() => {
    Reflect.deleteProperty(AbortSignal, "any");
    localStorage.setItem("reader-tour", "1");
  });
  await reader(page);
  await page.route("**/api/tajweed/1", (route) => route.fulfill({ body: pageFontIndex }));
  await page.route("https://verses.quran.foundation/**", (route) =>
    route.fulfill({
      contentType: "font/ttf",
      headers: { "Access-Control-Allow-Origin": "*" },
      body: pageFont,
    }),
  );
  await page.route("https://everyayah.com/**", (route) => route.fulfill(silence(80_000)));
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/page/1");
  // The page's first script asks for the font of this one, without the code in question.
  await expect(page.locator('[data-page="1"] .qcf-run')).toBeVisible();
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/\/page\/2$/);
  await expect(page.locator('[data-page="2"] .qcf-run')).toBeVisible();

  await page.getByRole("button", { name: "استماع", exact: true }).click();
  await expect(page.getByRole("button", { name: "إيقاف التلاوة مؤقّتًا" })).toBeVisible();
});
