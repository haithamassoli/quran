import { expect, test } from "@playwright/test";

// The link that «شارك التطبيق» sends: a phone goes on to its store, everything else gets the page.

const APP_STORE = "https://apps.apple.com/app/id6846642919";
const GOOGLE_PLAY = "https://play.google.com/store/apps/details?id=com.haithamassoli.aywabayan";
const IPHONE =
  "Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Mobile/15E148 Safari/604.1";
const ANDROID =
  "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36";
const MAC =
  "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15";

for (const [device, userAgent, store] of [
  ["an iPhone", IPHONE, APP_STORE],
  ["an Android phone", ANDROID, GOOGLE_PLAY],
  ["an Android tablet", ANDROID.replace(" Mobile", ""), GOOGLE_PLAY],
  ["Google's crawler as a phone", `${ANDROID} (compatible; Googlebot/2.1)`, undefined],
  // Its name ends in a semicolon, not in a version.
  [
    "Huawei's crawler as a phone",
    `${ANDROID} (compatible;PetalBot;+https://webmaster.petalsearch.com/)`,
    undefined,
  ],
] as const) {
  test(`${device} gets ${store ? "its store" : "the page"} from /app`, async ({ request }) => {
    const response = await request.get("/app", {
      headers: { "User-Agent": userAgent },
      maxRedirects: 0,
    });
    // Temporary: a kept answer would send the next device to the wrong store.
    expect(response.status()).toBe(store ? 307 : 200);
    expect(response.headers().location).toBe(store);
  });
}

test.describe("a browser that asks as a Mac does", () => {
  test.use({ userAgent: MAC });

  test("shows a computer both stores and the code on /app", async ({ page }) => {
    await page.goto("/app");
    // By then the script that sends an iPad on has run, and must have left a Mac here.
    await page.waitForLoadState("networkidle");
    await expect(page.getByRole("link", { name: /App Store/ })).toHaveAttribute("href", APP_STORE);
    await expect(page.getByRole("link", { name: /Google Play/ })).toHaveAttribute(
      "href",
      GOOGLE_PLAY,
    );
    await expect(page.getByRole("img", { name: /رمز QR/ })).toBeVisible();
  });

  test("sends an iPad on to the App Store by its touch screen", async ({ page }) => {
    await page.route("https://apps.apple.com/**", (route) => route.fulfill({ body: "App Store" }));
    await page.addInitScript(() =>
      Object.defineProperty(navigator, "maxTouchPoints", { get: () => 5 }),
    );
    await page.goto("/app");
    await expect(page).toHaveURL(APP_STORE);
  });
});
