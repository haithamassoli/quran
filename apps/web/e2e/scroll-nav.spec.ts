import { expect, type Page, test } from "@playwright/test";

// The automatic scroll, Settings' list and detail, the index rail and the saved marks, on synthetic pages so that
// they run in CI without a data pack (the same stubs as reader.spec.ts).
async function reader(page: Page) {
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await page.route("**/api/mushaf/**", async (route) => {
    const url = new URL(route.request().url());
    const [, , , name, id] = url.pathname.split("/");
    if (name === "catalog")
      return route.fulfill({
        json: {
          surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count: 1, title: 0, place: 0 }],
          juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
          quarters: [],
          books: [{ book: 1, name: "كتاب", author: "مؤلف" }],
        },
      });
    if (name === "page") {
      const number = Number(id);
      return route.fulfill({
        json: {
          page: number,
          surahs: [1],
          juz: 1,
          ayahs: [{ surah: 1, ayah: 1, key: 1001, page: number, text: "نص تجريبي", section: 1 }],
          lines: Array.from({ length: 15 }, (_, i) => ({
            line: i + 1,
            type: 3,
            empty: Number(i !== 7),
          })),
          words: [],
          rects: [],
          markers: [{ key: 1001, line: 8, x: 0.3, y: 0.5 }],
          headers: [],
        },
      });
    }
    if (name === "lines" || name === "ornaments")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><circle cx="10" cy="10" r="2"/></svg>',
      });
    if (name === "fonts") return route.abort();
    return route.fulfill({ status: 404 });
  });
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
// The scroller of the vertical pages: 604 slots, each as high as the window.
const scrolled = (page: Page) =>
  page.evaluate(() => {
    const scroller = [...document.querySelectorAll<HTMLElement>(".reader div")].find(
      (el) => el.scrollHeight > el.clientHeight * 100,
    );
    return scroller?.scrollTop ?? -1;
  });

test("the automatic scroll moves by itself until the reader takes the page back", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1024, height: 768 });
  await page.addInitScript(() => localStorage.setItem("reader-autoSpeed", "3"));
  // The scroll moves on animation frames: a fake clock lets the test run the frames that follow the pause.
  await page.clock.install();
  await reader(page);
  await page.goto("/#page-10");
  await button(page, "التمرير التلقائي").click();
  await expect(button(page, "إيقاف التمرير التلقائي")).toBeVisible();
  await expect(button(page, "أسرع")).toBeDisabled();
  const start = await scrolled(page);
  // Three pages a minute: about 38 px a second on a 768 px page.
  await expect.poll(() => scrolled(page)).toBeGreaterThan(start + 10);
  await page.mouse.move(512, 300);
  await page.mouse.wheel(0, 40);
  await expect(button(page, "متابعة التمرير التلقائي")).toBeVisible();
  const paused = await scrolled(page);
  // Every frame of the next 600 ms runs, about 23 px of scroll had it gone on.
  await page.clock.runFor(600);
  expect(await scrolled(page)).toBe(paused);
  await button(page, "إنهاء التمرير التلقائي").click();
  await expect(button(page, "التمرير التلقائي")).toBeVisible();
});

test("settings on a wide window list the sections and show the chosen one's rows", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "الإعدادات").click();
  const sections = page.getByRole("navigation", { name: "أقسام الإعدادات" });
  await expect(sections.getByRole("button", { name: "الواجهة" })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  await expect(page.getByRole("switch", { name: "التمرير العمودي" })).toBeVisible();
  await sections.getByRole("button", { name: "الحفظ" }).click();
  await expect(page.getByRole("heading", { name: "الحفظ" })).toBeVisible();
  await expect(page.getByRole("switch", { name: "التمرير العمودي" })).toHaveCount(0);
  await sections.getByRole("button", { name: "عن التطبيق" }).click();
  await expect(page.getByText("آي وبيان لقراءة القرآن الكريم")).toBeVisible();

  // A phone keeps one list, every group under its category.
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(sections).toHaveCount(0);
  await expect(page.getByRole("switch", { name: "التفصيل الموضوعي" })).toBeVisible();
});

test("the index tabs stand as a rail beside a wide page and at the top on a phone", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "الفهرس").click();
  const tabs = page.getByRole("navigation", { name: "أقسام الفهرس" });
  // Measure the drawer where it settles, not while it still slides in.
  await page
    .getByRole("dialog", { name: "الفهرس" })
    .evaluate((sheet) =>
      Promise.all(sheet.getAnimations({ subtree: true }).map((animation) => animation.finished)),
    );
  const rail = await tabs.boundingBox();
  const drawer = await page.getByRole("dialog", { name: "الفهرس" }).boundingBox();
  // The rail is at the drawer's right edge, and the drawer leaves the left half to the page.
  expect(rail && drawer && Math.abs(rail.x + rail.width - (drawer.x + drawer.width))).toBeLessThan(
    2,
  );
  expect(drawer?.x).toBeGreaterThanOrEqual(1280 / 2 - 1);
  await tabs.getByRole("button", { name: "المفضلة" }).click();
  await expect(tabs.getByRole("button", { name: "المفضلة" })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  await expect(page.getByText("اضغط على رقم آية لإضافتها إلى المفضلة.")).toBeVisible();
  // A click on the page beside the drawer closes it.
  await page.mouse.click(100, 400);
  await expect(page.getByRole("dialog")).toHaveCount(0);

  await page.setViewportSize({ width: 390, height: 844 });
  await button(page, "الفهرس").click();
  const top = await tabs.boundingBox();
  const surahs = await page.getByRole("button", { name: "الأرباع" }).boundingBox();
  expect(top && surahs && top.y + top.height).toBeLessThanOrEqual(surahs?.y ?? 0);
  await expect(tabs.getByRole("button", { name: "المفضلة" })).toHaveAttribute(
    "aria-pressed",
    "false",
  );
});

test("a favorite shows a star in its medallion and a note wins over it", async ({ page }) => {
  await page.addInitScript(() => {
    if (sessionStorage.getItem("seeded")) return;
    sessionStorage.setItem("seeded", "1");
    localStorage.setItem("aywabayan.saved", JSON.stringify([{ page: 1, key: 1001, at: 1 }]));
  });
  await reader(page);
  await page.goto("/#page-1");
  const medallion = page.locator("[data-page='1'] [data-ayah='1001']");
  await expect(medallion.locator("svg.lucide-star")).toHaveCount(1);
  await medallion.click();
  await button(page, "إضافة ملاحظة").click();
  await page.locator("textarea").fill("ملاحظة");
  await button(page, "حفظ").click();
  await page.keyboard.press("Escape");
  await expect(medallion.locator("svg.lucide-star")).toHaveCount(0);
  await expect(medallion.locator("svg")).toHaveCount(1);
});
