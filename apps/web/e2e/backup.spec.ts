import { expect, test } from "@playwright/test";
import { reader } from "./reader";

test("a downloaded file restores a bookmark and note on a clean reader and can be undone once", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  const button = (name: string) => page.getByRole("button", { name, exact: true });
  async function settings() {
    await button("الإعدادات").click();
    await button("النسخ الاحتياطي والنقل").click();
  }
  await page.goto("/");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await page.getByRole("button", { name: /^ضع الفاصل الأحمر هنا/ }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page.locator("[data-page='1'] [data-ayah]").click();
  await button("إضافة ملاحظة").click();
  await page.locator("textarea").fill("ملاحظة من جهاز آخر");
  await button("حفظ").click();
  await expect(button("تعديل الملاحظة")).toBeVisible();
  await page.keyboard.press("Escape");
  await settings();
  await button("تصدير بياناتي").click();
  const downloading = page.waitForEvent("download");
  await button("تصدير").click();
  const download = await downloading;
  expect(download.suggestedFilename()).toMatch(/^aywabayan-backup-\d{4}-\d{2}-\d{2}\.json$/);
  await page.evaluate(() => {
    localStorage.clear();
    // «ما الجديد» would cover the page.
    localStorage.setItem("reader-news", "1");
    // What an import may be there to repair.
    localStorage.setItem("aywabayan.bookmarks", "[{broken");
  });
  await page.reload();
  await settings();
  const selecting = page.waitForEvent("filechooser");
  await button("استيراد نسخة احتياطية").click();
  await (await selecting).setFiles(await download.path());
  await expect(page.getByText("العلامات المرجعية: ٤")).toBeVisible();
  await expect(page.getByText("الملاحظات: ١")).toBeVisible();
  await button("استيراد").click();
  await expect(page.getByText("استُوردت بياناتك.")).toBeVisible();
  expect(
    await page.evaluate(
      () => JSON.parse(localStorage.getItem("aywabayan.bookmarks") ?? "[]")[0]?.placed?.key,
    ),
  ).toBe(1001);
  expect(await page.evaluate(() => localStorage.getItem("aywabayan.bookmarks.unreadable"))).toBe(
    "[{broken",
  );
  await button("الفهرس").click();
  await button("الملاحظات").click();
  await expect(page.getByText("ملاحظة من جهاز آخر")).toBeVisible();
  await page.keyboard.press("Escape");
  await settings();
  await button("التراجع عن الاستيراد").click();
  await button("تراجع").click();
  await expect(page.getByText("أُعيدت بياناتك كما كانت قبل الاستيراد.")).toBeVisible();
  await page.locator("[data-page='1'] [data-ayah]").click();
  await expect(page.getByRole("button", { name: /^ضع الفاصل الأحمر هنا/ })).toBeVisible();
  await expect(button("إضافة ملاحظة")).toBeVisible();
  await page.keyboard.press("Escape");
  await settings();
  await expect(button("تصدير بياناتي")).toBeVisible();
  await expect(button("التراجع عن الاستيراد")).toHaveCount(0);
});

test("an open tab can save again after the importing tab closed half way", async ({
  page,
  context,
}) => {
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await page.goto("/");
  await expect(page.locator("[data-page='1'] [data-ayah]")).toBeVisible();
  const importing = await context.newPage();
  await reader(importing);
  await importing.goto("/");
  // What a tab leaves when it is closed while an import writes: the mark, and no lock held any more.
  const reloaded = page.waitForEvent("load");
  await importing.evaluate(() => localStorage.setItem("aywabayan.revision", "pending:closed"));
  await importing.close();
  await reloaded;
  expect(await page.evaluate(() => localStorage.getItem("aywabayan.revision"))).toBe("closed");
});
