import { expect, type Page, test } from "@playwright/test";
import { lines, mushaf, pageOf } from "./reader";
import { silence } from "./silent-clip";

// The selected recitations in the listening screen, over a synthetic mushaf of three pages and silent files: no data
// pack and no network. The marks are those of the real catalog (shared/core listening/Excerpts.kt).

const surahs = Array.from({ length: 114 }, (_, i) => ({
  surah: i + 1,
  name: ({ 1: "الفاتحة", 19: "مريم", 20: "طه" } as Record<number, string>)[i + 1] ?? `س${i + 1}`,
  page: i + 1,
  end: i + 1,
  count: ({ 1: 7, 19: 98, 20: 135 } as Record<number, number>)[i + 1] ?? 5,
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
  await expect(
    page.locator(".listening").getByRole("heading", { name: "سورة الفاتحة" }),
  ).toBeVisible();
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
  const sheet = page.getByRole("dialog", { name: "القارئ" });
  const search = sheet.getByRole("textbox", { name: "ابحث عن قارئ أو سورة" });
  // A reciter and his recitations are found together, and each tab says how many it has.
  await search.fill("إسلام");
  await expect(sheet.getByRole("radio", { name: "القرّاء ١" })).toBeChecked();
  await expect(sheet.getByRole("radio", { name: "المختارة ١" })).toBeVisible();
  await expect(sheet.getByText("٨٠ سورة")).toBeVisible();
  // A tab that has nothing leads to the one that does.
  await search.fill("مريم السالمي");
  await sheet.getByRole("button", { name: "النتائج في التلاوات المختارة" }).click();
  await expect(sheet.getByRole("radio", { name: "المختارة ١" })).toBeFocused();
  await sheet.getByRole("button", { name: /^منصور السالمي.*مريم ١٦–٣٦ · ٦ دقائق/ }).click();
  await expect(sheet).toHaveCount(0);

  await expect(page.getByRole("heading", { name: "سورة مريم" })).toBeVisible();
  await expect(page.getByText("تلاوة مختارة · الآيات ١٦–٣٦")).toBeVisible();
  await expect(button(page, "القارئ منصور السالمي")).toBeVisible();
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

  // The card beside it is the next one of the same reciter.
  const strip = page.getByRole("radiogroup", { name: "مرّر واضغط على تلاوة مختارة للاستماع" });
  await expect(strip.getByRole("radio", { checked: true })).toHaveText(/مريم ١٦–٣٦/);
  await page.keyboard.press("Tab");
  await strip.getByRole("radio", { checked: true }).focus();
  await page.keyboard.press("ArrowLeft");
  await expect(page.getByRole("heading", { name: "سورة مريم" })).toBeVisible();
  await page.keyboard.press("Enter");
  await expect(page.getByRole("heading", { name: "سورة طه" })).toBeVisible();
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  expect(new Set(asked)).toEqual(new Set(["media"]));
  expect(await saved()).toEqual(before);

  await button(page, "القارئ منصور السالمي").click();
  // His recitations are open under his name, as the list opens on what is heard.
  await expect(sheet.getByRole("button", { name: /^منصور السالمي/ })).toHaveAttribute(
    "aria-expanded",
    "true",
  );
  await expect(sheet.getByRole("button", { name: /^طه / })).toBeInViewport();
  await sheet.getByRole("radio", { name: "القرّاء" }).click();
  await sheet.locator("label").filter({ hasText: "محمود خليل الحصري" }).first().click();
  await expect(sheet).toHaveCount(0);
  await expect(
    page.locator(".listening").getByRole("heading", { name: "سورة الفاتحة" }),
  ).toBeVisible();
  await expect(slider).toHaveAttribute("aria-valuetext", "الآية ٢ من ٧");
  await expect(page.getByRole("radiogroup", { name: "مرّر واضغط على سورة للاستماع" })).toBeVisible();
});

test("the search stays in reach of a long list in a low window, over it or beside it", async ({
  page,
}) => {
  await stub(page);
  for (const [width, height] of [
    [844, 490],
    [844, 390],
    [560, 390],
    [520, 490],
  ] as const) {
    await page.setViewportSize({ width, height });
    await page.goto("/surah/1?mode=listening");
    await page.getByRole("button", { name: /^القارئ محمود/ }).click();
    const sheet = page.getByRole("dialog", { name: "القارئ" });
    // The voice that is heard leads the list, and the sheet opens with nothing over it: after the frame it waits for.
    const uncovered = await sheet.locator(".voice-row[data-heard]").evaluate(async (row) => {
      for (let i = 0; i < 3; i++) await new Promise(requestAnimationFrame);
      const { left, top, width } = row.getBoundingClientRect();
      return row.contains(document.elementFromPoint(left + width / 2, top + 4));
    });
    expect(uncovered).toBe(true);
    const last = sheet.locator(".voice-row").last();
    await last.scrollIntoViewIfNeeded();
    await expect(last).toBeInViewport();
    await expect(sheet.getByRole("textbox", { name: "ابحث عن قارئ أو سورة" })).toBeInViewport();
    await expect(sheet.getByRole("radio", { name: "القرّاء" })).toBeInViewport();
  }
});

test("a starred reciter and a starred recitation are found again after a reload", async ({
  page,
}) => {
  await stub(page);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/surah/1?mode=listening");
  const sheet = page.getByRole("dialog", { name: "القارئ" });
  const tab = (name: string) => sheet.getByRole("radio", { name, exact: true });
  await button(page, "القارئ محمود خليل الحصري").click();
  await tab("المفضلة").click();
  await expect(sheet.getByText("لا شيء في المفضلة بعد")).toBeVisible();
  await tab("القرّاء").click();
  await sheet.getByRole("button", { name: "إضافة ماهر المعيقلي إلى المفضلة", exact: true }).click();
  await tab("المختارة").click();
  // Closed, a reciter names his surahs; his recitations come with a press.
  const starRecitation = sheet.getByRole("button", { name: /^إضافة مريم ١٦–٣٦/ });
  await expect(starRecitation).toHaveCount(0);
  await sheet.getByRole("button", { name: /^منصور السالمي/ }).click();
  await starRecitation.click();
  // He is still open after a look at another tab.
  await tab("المفضلة").click();
  await tab("المختارة").click();
  await expect(sheet.getByRole("button", { name: /^إزالة مريم ١٦–٣٦/ })).toBeVisible();

  await page.reload();
  await button(page, "القارئ محمود خليل الحصري").click();
  await tab("المفضلة").click();
  await expect(sheet.getByRole("radio", { name: /^ماهر المعيقلي/ })).toBeVisible();
  // A star taken by mistake can be given back: its row stays until the tab is left.
  await sheet.getByRole("button", { name: /^إزالة مريم ١٦–٣٦/ }).click();
  await expect(starRecitation).toBeVisible();
  await tab("القرّاء").click();
  await tab("المفضلة").click();
  await expect(starRecitation).toHaveCount(0);
  await sheet.locator("label").filter({ hasText: "ماهر المعيقلي" }).click();
  await expect(sheet).toHaveCount(0);
  await expect(button(page, "القارئ ماهر المعيقلي")).toBeVisible();
});

test("the arrow keys pass through the voices, and Enter settles on one", async ({ page }) => {
  await stub(page);
  await page.goto("/surah/1?mode=listening");
  const card = button(page, "القارئ محمود خليل الحصري");
  await card.click();
  const sheet = page.getByRole("dialog", { name: "القارئ" });
  const heard = sheet.locator(".voice-choice input:checked");
  await heard.focus();
  await page.keyboard.press("ArrowDown");
  await expect(card).toHaveCount(0);
  await page.keyboard.press("ArrowUp");
  await expect(heard).toBeFocused();
  await expect(sheet).toBeVisible();
  await page.keyboard.press("Enter");
  await expect(sheet).toHaveCount(0);
  await expect(card).toBeFocused();

  // An arrow key let go in the search does not keep the next press from closing the sheet, though the only voice found
  // is one it could not move from.
  await card.click();
  const search = sheet.getByRole("textbox");
  await search.fill("إسلام");
  await expect(sheet.locator(".voice-choice")).toHaveCount(1);
  await sheet.locator(".voice-choice input").focus();
  await page.keyboard.down("ArrowDown");
  await search.click();
  await page.keyboard.up("ArrowDown");
  await sheet.locator(".voice-choice").click();
  await expect(sheet).toHaveCount(0);
});

test("a voice far down the list keeps the sheet in place", async ({ page }) => {
  await stub(page);
  for (const [width, height] of [
    [1280, 720],
    [844, 390],
  ] as const) {
    await page.setViewportSize({ width, height });
    await page.goto("/surah/1?mode=listening");
    await page.getByRole("button", { name: /^القارئ / }).click();
    const sheet = page.getByRole("dialog", { name: "القارئ" });
    // The focus on its radio scrolls to it, as a press on its row does just before the sheet closes.
    const last = sheet.locator(".voice-choice").last();
    await last.locator("input").focus();
    await expect(last).toBeInViewport();
    await expect(sheet.getByRole("textbox")).toBeInViewport();
    await expect(sheet.getByRole("button", { name: "إغلاق" })).toBeInViewport();
    expect(await sheet.evaluate((dialog) => dialog.scrollHeight - dialog.clientHeight)).toBe(0);
    // On the way back up none is left behind the search, which stays over the list.
    for (let i = 0; i < 12; i++) {
      await page.keyboard.press("ArrowUp");
      const row = sheet.locator(".voice-choice", { has: page.locator("input:focus") });
      await expect(row.locator("input")).toBeChecked();
      const covered = await row.evaluate((element) => {
        const { left, top, width, height } = element.getBoundingClientRect();
        const middle = document.elementFromPoint(left + width / 2, top + height / 2);
        return !element.contains(middle);
      });
      expect(covered).toBe(false);
    }
  }
});

test("everything in the surah's colours moves into the next surah's together", async ({ page }) => {
  await stub(page);
  await page.goto("/surah/1?mode=listening");
  await button(page, "القارئ محمود خليل الحصري").click();
  await expect(page.getByRole("dialog", { name: "القارئ" })).toBeVisible();
  // How far, of 255, the rows and the play button ever are from the colour they are painted with, while the palette
  // of a surah that begins under the open sheet arrives.
  const { moved, apart } = await page.evaluate(async () => {
    const context = document.createElement("canvas").getContext("2d", { willReadFrequently: true });
    const channels = (color: string) => {
      if (!context) return [];
      context.fillStyle = color;
      context.fillRect(0, 0, 1, 1);
      return [...context.getImageData(0, 0, 1, 1).data];
    };
    const colour = (element: Element) => channels(getComputedStyle(element).backgroundColor);
    const gap = (a: number[], b: number[]) =>
      Math.max(...a.map((v, i) => Math.abs(v - (b[i] ?? 0))));
    const pairs = (
      [
        [".listening-sheet", ".voice-row:not([data-heard])", "var(--card)"],
        [".listening-sheet", ".segmented [data-checked]", "var(--primary)"],
        [".listening", ".listen-play", "var(--surah-accent)"],
      ] as const
    ).map(([scope, part, background]) => {
      const root = document.querySelector<HTMLElement>(scope);
      const painted = root?.querySelector(part);
      if (!root || !painted) throw new Error(`No ${part}`);
      const wanted = document.createElement("i");
      wanted.style.background = background;
      root.append(wanted);
      return { root, painted, wanted, first: colour(wanted) };
    });
    for (const { root } of pairs) {
      root.style.setProperty("--surah-base", "#2e1218");
      root.style.setProperty("--surah-mid", "#74303f");
      root.style.setProperty("--surah-accent", "#ffb0bf");
    }
    let apart = 0;
    const start = performance.now();
    while (performance.now() - start < 1000) {
      await new Promise(requestAnimationFrame);
      for (const { painted, wanted } of pairs)
        apart = Math.max(apart, gap(colour(painted), colour(wanted)));
    }
    return { moved: Math.min(...pairs.map((p) => gap(p.first, colour(p.wanted)))), apart };
  });
  expect(moved).toBeGreaterThan(10);
  expect(apart).toBeLessThanOrEqual(2);
});
