import { expect, type Page, test } from "@playwright/test";
import { listSurahs } from "../src/lib/quran";
import { reader } from "./reader";

// «حفظي» works from the real shape of the mushaf (@aywabayan/core); only the pages and the texts are synthetic.
const lookup = listSurahs().flatMap(({ number: surah, ayahCount }) =>
  Array.from({ length: ayahCount }, (_, i) => ({
    key: surah * 1000 + i + 1,
    surah,
    ayah: i + 1,
    page: 1,
    text: `بداية الآية ثم بقية نصها رقم ${surah * 1000 + i + 1}`,
  })),
);

const hub = (page: Page) => page.getByRole("dialog");
const press = (page: Page, name: string | RegExp) =>
  hub(page)
    .getByRole("button", { name, exact: typeof name === "string" })
    .click();

async function openHub(page: Page) {
  await page.goto("/");
  await page.getByRole("button", { name: "حفظي", exact: true }).click();
}

/** A reader who memorized the first page, and has no new lesson. */
async function begin(page: Page) {
  await reader(page);
  await page.route("**/api/mushaf/lookup", (route) => route.fulfill({ json: lookup }));
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await openHub(page);
  await press(page, /حفظت ونسيت/);
  await hub(page).getByText("صفحات", { exact: true }).click();
  await press(page, "الصفحة ١");
  await press(page, /^التالي/);
  await press(page, "ابدأ");
}

test("a portion recited page by page is graded, corrected and kept", async ({ page }) => {
  await begin(page);
  await press(page, "ابدأ الورد");
  // The words of the page are hidden until the reader asks for them.
  await expect(page.locator(".practice-stage [data-word]")).toHaveCount(1);
  await expect(page.locator(".ink")).toHaveCount(0);
  await page.getByRole("button", { name: "أظهر الصفحة" }).click();
  await expect(page.locator(".ink")).toHaveCount(1);
  await page.getByRole("button", { name: "تعثّرت كثيرًا" }).click();
  await expect(page.getByRole("heading", { name: "أتممت ورد اليوم" })).toBeVisible();
  // A second thought replaces the first grade.
  await page.getByRole("button", { name: "عدّل السابق" }).click();
  await expect(page.getByRole("button", { name: "تعثّرت كثيرًا" })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  await page.getByRole("button", { name: "بلا خطأ" }).click();
  await page.getByRole("button", { name: "العودة إلى حفظي" }).click();
  await expect(hub(page).getByText("أتممت ورد اليوم")).toBeVisible();

  await openHub(page);
  await expect(hub(page).getByText("أتممت ورد اليوم")).toBeVisible();
  await hub(page).getByText("تقدّمي", { exact: true }).click();
  await press(page, /^الجزء ١،/);
  await expect(hub(page).getByRole("radio", { name: "الصفحة ١، متين" })).toBeChecked();
  // From the map a page is recited with the microphone, which waits for a tap of its own.
  await press(page, "سمّعها");
  await expect(hub(page).getByRole("button", { name: "بدء التسميع" })).toBeVisible();
});

test("a question keeps its answer until it is asked for, and the test is kept", async ({
  page,
}) => {
  await begin(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, /فحص دقيقتين/);
  for (const at of ["١", "٢", "٣"]) {
    await expect(hub(page).getByText(`السؤال ${at} من ٣`)).toBeVisible();
    const texts = hub(page).locator(".hifz-paper");
    await expect(texts).toHaveCount(1);
    await press(page, "أظهر الجواب");
    await expect(texts).toHaveCount(2);
    await press(page, at === "٢" ? "لم أستحضره" : "بلا خطأ");
  }
  await expect(hub(page).getByText("أصبت ٢ من ٣")).toBeVisible();

  await openHub(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, /فحص دقيقتين.*٣ أسئلة/);
  await expect(hub(page).getByText("ما فاتك")).toBeVisible();
});
