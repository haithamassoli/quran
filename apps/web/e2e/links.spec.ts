import { expect, type Page, test } from "@playwright/test";
import { coming, leaveSession, reader as stub } from "./reader";

// What the site's addresses open, and what the reader writes into its own.

async function reader(page: Page) {
  await stub(page);
  // Another page than the one the server names for the ayah's own address (page-hint.ts), so that it shows which of
  // the two the reader went by.
  await page.route("**/api/mushaf/search?*", (route) =>
    route.fulfill({
      json: {
        ayahs: [{ key: 1001, surah: 1, ayah: 1, page: 50, text: "نص تجريبي", section: 1 }],
        topics: [],
      },
    }),
  );
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
const saved = (page: Page, key: string) => page.evaluate((k) => localStorage.getItem(k), key);
const leave = (page: Page, to: RegExp) =>
  leaveSession(page, () => expect(page).toHaveURL(to, { timeout: 1000 }));

test("a link's mode is for this visit alone, and the reader's own mode comes back", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/surah/1/1?mode=text");
  await expect(page.locator("[data-page='1'] [data-row='1001']")).toHaveAttribute(
    "aria-current",
    "location",
  );
  await expect(page).toHaveURL(/\/surah\/1\/1\?mode=text$/);
  expect(await saved(page, "reader-mode")).toBeNull();
  // The first visit's tour waits for a visit that did not come for something else.
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page.goto("/page/50");
  await expect(button(page, "الوضع: المصحف")).toBeVisible();
});

test("the page of a link is asked for before anything is known of the mushaf", async ({ page }) => {
  await reader(page);
  // Without the page the server names, or where the first script (boot.tsx) can no longer read it, the reader still
  // opens the place: only later, by the catalog or a search.
  await page.route(/\/api\/mushaf\/(?:catalog$|search\?)/, () => {});
  for (const [path, first] of [
    ["/surah/18", 293],
    ["/surah/2/255-257", 42],
    ["/juz/30", 582],
    ["/hizb/60", 591],
  ]) {
    const asked = page.waitForRequest(`**/api/mushaf/page/${first}`);
    await page.goto(String(path), { waitUntil: "commit" });
    await asked;
  }
});

test("an address of an older version opens its place and becomes one of today's", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/#ayah-1001");
  await expect(page.locator("[data-page='50']")).toBeInViewport();
  await expect(page).toHaveURL(/\/surah\/1\/1$/);
  await page.goto("/surah/1#page-600");
  await expect(page.locator("[data-page='600']")).toBeInViewport();
  await expect(page).toHaveURL(/\/page\/600$/);
});

test("an ayah typed over the address opens once it is looked up, and is dropped for what is opened meanwhile", async ({
  page,
}) => {
  await reader(page);
  let answer = () => {};
  const answered = new Promise<void>((resolve) => {
    answer = resolve;
  });
  let asked = 0;
  await page.route("**/api/mushaf/search?*", async (route) => {
    // The second one gets no answer.
    if (asked++) return;
    await answered;
    await route.fallback();
  });
  const type = () =>
    page.evaluate(() => {
      location.hash = "ayah-1001";
    });
  await page.goto("/page/20");
  await expect(page.locator("[data-page='20']")).toBeInViewport();
  await type();
  await expect(coming(page)).toHaveCount(1);
  answer();
  await expect(page.locator("[data-page='50']")).toBeInViewport();
  await expect(page).toHaveURL(/\/surah\/1\/1$/);
  await type();
  await expect(coming(page)).toHaveCount(1);
  await page.locator("[data-page='50'] [data-ayah]").click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await expect(coming(page)).toHaveCount(0);
});

test("the reader goes on where the browser refuses its address", async ({ page }) => {
  await reader(page);
  // As Safari and Firefox do to a page that writes it too often. Next.js writes it too, as it draws.
  await page.addInitScript(() => {
    const own = History.prototype.replaceState;
    History.prototype.replaceState = function (...to) {
      if ("refuses" in window) throw new DOMException("too often", "SecurityError");
      own.apply(this, to);
    };
  });
  await page.goto("/page/20");
  await expect(page.locator("[data-page='20']")).toBeInViewport();
  await page.evaluate(() => Object.assign(window, { refuses: true }));
  await page.keyboard.press("ArrowLeft");
  await expect(page.locator("[data-page='21']")).toBeInViewport();
  await page.evaluate(() => Reflect.deleteProperty(window, "refuses"));
  await page.keyboard.press("ArrowLeft");
  await expect(page.locator("[data-page='22']")).toBeInViewport();
  await expect(page).toHaveURL(/\/page\/22$/);
});

test("Back returns from a place chosen in the search, and a reload stays on it", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/page/20");
  await expect(page.locator("[data-page='20']")).toBeInViewport();
  // Turning pages leaves nothing behind for Back.
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/\/page\/21$/);
  await button(page, "البحث").click();
  await page.getByRole("textbox").fill("٦٠٠");
  await page.getByRole("textbox").press("Enter");
  await expect(page).toHaveURL(/\/page\/600$/);
  await page.goBack();
  await expect(page).toHaveURL(/\/page\/21$/);
  await expect(page.locator("[data-page='21']")).toBeInViewport();
  await page.goForward();
  await expect(page).toHaveURL(/\/page\/600$/);
  await expect(page.locator("[data-page='600']")).toBeInViewport();
  await page.reload();
  await expect(page.locator("[data-page='600']")).toBeInViewport();
  // The entry before it was written by the page that is gone: Next.js opens it as another route, and keeps the reader
  // that was here hidden.
  await page.goBack();
  await expect(page.locator("[data-page='21']:visible")).toBeInViewport();
});

test("a link into memorization or listening opens it, silent, and leaves no session behind", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/surah/1/1?mode=practice");
  await expect(button(page, "إظهار الآية التالية")).toBeVisible();
  expect(await saved(page, "reader-session")).toBe("");
  await page.goto("/page/3?mode=listening&reciter=minshawi");
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
  await expect(button(page, "القارئ محمد صدّيق المنشاوي")).toBeVisible();
  expect(await saved(page, "reader-session")).toBe("");
  expect(await saved(page, "listening-reader")).toBeNull();
});

test("a link into listening shows its text without waiting for the page, which is on its way for the way back", async ({
  page,
}) => {
  await reader(page);
  const asked: string[] = [];
  page.on("request", (request) => asked.push(new URL(request.url()).pathname));
  const fonts = () => asked.flatMap((path) => /\/(p\d+|Hafs_18)\.ttf$/.exec(path)?.[1] ?? []);
  // Never answered: the line images draw the page then.
  await page.route("https://verses.quran.foundation/**", () => {});
  await page.goto("/page/3?mode=listening");
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
  expect(asked.filter((path) => path.includes("/lines/"))).toEqual([]);
  // The font of the text, then that of the page, ahead of those of the pages around it.
  await expect.poll(() => fonts().slice(0, 2)).toEqual(["Hafs_18", "p3"]);

  await leave(page, /\/page\/3$/);
  await expect(page.locator("[data-page='3'] [data-word]").first()).toBeVisible();
});

test("closing what a link opened leads back to the reader's own mode", async ({ page }) => {
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-mode", "tajweed"));
  await page.goto("/page/3?mode=listening");
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
  // Reloaded, it is still what the link opened.
  await page.reload();
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
  await leave(page, /\/page\/3\?mode=tajweed$/);
  await page.goto("/surah/1/1?mode=practice");
  await expect(button(page, "إظهار الآية التالية")).toBeVisible();
  await leave(page, /\/surah\/1\/1\?mode=tajweed$/);
  expect(await saved(page, "reader-mode")).toBe("tajweed");
});

test("leaving a session leads back to the view it covered, after a reload too", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("reader-mode", "tajweed");
  });
  await page.goto("/");
  for (const reload of [false, true]) {
    await button(page, "الوضع: المصحف المجوّد").click();
    await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
    await expect(button(page, "إظهار الآية التالية")).toBeVisible();
    if (reload) {
      await page.reload();
      await expect(button(page, "إظهار الآية التالية")).toBeVisible();
    }
    await leave(page, /\?mode=tajweed$/);
    await expect(button(page, "الوضع: المصحف المجوّد")).toBeVisible();
  }
});

test("a link names a tafsir or a word of its ayah", async ({ page }) => {
  await reader(page);
  await page.goto("/surah/1/1?word=1");
  await expect(page.getByRole("dialog")).toContainText("نموذج");
  await page.goto("/surah/1/1?tafsir=mokhtasar");
  await expect(page.getByRole("dialog")).toContainText("تفسير تجريبي");
  // One nobody knows still opens the ayah.
  await page.goto("/surah/1/1?tafsir=nobody");
  await expect(page.locator("[data-page='1']")).toBeInViewport();
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test("a place has a preview of its own and only the mushaf's places have a page", async ({
  request,
}) => {
  // Written by the build, and when it is first asked for.
  for (const [path, title] of [
    ["/surah/2/255", "البقرة: ٢٥٥"],
    ["/surah/2/256", "البقرة: ٢٥٦"],
  ] as const) {
    const response = await request.get(path, { headers: { "User-Agent": "WhatsApp/2.23.20.0 A" } });
    // A chat gets the page every reader gets, from the same cache (`htmlLimitedBots` in next.config.ts).
    expect(response.headers()["cache-control"], path).not.toContain("no-store");
    const [head = ""] = (await response.text()).split("</head>");
    const content = (property: string) =>
      new RegExp(`<meta property="${property}" content="([^"]*)"`).exec(head)?.[1];
    expect(content("og:title")).toBe(title);
    // It reads the preview from og:url: the surah's address would show the surah's.
    expect(content("og:url")).toMatch(new RegExp(`${path}$`));
    expect(content("og:image")).toMatch(new RegExp(`/og${path}\\.jpg$`));
    expect(head).toMatch(/<link rel="canonical" href="[^"]*\/surah\/2"/);
    expect(head).toContain(`app-argument=https://quran.assoli.site${path}`);
  }

  for (const path of ["/surah/2/255-257", "/page/604", "/juz/30", "/hizb/60"])
    expect((await request.get(path)).status(), path).toBe(200);
  for (const path of ["/surah/2/287", "/surah/2/5-3", "/page/605", "/juz/31", "/hizb/0"])
    expect((await request.get(path)).status(), path).toBe(404);
  // With the pack it is drawn, without it the site's own picture takes its place.
  const card = await request.get("/og/surah/2/255.jpg");
  expect(card.headers()["content-type"]).toBe("image/jpeg");
  // Nor does another spelling of a place have a copy of its picture.
  for (const path of ["/og/surah/2/287.jpg", "/og/surah%2F2.jpg", "/og/surah/2%3Fmode%3Dtext.jpg"])
    expect((await request.get(path)).status(), path).toBe(404);
  const asked = await request.get("/og/surah/2/255.jpg?x=1", { maxRedirects: 0 });
  expect(asked.headers().location).toMatch(/\/og\/surah\/2\/255\.jpg$/);
});

test("the site tells Android and Apple which app opens its links", async ({ request }) => {
  const files = ["/.well-known/assetlinks.json", "/.well-known/apple-app-site-association"];
  for (const path of files) {
    // Neither system follows a redirect.
    const response = await request.get(path, { maxRedirects: 0 });
    expect(response.status(), path).toBe(200);
    expect(response.headers()["content-type"], path).toContain("application/json");
    expect(JSON.stringify(await response.json())).toContain("com.haithamassoli.aywabayan");
  }
});
