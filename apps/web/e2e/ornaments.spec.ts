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
  const choose = (name: string) =>
    page.getByRole("radio", { name, exact: true }).check({ force: true });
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
    ["السمة الزرقاء الذهبية", "lapis"],
    ["السمة البنفسجية", "purple"],
    ["السمة الزهرية", "pink"],
    ["السمة الحمراء", "red"],
    ["السمة السوداء الذهبية", "onyx"],
    ["السمة الفيروزية", "turquoise"],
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
  // The stylesheets come last, as on a slow line: after the browser has read the page as far as it can without them, and
  // the reader's script in it has asked for the catalog. There must be no <body> by then. With one, the first frame can
  // be drawn once they are in and before next-themes' script, the first thing in <body>, has named the dark theme.
  const read = page.waitForRequest("**/api/mushaf/catalog");
  const body: boolean[] = [];
  await page.route("**/_next/**/*.css*", async (route) => {
    await read;
    body.push(await page.evaluate(() => document.body !== null));
    await route.continue();
  });
  await page.goto("/");
  expect([...new Set(body)]).toEqual([false]);
  await page.unroute("**/_next/**/*.css*");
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
  await page.getByRole("button", { name: "الوضع: المصحف", exact: true }).click();
  await page.getByRole("menuitem", { name: "المصحف النصي" }).click();
  await page.getByRole("button", { name: "العرض", exact: true }).click();
  // Forced past the frame that covers it, the press does not wait for the sheet to slide in from the edge either.
  await page
    .getByRole("dialog")
    .evaluate((sheet) => Promise.all(sheet.getAnimations().map((slide) => slide.finished)));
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

test("a chosen background colours the settings with the page, and the site from its first paint", async ({
  page,
}) => {
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    if (!localStorage.getItem("theme")) localStorage.setItem("theme", "light");
    if (!localStorage.getItem("reader-ornaments")) localStorage.setItem("reader-ornaments", "blue");
  });
  await reader(page);
  await page.goto("/");
  const root = page.locator("html");
  const settings = page.getByRole("button", { name: "الإعدادات", exact: true });
  const paper = () => page.evaluate(() => getComputedStyle(document.body).backgroundColor);
  const sheet = () =>
    page
      .locator(".reader-sheet[open]")
      .evaluate((element) => getComputedStyle(element).backgroundColor);
  await settings.click();
  const cream = page.getByRole("switch", { name: /^خلفية كريمية/ });
  const white = page.getByRole("switch", { name: /^خلفية بيضاء/ });

  await white.click();
  await expect.poll(paper).toBe("rgb(255, 255, 255)");
  await expect.poll(sheet).toBe("rgb(242, 245, 248)");
  await cream.click();
  await expect.poll(paper).toBe("rgb(255, 249, 242)");
  await expect.poll(sheet).toBe("rgb(245, 239, 233)");
  await expect(white).not.toBeChecked();
  // The black one waits for the dark theme, beside the cream one of the light.
  await page.getByRole("switch", { name: /^خلفية سوداء/ }).click();
  await expect.poll(paper).toBe("rgb(255, 249, 242)");
  await page.getByRole("radio", { name: "السمة الخضراء" }).check({ force: true });
  await expect(white).toBeVisible();
  await expect(cream).toHaveCount(0);
  // This one colours the site too, but its page is cream as it is.
  await page.getByRole("radio", { name: "السمة الزرقاء الذهبية" }).check({ force: true });
  await expect(root).toHaveAttribute("data-ornaments", "lapis");
  await expect(cream).toHaveCount(0);

  await page.evaluate(() => localStorage.setItem("theme", "dark"));
  // Without the site's code nothing but the script in the document can name the background.
  await page.route("**/_next/**/*.js*", (route) => route.abort());
  await page.goto("/");
  await expect(root).toHaveAttribute("data-background", "cream black");
  await expect.poll(paper).toBe("rgb(1, 1, 1)");
  await page.unroute("**/_next/**/*.js*");
  await page.goto("/");
  await expect(page.locator('meta[name="theme-color"]').last()).toHaveAttribute(
    "content",
    "#010101",
  );
  await settings.click();
  await expect.poll(sheet).toBe("rgb(1, 1, 1)");
});
