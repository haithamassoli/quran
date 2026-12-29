import { expect, type Page, test } from "@playwright/test";
import { listSurahs } from "../src/lib/quran";
import { reader } from "./reader";

// «حفظي» works from the real shape of the mushaf (@aywabayan/core); only the pages and the texts are synthetic.
const ayahs = listSurahs().flatMap(({ number: surah, ayahCount }) =>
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

/** Which question it is, in the head of the sheet or under it. */
const step = (page: Page, name: string) => hub(page).getByRole("progressbar", { name });

/** A reader who memorized the first page, and has no new lesson. */
async function begin(page: Page) {
  await reader(page);
  await page.route("**/api/mushaf/texts/ayahs", (route) => route.fulfill({ json: ayahs }));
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

test("a portion begun in the mode of a link does not make it the reader's own", async ({
  page,
}) => {
  await begin(page);
  await page.goto("/page/1?mode=tajweed");
  await page.getByRole("button", { name: "حفظي", exact: true }).click();
  await press(page, "ابدأ الورد");
  await expect(page.getByRole("button", { name: "أظهر الصفحة" })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(hub(page).getByRole("button", { name: "ابدأ الورد" })).toBeVisible();
  await expect(page).toHaveURL(/\?mode=tajweed$/);
  const saved = (key: string) => page.evaluate((k) => localStorage.getItem(k) ?? "", key);
  expect(await saved("reader-mode")).not.toBe("tajweed");
  expect(await saved("reader-session")).toBe("");
});

test("a question keeps its answer until it is asked for, and the test is kept", async ({
  page,
}) => {
  await begin(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, /^اختبرني/);
  // Every ayah ends in its number, which only the answer shows: until then it is under a bar, and never read aloud.
  const texts = hub(page).locator(".hifz-paper");
  const hidden = texts.locator(".hifz-veil[aria-hidden]");
  for (const at of ["١", "٢", "٣"]) {
    await expect(step(page, `السؤال ${at} من ٣`)).toBeVisible();
    await expect(hidden).toContainText("رقم");
    await press(page, "أظهر الجواب");
    await expect(hidden).toHaveCount(0);
    await expect(texts).toContainText("رقم");
    await press(page, at === "٢" ? "لم أستحضره" : "بلا خطأ");
  }
  await expect(hub(page).getByText("أصبت ٢ من ٣")).toBeVisible();

  // What was missed is asked once more, and that is no test of its own.
  await press(page, "أعد ما فاتك");
  await expect(step(page, "السؤال ١ من ١")).toBeVisible();
  await press(page, "أظهر الجواب");
  await press(page, "بلا خطأ");
  await expect(hub(page).getByText("أصبت ١ من ١")).toBeVisible();

  await openHub(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await expect(hub(page).getByRole("button", { name: /اليوم، / })).toHaveCount(1);
  await press(page, /اليوم، ٣ أسئلة$/);
  await expect(hub(page).getByText("ما فاتك")).toBeVisible();
});

test("a question put off comes back at the end of the test, once", async ({ page }) => {
  await begin(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, /^اختبرني/);
  const later = hub(page).getByRole("button", { name: "أجّل السؤال" });
  const first = await hub(page).locator(".hifz-asked").textContent();
  await later.click();
  await expect(hub(page).locator(".hifz-asked")).not.toHaveText(first ?? "");
  await press(page, "تراجع");
  await expect(hub(page).locator(".hifz-asked")).toHaveText(first ?? "");
  await later.click();
  for (const at of ["١", "٢", "٣"]) {
    await expect(step(page, `السؤال ${at} من ٣`)).toBeVisible();
    await expect(hub(page).getByText("سؤال أجّلته")).toHaveCount(at === "٣" ? 1 : 0);
    if (at === "٣") await expect(later).toHaveCount(0);
    await press(page, "أظهر الجواب");
    await press(page, "بلا خطأ");
  }
  await expect(hub(page).getByText("أصبت ٣ من ٣")).toBeVisible();
});

test("a test of two parts is kept by its name, and started from there", async ({ page }) => {
  await begin(page);
  const tests = () => hub(page).getByText("اختبارات", { exact: true }).click();
  const take = async (answer: string) => {
    for (const at of ["١", "٢", "٣"]) {
      await expect(step(page, `السؤال ${at} من ٣`)).toBeVisible();
      await press(page, "أظهر الجواب");
      await press(page, answer);
    }
  };
  await tests();
  await press(page, "خصّص الاختبار");
  await hub(page).getByText("أجزاء", { exact: true }).click();
  // Only what is memorized is offered.
  await expect(hub(page).locator(".hifz-cells button")).toHaveText(["١"]);
  // Opened and left empty is no test of everything.
  await expect(hub(page).getByRole("button", { name: "ابدأ الاختبار" })).toBeDisabled();
  await press(page, "الجزء ١");
  await hub(page).getByText("سور", { exact: true }).click();
  await press(page, "نموذج");
  await expect(hub(page).getByRole("list", { name: "ما اخترته" }).getByRole("button")).toHaveText([
    "الجزء ١",
    "سورة نموذج",
  ]);
  await press(page, "٣");
  await press(page, "احفظه في اختباراتي");
  const naming = page.getByRole("dialog", { name: "احفظه في اختباراتي" });
  const name = naming.getByRole("textbox", { name: "اسم الاختبار" });
  await expect(name).toHaveValue("الجزء ١، سورة نموذج");
  await name.fill("مراجعة الفجر");
  await naming.getByRole("button", { name: "احفظ", exact: true }).click();

  // It stands among the reader's tests now, and one tap there starts it.
  const own = /^مراجعة الفجر الجزء ١، سورة نموذج · ٣ أسئلة/;
  await press(page, own);
  await expect(hub(page).getByRole("heading", { name: "مراجعة الفجر" })).toBeVisible();
  // A word that was told is not recalled: the answer can no longer be without a mistake.
  await press(page, "اكشف الكلمة التالية");
  await expect(hub(page).getByText("الكلمات المكشوفة تُحسب عليك.")).toBeVisible();
  await press(page, "أظهر الجواب");
  await expect(hub(page).getByRole("button", { name: "خطأ أو اثنان" })).toBeVisible();
  await expect(hub(page).getByRole("button", { name: "بلا خطأ" })).toHaveCount(0);
  // Left in the middle it is no result.
  await press(page, "رجوع");
  await expect(hub(page).getByText("نتائج اختباراتك تظهر هنا.")).toBeVisible();

  await press(page, own);
  await take("خطأ أو اثنان");
  await expect(hub(page).getByText("أصبت ٣ من ٣")).toBeVisible();
  await press(page, "تم");
  await expect(hub(page).getByRole("button", { name: /^٥٠ مراجعة الفجر اليوم/ })).toBeVisible();
});

test("a test by the clock ends after the answer it ran out in, and a trial is not recorded", async ({
  page,
}) => {
  await begin(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, "خصّص الاختبار");
  await hub(page).getByText("وقت", { exact: true }).click();
  await press(page, "٥ دقائق");
  await hub(page)
    .getByRole("switch", { name: /تجربة لا تُسجَّل/ })
    .click();
  const record = () => page.evaluate(() => localStorage.getItem("aywabayan.hifz"));
  const before = await record();
  await page.clock.install();
  await press(page, "ابدأ الاختبار");
  await press(page, "أظهر الجواب");
  await press(page, "بلا خطأ");
  const timer = hub(page).getByRole("timer", { name: /^بقي ٤:/ });
  await expect(timer).toBeVisible();
  await page.clock.runFor("05:01");
  await expect(hub(page).getByText(/^انتهى الوقت/)).toBeVisible();
  await press(page, "أظهر الجواب");
  await press(page, "لم أستحضره");
  await expect(hub(page).getByText("أصبت ١ من ٢")).toBeVisible();
  await expect(hub(page).getByText("لم تُسجَّل هذه التجربة")).toBeVisible();
  expect(await record()).toBe(before);
});

test("an exam with a listener shows them the answer, and takes off what they count", async ({
  page,
}) => {
  await begin(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, /^محاكاة اختبار رسمي/);
  await hub(page).getByText("شخص معي", { exact: true }).click();
  await press(page, "ابدأ الاختبار");
  await expect(hub(page).locator(".hifz-paper").first()).toContainText("رقم");
  await press(page, "زد تنبيهات");
  await press(page, "زد تنبيهات");
  await expect(hub(page).locator("output").first()).toHaveText("٢");
  // The next question starts from nothing.
  await press(page, "السؤال التالي");
  await expect(hub(page).locator("output").first()).toHaveText("٠");
  await press(page, "زد مرات الفتح");
  await press(page, "زد مرات الفتح");
  for (const at of ["٣", "٤", "٥"]) {
    await press(page, "السؤال التالي");
    await expect(step(page, `السؤال ${at} من ٥`)).toBeVisible();
  }
  await press(page, "أظهر النتيجة");
  // One mark for the prompts and two for the openings.
  await expect(hub(page).locator(".hifz-hero p").first()).toHaveText("٩٧٪");
});

test("an ayah missed in a test waits in the drill of the weak spots until it is mastered", async ({
  page,
}) => {
  await begin(page);
  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, /^اختبرني/);
  for (const answer of ["بلا خطأ", "لم أستحضره", "بلا خطأ"]) {
    await press(page, "أظهر الجواب");
    await press(page, answer);
  }
  // «أسئلتك» has every question asked: «نموذج ٣ لم أستحضره».
  const asked = hub(page).locator(".hifz-row");
  await expect(asked).toHaveCount(3);
  const missed = await asked
    .filter({ hasText: "لم أستحضره" })
    .locator(".font-medium")
    .textContent();
  await press(page, "تم");
  await press(page, /^راجع أخطائي.*آية واحدة/);
  await expect(
    hub(page).getByText((missed ?? "").replace(" ", ": "), { exact: true }),
  ).toBeVisible();

  // The drill settles the ayah alone: the strength of its page in the record is what the test left.
  const record = () => page.evaluate(() => localStorage.getItem("aywabayan.hifz"));
  const before = await record();
  await press(page, "أظهر الإجابة");
  await press(page, "أتقنته");
  await press(page, "تم");
  await expect(hub(page).getByRole("button", { name: /^راجع أخطائي/ })).toContainText("لا أخطاء");
  expect(await record()).toBe(before);
});

test("a pair the reader mixed is asked about beside the portion, and comes back tomorrow", async ({
  page,
}) => {
  await begin(page);
  // The seventh word is the only one that differs. Al-Baqarah is not memorized, so its ayah is no place to mix.
  await page.route("**/api/similar/*", (route) =>
    route.fulfill({
      contentType: "text/plain",
      body: "1\t1:2:1-7/7,1:5:1-7/7\tضابط تجريبي\n2\t1:3:1-7/7,2:58:1-7/7\tضابط آخر\n",
    }),
  );
  await page.evaluate(() => {
    const record = JSON.parse(localStorage.getItem("aywabayan.hifz") ?? "{}");
    const pairs = [{ id: "1:2|1:5", step: 0, last: record.day.day - 1, at: 1 }];
    localStorage.setItem("aywabayan.hifz", JSON.stringify({ ...record, pairs }));
  });
  await openHub(page);
  await press(page, /ثبّت ما تخلط فيه.*نموذج ٢ · نموذج ٥/);
  await expect(hub(page).getByRole("heading", { name: "المتشابهات" })).toBeVisible();
  // Both are of one surah: the ayah before says which of the two is asked for.
  await expect(hub(page).getByRole("heading", { name: /بعد هذه الآية/ })).toBeVisible();
  await expect(hub(page).getByText("بداية الآية ثم بقية نصها رقم …")).toBeVisible();
  await expect(hub(page).locator("mark")).toHaveCount(0);
  await press(page, "أظهر الجواب");
  await expect(hub(page).locator("mark")).toHaveCount(2);
  await expect(hub(page).getByText("ضابط تجريبي")).toBeVisible();
  await press(page, "خلطت بينهما");
  await press(page, "تم");
  await expect(hub(page).getByRole("button", { name: "ابدأ الورد" })).toBeVisible();
  await expect(hub(page).getByText("ثبّت ما تخلط فيه")).toHaveCount(0);

  await hub(page).getByText("اختبارات", { exact: true }).click();
  await press(page, /^متشابهات محفوظي/);
  await expect(hub(page).getByRole("button", { name: /نموذج ٢ · نموذج ٥.*غدًا/ })).toBeVisible();
  // The comparison was opened from the page of the pairs, and the way back leads there.
  await press(page, /نموذج ٢ · نموذج ٥.*غدًا/);
  const comparison = page.getByRole("dialog", { name: "المتشابهات ومعينات الحفظ" });
  await comparison.getByRole("button", { name: "رجوع" }).click();
  await expect(comparison).toHaveCount(0);
  await press(page, /^نموذج.*موضعان/);
  await expect(hub(page).locator(".hifz-row")).toHaveCount(2);
  await expect(hub(page).getByRole("img", { name: "تخلط بينها" })).toHaveCount(2);
  await press(page, "رجوع");
  await expect(hub(page).getByRole("heading", { name: "متشابهات محفوظي" })).toBeVisible();
});

test("the other place of an ayah the Quran repeats word for word is answered from memory", async ({
  page,
}) => {
  await begin(page);
  // A hizb mark before it changes nothing of how it reads.
  const twice = ayahs.map((row) =>
    row.key === 1005 ? { ...row, text: `۞ ${ayahs[1]?.text}` } : row,
  );
  await page.route("**/api/mushaf/texts/ayahs", (route) => route.fulfill({ json: twice }));
  await page.route("**/api/similar/*", (route) =>
    route.fulfill({ contentType: "text/plain", body: "1\t1:2:1-7,1:5:1-7\tضابط\n" }),
  );
  await page.evaluate(() => {
    const record = JSON.parse(localStorage.getItem("aywabayan.hifz") ?? "{}");
    const pairs = [{ id: "1:2|1:5", step: 0, last: record.day.day - 1, at: 1 }];
    localStorage.setItem("aywabayan.hifz", JSON.stringify({ ...record, pairs }));
  });
  await openHub(page);
  await press(page, /ثبّت ما تخلط فيه/);
  await expect(hub(page).getByRole("heading", { name: /أين الموضع الآخر/ })).toBeVisible();
  await expect(hub(page).locator(".hifz-option")).toHaveCount(0);
  await press(page, "أظهر الجواب");
  await expect(hub(page).locator(".hifz-where")).toHaveText([/نموذج/, /نموذج/]);
});

test("the lines under similar words are among what is memorized until the whole Quran is chosen", async ({
  page,
}) => {
  await begin(page);
  await page.route("**/api/similar/*", (route) =>
    route.fulfill({ contentType: "text/plain", body: "1\t1:1:1/1,2:58:1/1\tضابط\n" }),
  );
  await page.goto("/#page-1");
  await page.getByRole("button", { name: "العرض", exact: true }).click();
  const scope = hub(page).getByRole("radiogroup", { name: "نطاق المتشابهات" });
  await expect(scope).toHaveCount(0);
  await hub(page)
    .getByRole("switch", { name: /المتشابهات/ })
    .click();
  // The other place of the word is in al-Baqarah, which the reader did not memorize.
  await expect(scope.getByRole("radio", { name: "في محفوظي" })).toBeChecked();
  const line = page.locator("[data-page='1'] .similar-line");
  await expect(line).toHaveCount(0);
  await scope.getByText("في القرآن كله").click();
  await expect(line).toHaveCount(1);
  await page.reload();
  await expect(line).toHaveCount(1);
});

test("the settings and the tools lead to the plans and to the tests", async ({ page }) => {
  await begin(page);
  await press(page, "إغلاق");
  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  const search = page.getByRole("textbox", { name: "البحث في الإعدادات" });
  await search.fill("حفظي");
  const results = page.getByRole("group", { name: "نتائج البحث" });
  await results.getByRole("button", { name: "خطة الحفظ" }).click();
  // The plan opens over Settings, whose row says what became of it on the way back.
  const plan = page.getByRole("button", { name: "خطة الحفظ", exact: true }).last();
  await expect(plan).toHaveAccessibleDescription(/ في اليوم$/);
  await plan.click();
  await page.getByRole("switch", { name: /إيقاف الخطة مؤقتًا/ }).click();
  await page.keyboard.press("Escape");
  await expect(plan).toHaveAccessibleDescription("الخطة متوقفة");

  // A wird is begun there, then changed: saving returns to the row.
  const wird = page.getByRole("button", { name: "وردي", exact: true }).last();
  await expect(wird).toHaveAccessibleDescription("ابدأ وردًا يوميًا");
  await wird.click();
  await page
    .getByRole("button", { name: /^ربع ساعة/ })
    .last()
    .click();
  await page.getByRole("button", { name: "ابدأ", exact: true }).last().click();
  await page.getByRole("button", { name: "إغلاق" }).last().click();
  await expect(hub(page)).toHaveCount(0);
  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  await search.fill("ختمة");
  await results.getByRole("button", { name: /^وردي/ }).click();
  await expect(wird).toHaveAccessibleDescription("القراءة: ١٥ دقيقة في اليوم");
  await wird.click();
  await page.getByRole("button", { name: /^القراءة/ }).click();
  await page.getByText("مفتوح", { exact: true }).click();
  await page.getByRole("button", { name: "حفظ", exact: true }).click();
  await expect(wird).toHaveAccessibleDescription("القراءة: مفتوح");

  // The tests are not in Settings: the search closes it and opens them, as the tools of the memorization do.
  await search.fill("اختبار");
  await results.getByRole("button", { name: "اختبارات الحفظ" }).click();
  await expect(hub(page)).toHaveCount(1);
  await expect(page.getByRole("radio", { name: "اختبارات" })).toBeChecked();
  await press(page, "إغلاق");
  await page.goto("/surah/1?mode=practice");
  await page.getByRole("button", { name: "أدوات الحفظ" }).click();
  await press(page, "اختبر حفظي");
  await expect(page.getByRole("radio", { name: "اختبارات" })).toBeChecked();
});

test("a juz is a draft until saved, then its lesson and target are in today", async ({ page }) => {
  await begin(page);
  await press(page, "إعدادات الخطة");
  const goal = hub(page).getByRole("button", { name: /^هدفي/ });
  await goal.click();
  const pick = (name: string) => hub(page).getByRole("radio", { name, exact: true }).click();
  await pick("جزء");
  await pick("بموعد");
  const date = hub(page).locator('input[type="date"]');
  await date.fill((await date.getAttribute("min")) ?? "");
  // Too near for a whole juz: the nearest day that is not takes its place.
  await press(page, /^اجعل الموعد/);
  await expect(hub(page).getByRole("button", { name: "احفظ الهدف" })).toBeEnabled();
  await press(page, "رجوع");
  await expect(goal).toContainText("بلا هدف");
  await goal.click();
  await pick("جزء");
  await pick("بموعد");
  await pick("بمقدار يومي");
  await expect(hub(page).getByRole("listitem")).toHaveCount(3);
  await press(page, "احفظ الهدف");
  await expect(goal).toContainText("جزء عمّ");
  await press(page, "رجوع");
  await expect(hub(page).getByRole("heading", { name: "حفظ جزء عمّ" })).toBeVisible();
  // Its card leads to the goal, and back to today.
  await press(page, "حفظ جزء عمّ");
  await press(page, "رجوع");
  await expect(hub(page).getByRole("heading", { name: "حفظ جزء عمّ" })).toBeVisible();
  await expect(hub(page).getByText("الدرس الجديد", { exact: true })).toBeVisible();
  await openHub(page);
  await press(page, "إعدادات الخطة");
  await goal.click();
  await expect(hub(page).getByRole("radio", { name: "بمقدار يومي" })).toBeChecked();
  await expect(hub(page).getByLabel("من", { exact: true })).toHaveValue("30");
});
