import { expect, type Page, test } from "@playwright/test";
import { lines, mushaf, pageOf } from "./reader";
import { silence } from "./silent-clip";

// The selected recitations in the listening screen, over a synthetic mushaf of three pages and silent files: no data
// pack and no network. The marks are those of the real catalog (shared/core listening/Excerpts.kt).

const surahs = Array.from({ length: 114 }, (_, i) => ({
  surah: i + 1,
  name:
    ({ 1: "الفاتحة", 19: "مريم", 66: "التحريم" } as Record<number, string>)[i + 1] ?? `س${i + 1}`,
  page: i + 1,
  end: i + 1,
  count: ({ 1: 7, 19: 98, 66: 12 } as Record<number, number>)[i + 1] ?? 5,
  title: 0,
  place: 0,
}));

async function stub(page: Page) {
  await mushaf(page, {
    catalog: () => ({
      surahs,
      juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
      quarters: [],
      books: [],
    }),
    page: (id) => {
      const surah = Math.min(114, Number(id));
      const ayahs = Array.from({ length: surahs[surah - 1]?.count ?? 0 }, (_, i) => ({
        surah,
        ayah: i + 1,
        key: surah * 1000 + i + 1,
        page: Number(id),
        text: `آية ${surah}`,
        section: 1,
      }));
      return pageOf(id, { surahs: [surah], ayahs, lines: lines(), words: [], markers: [] });
    },
  });
  await page.route("https://everyayah.com/**", (route) => route.fulfill(silence(80_000)));
  // Without CORS, as the host answers: a file that anything but an audio element asked for would fail.
  const asked: string[] = [];
  await page.route("https://download.tvquran.com/**", (route) => {
    asked.push(route.request().resourceType());
    return route.fulfill({ ...silence(8000 * 600), headers: {} });
  });
  return asked;
}

const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

test("one search finds a selected recitation, which plays, gives way to the next and leads back to the reader's own voice", async ({
  page,
}) => {
  const asked = await stub(page);
  await page.addInitScript(() => localStorage.setItem("listening-ayah-1", "3"));
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/surah/1?mode=listening");
  await expect(page.getByRole("heading", { name: "سورة الفاتحة" })).toBeVisible();
  await button(page, "الآية التالية").click();
  await expect(page.getByRole("slider", { name: "انتقل إلى آية" })).toHaveAttribute(
    "aria-valuetext",
    "الآية ٢ من ٧",
  );
  const saved = () =>
    page.evaluate(() =>
      Object.entries(localStorage)
        .filter(([key]) => /^listening-(ayah|surah|reader)/.test(key))
        .sort(),
    );
  const before = await saved();

  await page.getByRole("button", { name: /^القارئ محمود/ }).click();
  const sheet = page.getByRole("dialog", { name: "القارئ والسرعة" });
  const search = sheet.getByRole("textbox", { name: "ابحث عن قارئ أو سورة" });
  // A reciter and his recitations are found together, each kind under its heading.
  await search.fill("إسلام");
  await expect(sheet.getByRole("heading", { name: "القرّاء ١" })).toBeVisible();
  await expect(sheet.getByRole("heading", { name: "تلاوات مختارة ١" })).toBeVisible();
  await expect(sheet.getByText("٨٠ سورة")).toBeVisible();
  // One kind that has nothing offers the search of both.
  await search.fill("مريم السالمي");
  await sheet.getByRole("radio", { name: "القرّاء" }).click();
  await sheet.getByRole("button", { name: "ابحث في الكل" }).click();
  await sheet.getByRole("button", { name: /منصور السالمي.*مريم ١٦–٣٦ · ٦ دقائق/ }).click();
  await sheet.getByRole("button", { name: "إغلاق" }).click();

  await expect(page.getByRole("heading", { name: "سورة مريم" })).toBeVisible();
  await expect(page.getByText("تلاوة مختارة · الآيات ١٦–٣٦")).toBeVisible();
  await expect(button(page, "القارئ منصور السالمي، السرعة ١×")).toBeVisible();
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  await expect(button(page, "عشوائي")).toHaveCount(0);
  await expect(button(page, "التنزيلات")).toHaveCount(0);
  await expect
    .poll(() => page.evaluate(() => navigator.mediaSession?.metadata?.artist))
    .toBe("منصور السالمي");
  const slider = page.getByRole("slider", { name: "انتقل إلى آية" });
  await expect(slider).toHaveAttribute("aria-valuetext", "الآية ١٦، حتى الآية ٣٦");
  await button(page, "الآية التالية").click();
  await expect(slider).toHaveAttribute("aria-valuetext", "الآية ١٧، حتى الآية ٣٦");

  // The card beside it is the next one of the list.
  const strip = page.getByRole("radiogroup", { name: "مرّر واضغط على تلاوة مختارة للاستماع" });
  await expect(strip.getByRole("radio", { checked: true })).toHaveText(/مريم ١٦–٣٦/);
  await page.keyboard.press("Tab");
  await strip.getByRole("radio", { checked: true }).focus();
  await page.keyboard.press("ArrowLeft");
  await expect(page.getByRole("heading", { name: "سورة مريم" })).toBeVisible();
  await page.keyboard.press("Enter");
  await expect(page.getByRole("heading", { name: "سورة التحريم" })).toBeVisible();
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  expect(new Set(asked)).toEqual(new Set(["media"]));
  expect(await saved()).toEqual(before);

  await page.getByRole("button", { name: /^القارئ سلمان العتيبي/ }).click();
  await sheet.locator("label").filter({ hasText: "محمود خليل الحصري" }).first().click();
  await sheet.getByRole("button", { name: "إغلاق" }).click();
  await expect(page.getByRole("heading", { name: "سورة الفاتحة" })).toBeVisible();
  await expect(slider).toHaveAttribute("aria-valuetext", "الآية ٢ من ٧");
  await expect(page.getByRole("radiogroup", { name: "مرّر واضغط على سورة للاستماع" })).toBeVisible();
});
