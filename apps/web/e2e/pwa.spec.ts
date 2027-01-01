import { expect, test } from "@playwright/test";

// Installation, sharing and search metadata, the status pages and the service worker's offline page.
test.beforeEach(async ({ page }) => {
  await page.route("**/api/mushaf/catalog", (route) => route.fulfill({ json: null }));
});

test("the manifest makes the site installable, in Arabic and right to left", async ({
  request,
}) => {
  const response = await request.get("/manifest.webmanifest");
  expect(response.ok()).toBe(true);
  const manifest = await response.json();
  expect(manifest).toMatchObject({
    id: "/",
    name: "آي وبيان",
    lang: "ar",
    dir: "rtl",
    start_url: "/",
    display: "standalone",
  });
  const purposes = manifest.icons.map((icon: { sizes: string; purpose: string }) =>
    [icon.sizes, icon.purpose].join(" "),
  );
  expect(purposes).toEqual(
    expect.arrayContaining(["192x192 any", "512x512 any", "512x512 maskable"]),
  );
  for (const icon of manifest.icons) {
    const file = await request.get(icon.src);
    expect(file.ok(), icon.src).toBe(true);
  }
});

test("the home page shares with the site's image and describes the site", async ({
  page,
  request,
}) => {
  await page.goto("/");
  const meta = (property: string) =>
    page.locator(`meta[property="${property}"], meta[name="${property}"]`).first();

  await expect(meta("og:site_name")).toHaveAttribute("content", "آي وبيان");
  await expect(meta("og:locale")).toHaveAttribute("content", "ar_AR");
  await expect(meta("og:image:width")).toHaveAttribute("content", "1200");
  await expect(meta("og:image:height")).toHaveAttribute("content", "630");
  await expect(meta("og:image:alt")).toHaveAttribute("content", /آي وبيان/);
  await expect(meta("twitter:card")).toHaveAttribute("content", "summary_large_image");
  await expect(page.locator('link[rel="canonical"]')).toHaveAttribute(
    "href",
    /^https?:\/\/[^/]+\/?$/,
  );
  await expect(page.locator('link[rel="manifest"]')).toHaveCount(1);

  const image = await meta("og:image").getAttribute("content");
  expect(image).toBeTruthy();
  const file = await request.get(new URL(image ?? "").pathname);
  expect(file.headers()["content-type"]).toBe("image/jpeg");

  const { "@graph": described } = JSON.parse(
    (await page.locator('script[type="application/ld+json"]').textContent()) ?? "{}",
  );
  expect(described[0]).toMatchObject({ "@type": "WebSite", name: "آي وبيان", inLanguage: "ar" });
});

test("a surah page keeps the site's Open Graph fields next to its own", async ({ page }) => {
  await page.goto("/surah/36");
  const meta = (property: string) => page.locator(`meta[property="${property}"]`).first();

  await expect(meta("og:title")).toHaveAttribute("content", "سورة يس");
  await expect(meta("og:url")).toHaveAttribute("content", /\/surah\/36$/);
  // A page's openGraph replaces the layout's whole: these come from the shared helper.
  await expect(meta("og:site_name")).toHaveAttribute("content", "آي وبيان");
  await expect(meta("og:image")).toHaveAttribute("content", /\/og\/surah\/36\.jpg$/);

  const { "@graph": described } = JSON.parse(
    (await page.locator('script[type="application/ld+json"]').textContent()) ?? "{}",
  );
  expect(described[0]["@type"]).toBe("BreadcrumbList");
  expect(described[0].itemListElement[2]).toMatchObject({ position: 3, name: "سورة يس" });
});

test("an unknown address shows the 404 page", async ({ page }) => {
  const response = await page.goto("/no/such/page");
  expect(response?.status()).toBe(404);
  await expect(page.getByRole("heading", { level: 1, name: "الصفحة غير موجودة" })).toBeVisible();
  await expect(page.getByText("٤٠٤")).toBeVisible();
  await expect(page).toHaveTitle(/الصفحة غير موجودة/);
  await page.getByRole("link", { name: "افتح فهرس السور" }).click();
  await expect(page).toHaveURL(/\/$/);
});

test.describe("with the service worker", () => {
  test.use({ serviceWorkers: "allow" });

  test("a page that cannot load offline shows the offline page", async ({ page, context }) => {
    await page.goto("/");
    await page.evaluate(async () => {
      await navigator.serviceWorker.ready;
      // The worker claims the page on activation; the offline page is cached before that, during its install.
      if (!navigator.serviceWorker.controller)
        await new Promise((resolve) =>
          navigator.serviceWorker.addEventListener("controllerchange", resolve, { once: true }),
        );
    });

    await context.setOffline(true);
    // No reader download here, so the surah's page falls back to the offline page, at its own address.
    await page.goto("/surah/2");
    await expect(page).toHaveURL(/\/surah\/2$/);
    await expect(
      page.getByRole("heading", { level: 1, name: "لا يوجد اتصال بالإنترنت" }),
    ).toBeVisible();

    await context.setOffline(false);
    await page.getByRole("link", { name: "أعد المحاولة" }).click();
    await expect(
      page.getByRole("heading", { level: 1, name: "لا يوجد اتصال بالإنترنت" }),
    ).toHaveCount(0);
    await expect(page).toHaveURL(/\/surah\/2$/);
  });

  test("the offline page itself is not indexed", async ({ page }) => {
    await page.goto("/offline");
    await expect(page.locator('meta[name="robots"]')).toHaveAttribute("content", /noindex/);
  });
});
