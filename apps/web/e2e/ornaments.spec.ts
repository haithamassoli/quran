import { expect, test } from "@playwright/test";
import { reader } from "./reader";

test("the frames are green until the reader chooses others, which stay across visits", async ({
  page,
}) => {
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await reader(page);
  await page.goto("/");
  const root = page.locator("html");
  // The picture an ayah's number is drawn in.
  const frame = () =>
    page
      .locator("[data-page='1'] .verse")
      .first()
      .evaluate((marker) => getComputedStyle(marker).backgroundImage);
  const choose = (name: string) => page.getByRole("radio", { name }).check({ force: true });
  await expect.poll(frame).toContain("/frames/green/ayah.webp");

  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  await expect(page.getByRole("radio", { name: "السمة الخضراء" })).toBeChecked();
  await choose("السمة الأصلية");
  await expect.poll(frame).toContain("/ornaments/verse_marker.png");

  await page.reload();
  await expect(root).toHaveAttribute("data-ornaments", "classic");
  await expect.poll(frame).toContain("/ornaments/verse_marker.png");

  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  for (const [name, style] of [
    ["السمة الزرقاء", "blue"],
    ["السمة البنفسجية", "purple"],
    ["السمة الزهرية", "pink"],
    ["السمة الحمراء", "red"],
  ] as const) {
    await choose(name);
    await expect.poll(frame).toContain(`/frames/${style}/ayah.webp`);
  }
  await choose("السمة الخضراء");
  await expect(root).not.toHaveAttribute("data-ornaments");
  await expect.poll(frame).toContain("/frames/green/ayah.webp");
});

test("a colour theme reaches the whole site, before the first paint and in every mode", async ({
  page,
}) => {
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("theme", "light");
    if (!localStorage.getItem("reader-ornaments")) localStorage.setItem("reader-ornaments", "blue");
  });
  await reader(page);
  // Without the site's code nothing but the script in the document can name the theme.
  await page.route("**/_next/**/*.js*", (route) => route.abort());
  await page.goto("/");
  const root = page.locator("html");
  await expect(root).toHaveAttribute("data-ornaments", "blue");
  const paper = () => page.evaluate(() => getComputedStyle(document.body).backgroundColor);
  await expect.poll(paper).toBe("rgb(246, 250, 254)");

  await page.unroute("**/_next/**/*.js*");
  await page.goto("/");
  await expect(page.locator('meta[name="theme-color"]').first()).toHaveAttribute(
    "content",
    "#f6fafe",
  );
  // The text mushaf has no frames, but wears the colours: its display sheet offers them too.
  await page.getByRole("button", { name: "القراءة والعرض: وضع القراءة", exact: true }).click();
  await page.getByRole("button", { name: "المصحف النصي", exact: true }).click();
  await page.getByRole("button", { name: "القراءة والعرض: المصحف النصي", exact: true }).click();
  await page.getByRole("radio", { name: "السمة الحمراء" }).check({ force: true });
  await expect.poll(paper).toBe("rgb(255, 249, 246)");
  await page.goto("/a-page-that-does-not-exist");
  await expect(root).toHaveAttribute("data-ornaments", "red");
  await expect.poll(paper).toBe("rgb(255, 249, 246)");
  // The browser's own bar too, on a page without the reader.
  await expect(page.locator('meta[name="theme-color"]').first()).toHaveAttribute(
    "content",
    "#fff9f6",
  );
});

test("the page of a colour theme can be cream, which only such a theme offers", async ({
  page,
}) => {
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("theme", "light");
    if (!localStorage.getItem("reader-ornaments")) localStorage.setItem("reader-ornaments", "blue");
  });
  await reader(page);
  await page.goto("/");
  const paper = () =>
    page.locator(".reader").evaluate((element) => getComputedStyle(element).backgroundColor);
  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  const cream = page.getByRole("switch", { name: /^خلفية كريمية/ });
  const white = page.getByRole("switch", { name: /^خلفية بيضاء/ });

  await white.click();
  await expect.poll(paper).toBe("rgb(255, 255, 255)");
  await cream.click();
  await expect.poll(paper).toBe("rgb(255, 249, 242)");
  await expect(white).not.toBeChecked();
  await page.reload();
  await expect.poll(paper).toBe("rgb(255, 249, 242)");

  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  await page.getByRole("radio", { name: "السمة الخضراء" }).check({ force: true });
  await expect(white).toBeVisible();
  await expect(cream).toHaveCount(0);
});

test("the offline download keeps the frames of every theme", async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await reader(page);
  await page.route(/\/api\/mushaf\/(lookup|fonts\/.+)$/, (route) => route.fulfill({ body: "" }));
  // The frames come before the pages, whose 150 MB this test does without: the download stops at the first one.
  await page.route("**/api/mushaf/print/*", (route) => route.abort());
  await page.goto("/");
  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  await page.getByRole("button", { name: "القراءة والصفحات", exact: true }).click();
  await page.getByRole("button", { name: "تنزيل المصحف للقراءة دون اتصال" }).click();
  await expect(page.getByText("تعذّر التنزيل")).toBeVisible();
  const kept = await page.evaluate(async () => {
    const cache = await caches.open("aywabayan-reader-v1");
    return (await cache.keys()).map((request) => new URL(request.url).pathname);
  });
  for (const style of ["green", "blue", "purple", "pink", "red"])
    for (const frame of ["surah", "ayah", "page"])
      for (const light of ["", "_night"])
        expect(kept).toContain(`/api/mushaf/frames/${style}/${frame}${light}.webp`);
});
