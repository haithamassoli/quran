import { expect, type Page, test } from "@playwright/test";
import { reader, savesData, similar } from "./reader";

const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
const cards = (page: Page) =>
  page.getByRole("dialog", { name: "المتشابهات ومعينات الحفظ" }).getByRole("article");

const ayahs = ["نص تجريبي أول", "نص تجريبي ثان", "كلام ثالث", "كلام رابع"].map((text, i) => ({
  key: 1001 + i,
  surah: 1,
  ayah: i + 1,
  page: i + 1,
  text,
  section: 1,
}));
const table = "1\t1:1:1-3/3,1:2:1-3/3\tضابط تجريبي\n";

/** What the reader asks for of the similar passages, by the last two parts of its address. */
async function site(page: Page) {
  await reader(page);
  await similar(page, `${table}2\t1:3:1-2/2,1:4:1-2/2\tضابط المراجعة\n`, "1111");
  await page.route("**/api/mushaf/texts/ayahs", (route) => route.fulfill({ json: ayahs }));
  await page.route("**/api/mushaf/similar/1", (route) =>
    route.fulfill({ json: { table, ayahs: ayahs.slice(0, 3), matches: { 1001: [1002] } } }),
  );
  const asked: string[] = [];
  page.on("request", (request) => {
    const name = new URL(request.url()).pathname.split("/").slice(-2).join("/");
    if (/^(?:similar\/(?:\d+|table)|texts\/ayahs)$/.test(name)) asked.push(name);
  });
  return asked;
}

/** A pair kept for review, neither ayah of which is in the answer for the page. */
const savePair = (page: Page) =>
  page.addInitScript(
    (stored) => localStorage.setItem("aywabayan.practice", stored),
    JSON.stringify({
      color: "orange",
      byWord: false,
      seconds: 1,
      marks: {},
      comparisons: { "1003|1004": "" },
    }),
  );
const pair = (page: Page) => page.getByRole("button", { name: /نموذج.*٣.*نموذج.*٤/ });

async function openAyah(page: Page) {
  await page.goto("/#page-1");
  await page.locator("[data-page='1'] .verse").click();
  await expect(button(page, "المتشابهات")).toBeVisible();
}

test("the cards of an ayah come with the answer for its page, and the saved pairs with the whole Quran", async ({
  page,
}) => {
  const asked = await site(page);
  await savePair(page);
  await openAyah(page);
  // Ahead of the press.
  await expect.poll(() => asked).toEqual(["similar/1"]);
  await button(page, "المتشابهات").click();
  await expect(cards(page)).toContainText("ضابط تجريبي");
  await cards(page)
    .getByRole("button", { name: /نموذج ٢/ })
    .click();
  await expect(page.locator("mark")).toHaveText(["أول", "ثان"]);
  await button(page, "رجوع").click();
  await expect(cards(page)).toHaveCount(1);
  await button(page, "رجوع").click();
  expect(asked).toEqual(["similar/1"]);

  // The first try fails, and the way to the page stays.
  await page.route("**/api/mushaf/texts/ayahs", (route) => route.abort(), { times: 1 });
  await button(page, "للمراجعة").click();
  await button(page, "إعادة المحاولة").click();
  await pair(page).click();
  await button(page, "أظهر الإجابة").click();
  await expect(page.getByText("ضابط المراجعة")).toBeVisible();
  await expect(page.locator("mark")).toHaveText(["ثالث", "رابع"]);
  await button(page, "رجوع").click();
  await button(page, "آيات الصفحة").click();
  await page
    .getByRole("dialog")
    .last()
    .getByRole("button", { name: /نموذج.*١/ })
    .click();
  await expect(cards(page)).toContainText("ضابط تجريبي");
});

test("a saved pair says when the scholars' table is missing, and gets its rule from another try", async ({
  page,
}) => {
  await site(page);
  await savePair(page);
  const missing = page.getByText("تعذّر تحميل ضوابط المتشابهات.");
  await openAyah(page);
  await button(page, "المتشابهات").click();
  await button(page, "رجوع").click();
  await page.route("**/api/similar/table", (route) => route.abort());
  await button(page, "للمراجعة").click();
  await expect(missing).toBeVisible();
  // The answer for the page has the rules of its own ayahs.
  await button(page, "آيات الصفحة").click();
  await expect(missing).toHaveCount(0);
  await button(page, "للمراجعة").click();
  await pair(page).click();
  await button(page, "أظهر الإجابة").click();
  await expect(page.locator("mark")).toHaveText(["ثالث", "رابع"]);
  await expect(page.getByText("ضابط المراجعة")).toHaveCount(0);
  await page.unroute("**/api/similar/table");
  await button(page, "إعادة المحاولة").click();
  await expect(page.getByText("ضابط المراجعة")).toBeVisible();
  await expect(missing).toHaveCount(0);
});

test("a reader who saves data asks for the similar passages only when they are opened", async ({
  page,
}) => {
  await savesData(page);
  const asked = await site(page);
  await openAyah(page);
  expect(asked).toEqual([]);
  await button(page, "المتشابهات").click();
  await expect(cards(page)).toHaveCount(1);
  expect(asked).toEqual(["similar/1"]);
});

test("without a connection the cards come from the whole table and the ayahs of the download", async ({
  page,
}) => {
  await site(page);
  await openAyah(page);
  await button(page, "إغلاق").click();
  // What a mushaf downloaded before there was an answer for each page has, and nothing of the network.
  await page.evaluate(
    async ([index, table]) => {
      const cache = await caches.open("aywabayan-reader-v1");
      await cache.put("/api/mushaf/lookup", Response.json(index));
      await cache.put("/api/similar/table", new Response(table));
      await cache.put("/api/similar/cards", new Response(`1111\n${"0\n".repeat(113)}`));
    },
    [ayahs, table] as const,
  );
  for (const url of ["**/api/similar/*", "**/api/mushaf/similar/*", "**/api/mushaf/texts/ayahs"])
    await page.route(url, (route) => route.abort());
  await page.reload();
  await page.locator("[data-page='1'] .verse").click();
  await button(page, "المتشابهات").click();
  await expect(cards(page)).toContainText("ضابط تجريبي");
  await expect(cards(page).locator("mark")).toHaveText(["أول", "ثان"]);

  // The table alone is not enough. Once there is a connection again, one press brings the cards.
  await page.evaluate(async () => {
    const cache = await caches.open("aywabayan-reader-v1");
    await cache.delete("/api/mushaf/lookup");
  });
  await page.reload();
  await page.locator("[data-page='1'] .verse").click();
  await button(page, "المتشابهات").click();
  await expect(button(page, "إعادة المحاولة")).toBeVisible();
  await page.unroute("**/api/mushaf/similar/*");
  await button(page, "إعادة المحاولة").click();
  await expect(cards(page)).toContainText("ضابط تجريبي");
});
