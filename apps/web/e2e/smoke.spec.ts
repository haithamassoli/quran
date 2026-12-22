import { expect, test } from "@playwright/test";

// The original index and static metadata remain available on a host without the pack.
test.beforeEach(async ({ page }) => {
  await page.route("**/api/mushaf/catalog", (route) => route.fulfill({ json: null }));
});

test("the index lists all 114 surahs, right to left", async ({ page }) => {
  await page.goto("/");

  await expect(page.locator("html")).toHaveAttribute("lang", "ar");
  await expect(page.locator("html")).toHaveAttribute("dir", "rtl");
  await expect(page.getByRole("heading", { level: 1, name: "فهرس السور" })).toBeVisible();

  const rows = page.getByRole("list", { name: "السور" }).getByRole("listitem");
  await expect(rows).toHaveCount(114);
  await expect(rows.first()).toContainText("الفاتحة");
  await expect(rows.last()).toContainText("الناس");
});

test("search narrows the list by Arabic name, number or Latin name", async ({ page }) => {
  await page.goto("/");
  const search = page.getByRole("textbox", { name: "ابحث عن سورة" });
  const rows = page.getByRole("list", { name: "السور" }).getByRole("listitem");

  // Typed without vowel marks and with ha instead of ta marbuta.
  await search.fill("بقره");
  await expect(rows).toHaveCount(1);
  await expect(rows.first()).toContainText("البقرة");

  await search.fill("18");
  await expect(rows).toHaveCount(1);
  await expect(rows.first()).toContainText("الكهف");

  await search.fill("yasin");
  await expect(rows).toHaveCount(1);
  await expect(rows.first()).toContainText("يس");

  await search.fill("no such surah");
  await expect(page.getByRole("list", { name: "السور" })).toHaveCount(0);
  await expect(page.getByText("لا توجد سورة تطابق")).toBeVisible();

  await page.getByRole("button", { name: "امسح البحث" }).first().click();
  await expect(rows).toHaveCount(114);
});

test("a surah page opens from the index and links to its neighbours", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("link", { name: /البقرة/ }).click();

  await expect(page).toHaveURL(/\/surah\/2$/);
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("سورة البقرة");
  await expect(page).toHaveTitle(/سورة البقرة/);

  await page.getByRole("link", { name: /السورة التالية/ }).click();
  await expect(page).toHaveURL(/\/surah\/3$/);
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("سورة آل عمران");
});

test("a reader who had chosen the removed paper theme gets the light one", async ({ page }) => {
  await page.goto("/");
  await page.evaluate(() => localStorage.setItem("theme", "sepia"));
  await page.reload();

  await expect(page.locator("html")).toHaveAttribute("data-theme", "light");
  await page.getByRole("button", { name: "المظهر" }).click();
  await expect(page.getByRole("menuitemradio", { name: "فاتح" })).toBeChecked();
});

test("the old language-prefixed addresses lead to the same page", async ({ page }) => {
  await page.goto("/ar/surah/36");
  await expect(page).toHaveURL(/\/surah\/36$/);

  await page.goto("/en");
  await expect(page).toHaveURL(/\/$/);
  await expect(page.locator("html")).toHaveAttribute("lang", "ar");
});

test("a surah number outside the mushaf is a real 404", async ({ request }) => {
  const response = await request.get("/surah/115");
  expect(response.status()).toBe(404);
});

test("an unknown address is a real 404", async ({ request }) => {
  const response = await request.get("/no/such/page");
  expect(response.status()).toBe(404);
});
