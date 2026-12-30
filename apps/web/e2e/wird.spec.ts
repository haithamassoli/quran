import { expect, type Page, test } from "@playwright/test";
import { reader } from "./reader";

const sheet = (page: Page) => page.getByRole("dialog");
const press = (page: Page, name: string | RegExp) =>
  sheet(page)
    .getByRole("button", { name, exact: typeof name === "string" })
    .click();

test("a reading wird begun in one tap, read away from the app, is done and shows in the progress", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await page.goto("/");
  await page.getByRole("button", { name: "وردي", exact: true }).click();
  await press(page, /^ربع ساعة/);
  await press(page, "ابدأ");
  await expect(sheet(page).getByText("أتممت وردك")).toHaveCount(0);

  // A quarter of an hour read from a paper mushaf.
  await press(page, "من مصحفي");
  await press(page, "+٥");
  await press(page, "أضف");
  await expect(sheet(page).getByRole("heading", { name: "أتممت وردك اليوم" })).toBeVisible();

  await sheet(page).getByText("تقدّمي", { exact: true }).click();
  await expect(sheet(page).getByRole("button", { name: /، تم$/ })).toHaveCount(1);

  // The reader's bar says so too, and still does after a reload.
  await page.reload();
  await expect(page.getByRole("button", { name: "وردي: أتممته اليوم" })).toBeVisible();
});

test("a surah and a khatma of one juz are begun, the surah marked as read and the mark taken back", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await page.goto("/");
  await page.getByRole("button", { name: "وردي", exact: true }).click();
  await press(page, /^سورة الملك/);
  await press(page, "ابدأ");
  await press(page, /^سورة الملك/);
  await press(page, "قرأتها");
  await expect(sheet(page).getByText("أتممت وردك")).toBeVisible();
  await press(page, "تراجع");
  await expect(sheet(page).getByText("أتممت وردك")).toHaveCount(0);
  await press(page, "رجوع");

  await press(page, "أضف وردًا");
  await press(page, /^ختمة في شهر/);
  await press(page, "تخصيص");
  await sheet(page).getByText("أجزاء", { exact: true }).click();
  await expect(sheet(page).getByLabel("أنا في صفحة")).toHaveValue("582");
  await press(page, "حفظ");
  // Both are to be read, each in a row of its own.
  await expect(sheet(page).getByRole("heading", { name: "بقي وردان" })).toBeVisible();
  await expect(sheet(page).getByRole("button", { name: /^الختمة/ })).toContainText("ص ٥٨٢");

  // The whole mushaf instead of the juz: its place is lost only once the reader says so.
  await press(page, "من مصحفي");
  await press(page, "أضف");
  await press(page, "تعديل الأوراد");
  await press(page, /^الختمة/);
  await sheet(page).getByText("المصحف كله", { exact: true }).click();
  await press(page, "حفظ");
  await expect(sheet(page).getByText("يُنسى موضعك في ختمتك الحالية.")).toBeVisible();
  await press(page, "إلغاء");
  await press(page, "رجوع");
  await expect(sheet(page).getByRole("button", { name: /^الختمة/ })).toContainText("٥ من");
});

test("the only wird, given up while the progress was open, leaves the way to begin another", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await page.goto("/");
  await page.getByRole("button", { name: "وردي", exact: true }).click();
  await press(page, /^سورة الملك/);
  await press(page, "ابدأ");
  await sheet(page).getByText("تقدّمي", { exact: true }).click();
  await press(page, "تعديل الأوراد");
  await press(page, /^سورة الملك/);
  await press(page, "أوقف هذا الورد");
  await press(page, "أوقفه");
  await expect(sheet(page).getByText("ابدأ وردك")).toBeVisible();
});

test("a surah of another day is named today, and its day is looked at from there, however the phone is held", async ({
  page,
}) => {
  await reader(page);
  // A Wednesday.
  await page.clock.setFixedTime(new Date(2026, 11, 30, 12));
  await page.goto("/page/50?open=wird");
  for (const name of [/^سورة الكهف/, /^سورة الملك/, /^صفحتان بعد كل صلاة/, /^ورد مفتوح/]) {
    await press(page, name);
    await press(page, "ابدأ");
    await press(page, "أضف وردًا");
  }
  await press(page, "رجوع");
  await sheet(page).getByText("الصلوات", { exact: true }).click();
  // «الملك» at night, and the khatma after each prayer.
  await expect(sheet(page).getByRole("listitem").filter({ hasText: "بعد العشاء" })).toContainText(
    "سورة الملك",
  );
  // Without an amount, the reading has no part after a prayer, and is not left out.
  await expect(sheet(page).getByRole("button", { name: /^القراءة/ })).toBeVisible();
  await press(page, /^سورة الكهف.*بعد يومين/);
  const friday = sheet(page).getByRole("button", { name: /^الجمعة، ١ يناير/ });
  await expect(friday).toHaveAttribute("aria-pressed", "true");
  await page.setViewportSize({ width: 780, height: 360 });
  await expect(friday).toHaveAttribute("aria-pressed", "true");
  await press(page, "العودة إلى اليوم");
  // What was chosen for today is kept, after a reload too.
  await page.goto("/page/50?open=wird");
  await expect(sheet(page).getByRole("radio", { name: "الصلوات" })).toBeChecked();

  await sheet(page).getByText("تقدّمي", { exact: true }).click();
  const row = sheet(page).getByRole("row", { name: /^سورة الكهف/ });
  // Begun on the Wednesday, it rests until the Friday.
  const rest = Array(2).fill("يوم راحة");
  await expect(row.getByRole("cell")).toHaveText([...Array(4).fill("لا ورد"), ...rest, "قادم"]);
  await expect(row).toBeInViewport({ ratio: 1 });
});

test("on a phone on its side the day, its button and the week are seen without scrolling", async ({
  page,
}) => {
  await page.setViewportSize({ width: 780, height: 330 });
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await page.goto("/");
  await page.getByRole("button", { name: "الأدوات", exact: true }).click();
  await page.getByRole("button", { name: /^وردي/ }).click();
  await press(page, /^صفحتان كل يوم/);
  await expect(sheet(page).getByRole("button", { name: "ابدأ", exact: true })).toBeInViewport({
    ratio: 1,
  });
  await press(page, "ابدأ");
  await expect(sheet(page).getByRole("list", { name: "أيام الأسبوع" })).toBeInViewport({
    ratio: 1,
  });
  await expect(sheet(page).getByRole("button", { name: "اقرأ القراءة" })).toBeInViewport({
    ratio: 1,
  });
  await sheet(page).getByText("تقدّمي", { exact: true }).click();
  await expect(sheet(page).locator(".wird-bars")).toBeInViewport({ ratio: 1 });

  // A form begun on its side goes on upright, and back.
  await press(page, "تعديل الأوراد");
  await press(page, /^القراءة/);
  await press(page, "صفحات: ٣");
  const save = sheet(page).getByRole("button", { name: "حفظ", exact: true });
  for (const [width, height] of [
    [390, 780],
    [780, 330],
  ] as const) {
    await page.setViewportSize({ width, height });
    await expect(sheet(page).getByText("٣", { exact: true })).toBeVisible();
    await expect(save).toBeInViewport({ ratio: 1 });
  }
});

test("a new khatma begins at the page being read when the reader chooses it", async ({ page }) => {
  await reader(page);
  await page.goto("/page/50?open=wird");
  await press(page, /^ختمة في شهر/);
  await expect(sheet(page).getByRole("radio", { name: /^الصفحة ١/ })).toBeChecked();
  await sheet(page).getByText("حيث تقرأ الآن").click();
  // The page that adjusts it opens on the same choice, and going back keeps it.
  await press(page, "تخصيص");
  await expect(sheet(page).getByLabel("أنا في صفحة")).toHaveValue("50");
  await press(page, "رجوع");
  await expect(sheet(page).getByRole("radio", { name: /^الصفحة ٥٠/ })).toBeChecked();
  await press(page, "ابدأ");
  await expect
    .poll(() =>
      page.evaluate(() => JSON.parse(localStorage.getItem("aywabayan.wird") ?? "{}").khatma?.read),
    )
    .toBe("1-49");
});

test("moving a late khatma keeps the pages already read and the new date after reopening", async ({
  page,
}) => {
  await reader(page);
  await page.clock.setFixedTime(new Date(2026, 0, 1, 12));
  await page.goto("/page/50?open=wird");
  await press(page, /^ختمة في شهر/);
  await sheet(page).getByText("حيث تقرأ الآن").click();
  await press(page, "ابدأ");
  const khatma = () =>
    page.evaluate(() => JSON.parse(localStorage.getItem("aywabayan.wird") ?? "{}").khatma);
  const before = await khatma();
  await page.clock.setFixedTime(new Date(2026, 0, 20, 12));
  await page.goto("/page/50?open=wird");
  const adjust = sheet(page).getByRole("button", { name: "عدّل الخطة" });
  await adjust.click();
  const dialog = page.getByRole("dialog", { name: "كيف تدرك ختمتك؟" });
  await dialog.getByRole("radio", { name: /أخّر الموعد/ }).check();
  await page.keyboard.press("Escape");
  await expect(adjust).toBeFocused();
  expect(await khatma()).toEqual(before);
  await adjust.click();
  await dialog.getByRole("radio", { name: /أخّر الموعد/ }).check();
  await dialog.getByRole("button", { name: "اعتمد" }).click();
  await expect(adjust).toHaveCount(0);
  await page.goto("/page/50?open=wird");
  await expect(sheet(page).getByRole("button", { name: /^الختمة/ })).toBeVisible();
  expect((await khatma()).read).toBe("1-49");
  expect((await khatma()).end).toBeGreaterThan(before.end);
  await expect(adjust).toHaveCount(0);
});

test("customizing a ready memorization goal leaves reading alone and starts the first plan only on save", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/page/50?open=wird");
  await press(page, /^حفظ جزء عمّ/);
  await press(page, "تخصيص");
  await expect(sheet(page).getByLabel("من", { exact: true })).toHaveValue("30");
  await sheet(page).getByRole("radio", { name: "٣ أسطر" }).click();
  await press(page, "رجوع");
  await expect(sheet(page).getByRole("button", { name: "ابدأ", exact: true })).toBeVisible();
  expect(await page.evaluate(() => localStorage.getItem("aywabayan.hifz"))).toBeNull();
  await press(page, "تخصيص");
  await sheet(page).getByRole("radio", { name: "٣ أسطر" }).click();
  await press(page, "احفظ الهدف");
  await expect(page.getByRole("dialog", { name: "حفظي" })).toBeVisible();
  await expect(sheet(page).getByRole("heading", { name: "حفظ جزء عمّ" })).toBeVisible();
  expect(await page.evaluate(() => localStorage.getItem("aywabayan.wird"))).toBeNull();
});
