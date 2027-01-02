import { expect, test } from "@playwright/test";
import { reader } from "./reader";

// What a search engine or an assistant gets, which reads the HTML and often runs no script: the reader draws the mushaf
// and would leave it nothing.
test.describe("without scripts", () => {
  test.use({ javaScriptEnabled: false });

  test("the home page says what the site is and leads on", async ({ page }) => {
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1, name: /^آي وبيان/ })).toBeVisible();
    await expect(page.getByText("جارٍ فتح المصحف…")).toBeHidden();

    await page
      .getByRole("contentinfo")
      .getByRole("link", { name: "فهرس سور القرآن الكريم" })
      .click();
    await expect(page).toHaveURL(/\/surah$/);
    const rows = page.getByRole("list", { name: "السور" }).getByRole("listitem");
    await expect(rows).toHaveCount(114);

    await rows.nth(17).getByRole("link").click();
    await expect(page).toHaveURL(/\/surah\/18$/);
    await expect(page.getByRole("heading", { level: 1, name: "سورة الكهف" })).toBeVisible();
    await expect(page.getByRole("definition").first()).toHaveText("١٨");
    // A page to read: the one size and weight of the hidden words (reader.css) are not for it.
    await expect(page.locator("article h1 > span")).toHaveCSS("font-weight", "700");
  });
});

test("the words beside the mushaf take no room, and no focus unseen", async ({ page }) => {
  // The mushaf is on its way for as long as the test needs it.
  await page.route("**/api/mushaf/catalog", () => {});
  await page.goto("/surah/18");
  await expect(page.getByRole("status").filter({ hasText: "جارٍ فتح المصحف" })).toBeVisible();

  const words = page.locator(".reader-words");
  const size = () => words.evaluate((element) => element.getBoundingClientRect().height);
  expect(await size()).toBe(1);
  expect(
    await page.evaluate(() => document.documentElement.scrollHeight - window.innerHeight),
  ).toBe(0);

  // Hidden in one size and weight, which Chromium lays out sooner; seen, in their own.
  const fonts = () =>
    words.evaluate(
      (element) =>
        new Set([...element.querySelectorAll("*")].map((part) => getComputedStyle(part).font)).size,
    );
  expect(await fonts()).toBe(1);

  await words.getByRole("link").first().focus();
  expect(await fonts()).toBeGreaterThan(1);
  expect(await size()).toBeGreaterThan(100);
  await expect(words.getByRole("link").first()).toBeInViewport();
});

test("once the mushaf is open its words are the only ones", async ({ page }) => {
  await reader(page);
  await page.goto("/surah/1");
  await expect(page.getByRole("heading", { level: 1, name: "المصحف · الصفحة ١" })).toBeVisible();
  // Left beside it they would tell a screen reader of this surah on every later page, and the ayahs hidden while
  // memorizing.
  await expect(page.locator(".reader-words")).toBeHidden();
  await expect(page.getByRole("heading", { level: 1 })).toHaveCount(1);
});

test("the page about the app answers the questions it describes to search engines", async ({
  page,
}) => {
  await page.goto("/about");
  await expect(page.getByRole("heading", { level: 1 })).toHaveCount(1);
  await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", /\/about$/);

  const { "@graph": described } = JSON.parse(
    (await page.locator('script[type="application/ld+json"]').textContent()) ?? "{}",
  );
  const faq = described.find((thing: { "@type": unknown }) => thing["@type"] === "FAQPage");
  expect(faq.mainEntity.length).toBeGreaterThan(5);
  for (const { name, acceptedAnswer } of faq.mainEntity) {
    await expect(page.getByRole("heading", { level: 3, name, exact: true })).toBeVisible();
    await expect(page.getByText(acceptedAnswer.text, { exact: true })).toBeVisible();
  }
});

test("every address of the sitemap is there", async ({ request, baseURL }) => {
  const sitemap = await (await request.get("/sitemap.xml")).text();
  const paths = [...sitemap.matchAll(/<loc>([^<]+)<\/loc>/g)].map(
    ([, url]) => new URL(url ?? "", baseURL).pathname,
  );
  expect(paths).toEqual(expect.arrayContaining(["/", "/about", "/surah", "/surah/114"]));
  const others = paths.filter((path) => !/^\/surah\/\d+$/.test(path));
  for (const path of [...others, "/llms.txt"])
    expect((await request.get(path)).status(), path).toBe(200);
});
