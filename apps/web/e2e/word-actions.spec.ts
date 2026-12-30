import { expect, type Locator, type Page, test } from "@playwright/test";
import { catalog, coming, hold, mushaf, pageOf, texts } from "./reader";
import { silentClip } from "./silent-clip";
import { holdChunks } from "./watch-recitation";

/**
 * The word panel's way to the ayah actions, the tabs it remembers, the ayah number's wider target and the tip that
 * teaches both (study/index.tsx, study/tabs.ts, marker-target.ts, tip.tsx). Synthetic pages, no data pack: two ayahs
 * on line 8, the first number at 30% from the left between a word that nearly touches it and one further away.
 */
const long = Array.from({ length: 60 }, (_, i) => `سطر ${i + 1} من معنى طويل.`).join("\n");

const reader = (page: Page) =>
  mushaf(page, {
    catalog: () => catalog(2),
    page: (id) => {
      const word = (n: number, ayah: number, left: number, right: number, text: string) => ({
        key: 1000000 + ayah * 1000 + n,
        surah: 1,
        ayah,
        word: n,
        line: 8,
        text,
        left,
        right,
      });
      return pageOf(id, {
        ayahs: [
          { surah: 1, ayah: 1, key: 1001, page: Number(id), text: "نص تجريبي", section: 1 },
          { surah: 1, ayah: 2, key: 1002, page: Number(id), text: "آية ثانية", section: 1 },
        ],
        // Right to left: the first ayah's word, its number at 0.3, then the second ayah's word.
        words: [word(1, 1, 0.33, 0.6, "أولى"), word(1, 2, 0.05, 0.2, "ثانية")],
        markers: [
          { key: 1001, line: 8, x: 0.3, y: 0.5 },
          { key: 1002, line: 8, x: 0.7, y: 0.5 },
        ],
      });
    },
    tafsir: texts.tafsir,
    study: (id, key) => {
      if (id === "word")
        return {
          word:
            key === "1001001"
              ? { meaning: long, irab: "إعراب تجريبي" }
              : { meaning: "معنى الكلمة الثانية" },
        };
      if (id === "ayah") return { words: [], ayah: { irab: "إعراب الآية التجريبي" } };
    },
  });

const button = (scope: Page | Locator, name: string) =>
  scope.getByRole("button", { name, exact: true });
/** How many of [scope]'s elements show [text] in sight: a visually hidden heading (sr-only) is a pixel wide. */
const shown = (scope: Locator, text: string) =>
  scope
    .getByText(text, { exact: true })
    .evaluateAll((all) => all.filter((item) => item.getBoundingClientRect().width > 1).length);
const stored = (page: Page, key: string) => page.evaluate((k) => localStorage.getItem(k), key);
/** The tip is learned already: most cases here are about something else. */
const tipSeen = (page: Page) =>
  page.addInitScript(() => localStorage.setItem("reader-tip-study", "1"));

async function openWord(page: Page, key = 1001001) {
  await page.locator(`[data-page='1'] [data-word='${key}']`).click();
  const sheet = page.getByRole("dialog").last();
  await expect(button(sheet, "خيارات الآية")).toBeVisible();
  return sheet;
}

test("the quick bookmark places, removes and moves the last used bookmark without closing the panel", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  // The reference shows once, in the title, which names the dialog too.
  await expect.poll(() => shown(sheet, "نموذج: ١")).toBe(1);
  await expect(sheet).toHaveAccessibleName("نموذج: ١");
  const place = button(sheet, "ضع الفاصل الأحمر هنا");
  // On the page under the panel, which is drawn again only for what is given to it anew (mushaf.tsx).
  const marked = (ayah: number) => page.locator(`[data-page='1'] [data-ayah='${ayah}'] svg`);
  await expect(place).toHaveAttribute("aria-pressed", "false");
  await expect(marked(1001)).toHaveCount(0);
  await place.click();
  const remove = button(sheet, "أزل الفاصل الأحمر");
  await expect(remove).toHaveAttribute("aria-pressed", "true");
  await expect(marked(1001)).toHaveCount(1);
  expect(JSON.parse((await stored(page, "aywabayan.bookmarks")) ?? "[]")[0].placed.key).toBe(1001);
  await remove.click();
  await expect(place).toHaveAttribute("aria-pressed", "false");
  await expect(marked(1001)).toHaveCount(0);
  expect(JSON.parse((await stored(page, "aywabayan.bookmarks")) ?? "[]")[0].placed).toBeUndefined();

  // Placed here, then the next word is in the second ayah: the same bookmark moves there.
  await place.click();
  await button(sheet, "التالي").click();
  await expect.poll(() => shown(sheet, "نموذج: ٢")).toBe(1);
  await button(sheet, "انقل الفاصل الأحمر إلى هنا").click();
  await expect(button(sheet, "أزل الفاصل الأحمر")).toBeVisible();
  await expect(marked(1002)).toHaveCount(1);
  await expect(marked(1001)).toHaveCount(0);
  const slots = JSON.parse((await stored(page, "aywabayan.bookmarks")) ?? "[]");
  expect(slots[0].placed.key).toBe(1002);
  expect(slots.filter((slot: { placed?: unknown }) => slot.placed)).toHaveLength(1);
  await expect(page.getByRole("dialog")).toHaveCount(1);
});

test("the quick bookmark keeps the one it took off when the panel comes back from «الصفحة»", async ({
  page,
}) => {
  await tipSeen(page);
  // Red on the second ayah, then yellow on the first: yellow is the last used.
  await page.addInitScript(() =>
    localStorage.setItem(
      "aywabayan.bookmarks",
      JSON.stringify([
        { id: 0, color: "red", name: "", placed: { page: 1, key: 1002, at: 1000 } },
        { id: 1, color: "yellow", name: "", placed: { page: 1, key: 1001, at: 2000 } },
      ]),
    ),
  );
  await reader(page);
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  // Taking yellow off makes red the last used; the panel keeps offering yellow, also after another segment.
  await button(sheet, "أزل الفاصل الأصفر").click();
  const place = button(sheet, "ضع الفاصل الأصفر هنا");
  await expect(place).toBeVisible();
  await button(sheet, "الصفحة").click();
  await expect(place).toHaveCount(0);
  await button(sheet, "الكلمة").click();
  await expect(place).toHaveAttribute("aria-pressed", "false");
});

test("«خيارات الآية» turns the panel into the ayah actions, shares over it and comes back as it was", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  await button(sheet, "الإعراب").click();
  await expect(sheet.getByText("إعراب تجريبي")).toBeVisible();
  await button(sheet, "المعنى").click();
  const body = sheet.locator(".study-text");
  await body.evaluate((element) => element.scrollTo({ top: 300 }));
  const top = await body.evaluate((element) => element.scrollTop);
  expect(top).toBeGreaterThan(100);

  await button(sheet, "خيارات الآية").click();
  const back = button(sheet, "العودة إلى دراسة الكلمة");
  await expect(back).toBeFocused();
  const target = await back.boundingBox();
  expect(target?.width).toBeGreaterThanOrEqual(48);
  expect(target?.height).toBeGreaterThanOrEqual(48);
  await expect(sheet.getByRole("heading", { name: "نموذج: ١" })).toBeVisible();
  await expect(button(sheet, "نسخ الآية")).toBeVisible();
  await expect(sheet.getByRole("button", { name: /^تفسير الآية/ })).toBeVisible();
  await expect(button(sheet, "المعنى")).toBeHidden();

  // Sharing opens over the panel; its way back returns to the actions.
  await button(sheet, "مشاركة").click();
  const share = page.getByRole("dialog", { name: "مشاركة" });
  await expect(share).toBeVisible();
  await button(share, "رجوع").click();
  await expect(share).toHaveCount(0);
  await expect(back).toBeVisible();

  await back.click();
  await expect(button(sheet, "المعنى")).toHaveAttribute("aria-pressed", "true");
  await expect(button(sheet, "خيارات الآية")).toBeFocused();
  expect(await body.evaluate((element) => element.scrollTop)).toBe(top);
});

test("a share page still on its way does not open over the word that the reader has gone back to", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  const chunks = await holdChunks(page);
  // Too low for a panel beside the page: this one is modal, and says by itself what it waits for.
  await page.setViewportSize({ width: 1280, height: 560 });
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  chunks.start();
  const back = button(sheet, "العودة إلى دراسة الكلمة");
  for (const stepBack of [() => back.click(), () => page.keyboard.press("Escape")]) {
    await button(sheet, "خيارات الآية").click();
    await button(sheet, "مشاركة").click();
    await expect(coming(sheet)).toHaveCount(1);
    await stepBack();
    await expect(back).toHaveCount(0);
    await expect(coming(sheet)).toHaveCount(0);
  }
  chunks.release();
  await expect(button(sheet, "خيارات الآية")).toBeFocused();
});

test("Escape steps back from the share page and the ayah actions, then closes the panel", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  await button(sheet, "خيارات الآية").click();
  await button(sheet, "مشاركة").click();
  const share = page.getByRole("dialog", { name: "مشاركة" });
  await expect(share).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(share).toHaveCount(0);
  const back = button(sheet, "العودة إلى دراسة الكلمة");
  await expect(back).toBeVisible();
  await expect(button(sheet, "نسخ الآية")).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(back).toHaveCount(0);
  await expect(button(sheet, "خيارات الآية")).toBeFocused();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);

  // The close button closes the whole sheet from the actions.
  await openWord(page);
  await button(page.getByRole("dialog"), "خيارات الآية").click();
  await button(page.getByRole("dialog"), "إغلاق").click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test.describe("Escape steps back one page when the focused control goes away", () => {
  // Each case once dropped the focus on the body, outside every sheet, where Escape closed the whole sheet. The focus
  // now goes to the control that takes the place of the one that went.
  test("a share stepper disabled at its end", async ({ page }) => {
    await tipSeen(page);
    await reader(page);
    await page.goto("/surah/1");
    const sheet = await openWord(page);
    await button(sheet, "خيارات الآية").click();
    await button(sheet, "مشاركة").click();
    const share = page.getByRole("dialog", { name: "مشاركة" });
    // The surah has two ayahs: one step on reaches the end of «إلى».
    const next = button(share, "إلى: الآية التالية");
    await next.focus();
    await page.keyboard.press("Enter");
    await expect(next).toBeDisabled();
    await expect(button(share, "إلى: الآية السابقة")).toBeFocused();
    await page.keyboard.press("Escape");
    await expect(share).toHaveCount(0);
    await expect(button(sheet, "العودة إلى دراسة الكلمة")).toBeVisible();
    await expect(button(sheet, "نسخ الآية")).toBeVisible();
  });

  test("«فاصل آخر…» replaced by the list of bookmarks", async ({ page }) => {
    await tipSeen(page);
    await reader(page);
    await page.goto("/surah/1");
    const sheet = await openWord(page);
    await button(sheet, "خيارات الآية").click();
    const other = button(sheet, "فاصل آخر…");
    await other.focus();
    await page.keyboard.press("Enter");
    await expect(other).toHaveCount(0);
    const fewer = button(sheet, "رجوع");
    await expect(fewer).toBeFocused();
    await page.keyboard.press("Enter");
    await expect(other).toBeFocused();
    await page.keyboard.press("Enter");
    await expect(fewer).toBeFocused();
    await page.keyboard.press("Escape");
    await expect(button(sheet, "العودة إلى دراسة الكلمة")).toHaveCount(0);
    await expect(button(sheet, "خيارات الآية")).toBeVisible();
    await expect(page.getByRole("dialog")).toHaveCount(1);
  });
});

test("a press on the backdrop closes the whole sheet from the ayah actions", async ({ page }) => {
  await tipSeen(page);
  // Too low for the panel to leave the page in use beside it.
  await page.setViewportSize({ width: 1280, height: 560 });
  await reader(page);
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  await button(sheet, "خيارات الآية").click();
  await expect(button(sheet, "نسخ الآية")).toBeVisible();
  // The corner of the window, away from the sheet.
  await page.mouse.click(1275, 5);
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test("the word's recording stops when the ayah actions open, also while it is still loading", async ({
  page,
}) => {
  await tipSeen(page);
  // The word's players, which are not in the page: the panel creates them on demand.
  await page.addInitScript(() => {
    const Native = window.Audio;
    const players: HTMLAudioElement[] = [];
    // Whether each player has its whole file: the moment one still asked to play would start.
    const loaded: boolean[] = [];
    Object.assign(window, { players, loaded });
    window.Audio = new Proxy(Native, {
      construct(target, args) {
        const audio = Reflect.construct(target, args);
        const index = players.push(audio) - 1;
        loaded[index] = false;
        audio.addEventListener("canplaythrough", () => {
          loaded[index] = true;
        });
        return audio;
      },
    });
  });
  // Ten seconds of silence; the first request is held until the test lets it go.
  let release = () => {};
  const held = new Promise<void>((resolve) => {
    release = resolve;
  });
  let first = true;
  await page.route("https://resources.surahpedia.com/**", async (route) => {
    if (first) {
      first = false;
      await held;
    }
    await route.fulfill({ contentType: "audio/wav", body: silentClip(80000) });
  });
  const playing = (n: number) =>
    page.evaluate((i) => {
      const audio = (window as unknown as { players: HTMLAudioElement[] }).players[i];
      return audio ? !audio.paused : undefined;
    }, n);
  const loaded = (n: number) =>
    page.evaluate((i) => (window as unknown as { loaded: boolean[] }).loaded[i], n);
  await reader(page);
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  const back = button(sheet, "العودة إلى دراسة الكلمة");

  // Still loading: a player is unpaused from the call to play(), before its file arrives, and must not start in the
  // actions once it does.
  await button(sheet, "استماع إلى الكلمة").click();
  await expect.poll(() => playing(0)).toBe(true);
  await button(sheet, "خيارات الآية").click();
  await expect.poll(() => playing(0)).toBe(false);
  release();
  // The file has arrived and the element could play it through, its handlers having run: it stays paused.
  await expect.poll(() => loaded(0)).toBe(true);
  expect(await playing(0)).toBe(false);
  await back.click();
  await expect(sheet.getByRole("alert")).toHaveCount(0);

  // Playing.
  await button(sheet, "استماع إلى الكلمة").click();
  await expect(button(sheet, "إيقاف")).toBeVisible();
  await button(sheet, "خيارات الآية").click();
  await expect.poll(() => playing(1)).toBe(false);
});

test("the actions' «تفسير الآية» opens the ayah's tafsirs, and a bookmark placed there closes the sheet", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.goto("/surah/1");
  let sheet = await openWord(page);
  await button(sheet, "خيارات الآية").click();
  await sheet.getByRole("button", { name: /^تفسير الآية/ }).click();
  await expect(page.getByRole("dialog", { name: "تفسير نموذج: ١" })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);

  sheet = await openWord(page);
  await button(sheet, "خيارات الآية").click();
  await sheet.getByRole("button", { name: /^ضع الفاصل الأحمر هنا/ }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  expect(JSON.parse((await stored(page, "aywabayan.bookmarks")) ?? "[]")[0].placed.key).toBe(1001);
});

test("a quick bookmark that cannot be saved says so and does not show as placed", async ({
  page,
}) => {
  await tipSeen(page);
  await page.addInitScript(() => {
    const setItem = Storage.prototype.setItem;
    Storage.prototype.setItem = function (this: Storage, key: string, value: string) {
      if (key === "aywabayan.bookmarks") throw new DOMException("full", "QuotaExceededError");
      setItem.call(this, key, value);
    };
  });
  await reader(page);
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  const place = button(sheet, "ضع الفاصل الأحمر هنا");
  await place.click();
  await expect(sheet.getByRole("alert")).toHaveText(
    "تعذّر حفظ التغييرات على هذا الجهاز. تحقّق من مساحة التخزين وأذونات المتصفح.",
  );
  await expect(place).toHaveAttribute("aria-pressed", "false");
});

test("while the next word loads from another page, the bookmark and «خيارات الآية» wait for it", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.goto("/surah/1");
  // The page's last word: the next one is on page 2, which answers only when the test lets it.
  const sheet = await openWord(page, 1002001);
  const { release } = await hold(page, 2);
  // From the keyboard: «التالي» is disabled under the focus, which the sheet keeps.
  await button(sheet, "التالي").focus();
  await page.keyboard.press("Enter");
  await expect(button(sheet, "خيارات الآية")).toBeDisabled();
  await expect(sheet).toBeFocused();
  await expect(button(sheet, "ضع الفاصل الأحمر هنا")).toBeDisabled();
  release();
  await expect(sheet.getByText("أولى", { exact: true })).toBeVisible();
  await expect(button(sheet, "خيارات الآية")).toBeEnabled();
  await expect(button(sheet, "ضع الفاصل الأحمر هنا")).toBeEnabled();
});

test("each panel opens on «الكلمة», and the tabs chosen in each segment come back", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.goto("/surah/1");
  let sheet = await openWord(page);
  await button(sheet, "الإعراب").click();
  await button(sheet, "الآية").click();
  await button(sheet, "إعراب الآية").click();
  await expect(sheet.getByText("إعراب الآية التجريبي")).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);

  // A word without «الإعراب» shows its first tab, and keeps the choice for the next word that has it.
  sheet = await openWord(page, 1002001);
  await expect(button(sheet, "الكلمة")).toHaveAttribute("aria-pressed", "true");
  await expect(button(sheet, "المعنى")).toHaveAttribute("aria-pressed", "true");
  await button(sheet, "الآية").click();
  await expect(button(sheet, "إعراب الآية")).toHaveAttribute("aria-pressed", "true");
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);

  sheet = await openWord(page);
  await expect(button(sheet, "الكلمة")).toHaveAttribute("aria-pressed", "true");
  await expect(button(sheet, "الإعراب")).toHaveAttribute("aria-pressed", "true");
});

test.describe("the ayah number", () => {
  /** A click at [fraction] of page [number]'s width from its left edge, on the line of the numbers. */
  async function clickAt(page: Page, fraction: number, number = 1) {
    const mushaf = page.locator(`[data-page='${number}']`);
    const line = page.locator(`[data-page='${number}'] [data-ayah='1001']`);
    const area = await mushaf.boundingBox();
    const marker = await line.boundingBox();
    if (!area || !marker) throw new Error("the page is not laid out");
    await page.mouse.click(area.x + area.width * fraction, marker.y + marker.height / 2);
  }

  test("opens the ayah actions from either side of its drawing, while the words keep theirs", async ({
    page,
  }) => {
    await tipSeen(page);
    await reader(page);
    await page.goto("/surah/1");
    await expect(page.locator("[data-page='1'] [data-ayah='1001']")).toHaveAccessibleName(
      "خيارات الآية ١ من سورة نموذج",
    );
    await expect(page.locator("[data-page='1'] [data-word='1001001']")).toHaveAccessibleName(
      "دراسة الكلمة أولى",
    );
    const sheet = page.getByRole("dialog");
    // Left of the drawn number, in the free space before the next word.
    for (const fraction of [0.245, 0.3]) {
      await clickAt(page, fraction);
      await expect(sheet).toHaveAccessibleName("نموذج: ١");
      await expect(button(sheet, "إضافة إلى المفضلة")).toBeVisible();
      await page.keyboard.press("Escape");
      await expect(sheet).toHaveCount(0);
    }
    // Right of it the first word starts at once: it wins.
    await clickAt(page, 0.335);
    await expect(button(page.getByRole("dialog"), "خيارات الآية")).toBeVisible();
    await page.keyboard.press("Escape");
    // Gone first: a leaving sheet is still modal and would take the next click on its backdrop.
    await expect(page.getByRole("dialog")).toHaveCount(0);
    // Beyond the reach, and on the other side of the second word, the page only toggles the bars.
    await clickAt(page, 0.21);
    await expect(page.getByRole("dialog")).toHaveCount(0);
    await clickAt(page, 0.12);
    await expect(button(page.getByRole("dialog"), "خيارات الآية")).toBeVisible();
  });

  test("opens from beside its drawing on the left page of two facing ones", async ({ page }) => {
    await tipSeen(page);
    await page.addInitScript(() => localStorage.setItem("reader-vertical", "0"));
    await reader(page);
    // Wide and landscape, turning the pages: the reader shows pages 1 and 2 side by side (window-shape.ts, spreadQuery).
    await page.setViewportSize({ width: 1280, height: 720 });
    await page.goto("/surah/1");
    await expect(page.locator("[data-page='2']")).toBeVisible();
    await clickAt(page, 0.245, 2);
    await expect(page.getByRole("dialog")).toHaveAccessibleName("نموذج: ١");
    await expect(button(page.getByRole("dialog"), "إضافة إلى المفضلة")).toBeVisible();
  });

  test("opens from beside its drawing in the vertical pages", async ({ page }) => {
    await tipSeen(page);
    // The vertical pages are the default.
    await reader(page);
    await page.goto("/surah/1");
    await clickAt(page, 0.245);
    await expect(page.getByRole("dialog")).toHaveAccessibleName("نموذج: ١");
    await expect(button(page.getByRole("dialog"), "إضافة إلى المفضلة")).toBeVisible();
  });

  test("opens from the keyboard and gives the focus back", async ({ page }) => {
    await tipSeen(page);
    await reader(page);
    await page.goto("/surah/1");
    const marker = page.locator("[data-page='1'] [data-ayah='1001']");
    await marker.focus();
    await page.keyboard.press("Enter");
    await expect(page.getByRole("dialog")).toHaveAccessibleName("نموذج: ١");
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toHaveCount(0);
    await expect(marker).toBeFocused();
    const word = page.locator("[data-page='1'] [data-word='1001001']");
    await word.focus();
    await page.keyboard.press("Enter");
    await expect(button(page.getByRole("dialog"), "خيارات الآية")).toBeVisible();
    await page.keyboard.press("Escape");
    await expect(word).toBeFocused();
  });
});

test("a word panel closed while its next page loads does not come back over another sheet", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  const { release } = await hold(page, 2);
  await page.goto("/surah/1");
  const panel = await openWord(page);
  await panel.getByRole("button", { name: "الصفحة", exact: true }).click();
  await button(panel, "التالي").click();
  await button(panel, "إغلاق").click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page.locator("[data-page='1'] [data-ayah='1002']").click();
  await page.getByRole("button", { name: "إضافة ملاحظة" }).click();
  const note = page.getByRole("dialog", { name: "إضافة ملاحظة" }).getByRole("textbox");
  await note.fill("مسودة");
  const answer = page.waitForResponse("**/api/mushaf/page/2");
  release();
  await answer;
  // The second page is drawn, so what the panel was waiting for has come and gone.
  await expect(page.locator("[data-page='2'] [data-word]").first()).toBeAttached();
  await expect(note).toHaveValue("مسودة");
});

test("a sheet beside the page chooses its edge again when the window turns to two pages", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-vertical", "0"));
  await page.setViewportSize({ width: 820, height: 1180 });
  await page.goto("/#page-2");
  await page.locator("[data-page='2'] [data-ayah='1001']").click();
  const sheet = page.getByRole("dialog");
  await expect(sheet).toBeVisible();
  await page.setViewportSize({ width: 1440, height: 900 });
  // Page 2 is now at the left, so its sheet stands at the right.
  await expect
    .poll(async () => {
      const box = await sheet.boundingBox();
      return box && box.x + box.width;
    })
    .toBe(1440);
});

test("on a wide window the sheets of the page leave it in sight, on the side away from the ayah", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/surah/1");
  const sheet = page.getByRole("dialog");
  /** Where the sheet settles, not while it still slides in. */
  const settled = async () => {
    await sheet.evaluate((el) => Promise.all(el.getAnimations().map((slide) => slide.finished)));
    const box = await sheet.boundingBox();
    if (!box) throw new Error("The sheet must be visible");
    return box;
  };
  const pageBox = async (n: number) => {
    const box = await page.locator(`[data-page='${n}']`).boundingBox();
    if (!box) throw new Error(`Page ${n} must be visible`);
    return box;
  };
  const clear = async (n: number) => {
    const [over, under] = [await settled(), await pageBox(n)];
    return over.x + over.width <= under.x || over.x >= under.x + under.width;
  };
  const number = (n: number) => page.locator(`[data-page='${n}'] [data-ayah='1001']`);
  // One page in the middle: the ayah's sheet, then its tafsir, at the left edge.
  await number(1).click();
  expect(await clear(1)).toBe(true);
  expect((await settled()).x).toBe(0);
  await sheet.getByRole("button", { name: /تفسير الآية/ }).click();
  await expect(sheet).toHaveAccessibleName(/تفسير/);
  expect(await clear(1)).toBe(true);
  await page.keyboard.press("Escape");
  await expect(sheet).toHaveCount(0);
  await expect(number(1)).toBeFocused();

  // Two pages: each ayah's sheet over the other page.
  await page.evaluate(() => localStorage.setItem("reader-vertical", "0"));
  await page.reload();
  for (const n of [1, 2]) {
    await number(n).click();
    expect(await clear(n)).toBe(true);
    await page.keyboard.press("Escape");
    await expect(sheet).toHaveCount(0);
  }
});

test("beside the page a panel leaves it in use: a press goes on in its place, the keys turn the page", async ({
  page,
}) => {
  await tipSeen(page);
  await page.addInitScript(() => localStorage.setItem("reader-vertical", "0"));
  await reader(page);
  // A page alone in the middle, turned by the arrows.
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/surah/1");
  const sheet = await openWord(page);
  await button(sheet, "الآية").click();
  // Another word, in the segment that was chosen, and the focus in the panel, which a screen reader then names.
  await page.locator("[data-page='1'] [data-word='1002001']").click();
  await expect(sheet).toHaveAccessibleName("نموذج: ٢");
  await expect(sheet).toBeFocused();
  await expect(button(sheet, "الآية")).toHaveAttribute("aria-pressed", "true");
  // The arrows are the page's only once the focus is there. A press on the blank of the page turns nothing.
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/surah\/1/);
  const line = await page.locator("[data-page='1'] [data-ayah='1001']").boundingBox();
  if (!line) throw new Error("the page is not laid out");
  await page.mouse.click(line.x, line.y + 200);
  await expect(sheet).toHaveAccessibleName("نموذج: ٢");
  await expect(page).toHaveURL(/surah\/1/);
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/page\/3/);
  await expect(sheet).toHaveAccessibleName("نموذج: ٢");
  // The number of an ayah has its sheet there, and Escape gives the focus back to it.
  const number = page.locator("[data-page='3'] [data-ayah='1001']");
  await number.click();
  await expect(sheet).toHaveAccessibleName("نموذج: ١");
  await expect(button(sheet, "إضافة إلى المفضلة")).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(sheet).toHaveCount(0);
  await expect(number).toBeFocused();
});

test("a word pressed beside the panel is not replaced by the next word that was on its way", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  const { release } = await hold(page, 2);
  await page.goto("/surah/1");
  const sheet = await openWord(page, 1002001);
  await button(sheet, "التالي").click();
  await expect(button(sheet, "خيارات الآية")).toBeDisabled();
  await page.locator("[data-page='1'] [data-word='1001001']").click();
  await expect(button(sheet, "خيارات الآية")).toBeEnabled();
  const answer = page.waitForResponse("**/api/mushaf/page/2");
  release();
  await answer;
  await expect(page.locator("[data-page='2'] [data-word]").first()).toBeAttached();
  await expect(sheet.getByText("أولى", { exact: true })).toBeVisible();
  await expect(sheet).toHaveAccessibleName("نموذج: ١");
});

test("a note being written stays on top while the window turns and its panel becomes modal", async ({
  page,
}) => {
  await tipSeen(page);
  await reader(page);
  await page.setViewportSize({ width: 1180, height: 820 });
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-ayah='1001']").click();
  const panel = page.getByRole("dialog", { name: "نموذج: ١" });
  await expect(panel).toHaveAttribute("data-free");
  await button(panel, "إضافة ملاحظة").click();
  const note = page.getByRole("dialog", { name: "إضافة ملاحظة" }).getByRole("textbox");
  await note.fill("مسودة");
  for (const size of [
    { width: 820, height: 1180 },
    { width: 1180, height: 820 },
  ]) {
    await page.setViewportSize(size);
    await expect(page.locator("dialog[data-free]")).toHaveCount(size.width > size.height ? 1 : 0);
    // A click, which a dialog over the note would take.
    await note.click();
    await expect(note).toBeFocused();
    await expect(note).toHaveValue("مسودة");
  }
  await page.keyboard.press("Escape");
  await expect(note).toHaveCount(0);
  await expect(panel).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test("a moved bookmark goes back from the notice, inside a sheet and over the page", async ({
  page,
}) => {
  await tipSeen(page);
  // On a tafsir of the second ayah.
  const placed = { page: 1, key: 1002, at: 1000, book: 1 };
  await page.addInitScript(
    (slots) => localStorage.setItem("aywabayan.bookmarks", slots),
    JSON.stringify([{ id: 0, color: "red", name: "", placed }]),
  );
  await reader(page);
  // A phone, where the sheet is modal.
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-word='1001001']").focus();
  await page.keyboard.press("Enter");
  const sheet = page.getByRole("dialog");
  const place = async () =>
    JSON.parse((await stored(page, "aywabayan.bookmarks")) ?? "[]")[0].placed;
  const move = button(sheet, "انقل الفاصل الأحمر إلى هنا");
  await move.click();
  await expect(button(sheet, "أزل الفاصل الأحمر")).toBeVisible();
  await button(sheet, "تراجع").click();
  await expect(move).toBeVisible();
  expect(await place()).toEqual(placed);

  // From the sheet of the ayah, which closes: the notice is the page's.
  await button(sheet, "خيارات الآية").click();
  await sheet.getByRole("button", { name: /^انقل الفاصل الأحمر إلى هنا.*الآن: نموذج: ٢/ }).click();
  await expect(sheet).toHaveCount(0);
  expect((await place()).key).toBe(1001);
  await button(page, "تراجع").click();
  await expect.poll(place).toEqual(placed);
});

test("the study tip shows once on the page, with a mouse's words, until it is closed", async ({
  page,
}) => {
  // The tip waits 700 ms before it comes (tip.tsx): a fake clock lets the test run that wait after the reload.
  await page.clock.install();
  await reader(page);
  await page.goto("/surah/1");
  const tip = page.getByRole("complementary", { name: "تلميح" });
  await expect(tip).toContainText("انقر على كلمة لدراستها، أو على رقم الآية لخياراتها.");
  // Not over another sheet, once it is there: the search comes in its own chunk, and an Escape before it would be lost.
  await button(page, "البحث").click();
  await expect(page.getByRole("dialog", { name: "البحث" })).toBeVisible();
  await expect(tip).toHaveCount(0);
  await page.keyboard.press("Escape");
  await expect(tip).toBeVisible();
  // Nor beside the open menu of the modes.
  await button(page, "الوضع: المصحف").click();
  await expect(page.getByRole("menu")).toBeVisible();
  await expect(tip).toHaveCount(0);
  await page.keyboard.press("Escape");
  await expect(page.getByRole("menu")).toHaveCount(0);
  await expect(tip).toBeVisible();
  await button(tip, "إغلاق التلميح").click();
  await expect(tip).toHaveCount(0);
  expect(await stored(page, "reader-tip-study")).toBe("1");
  await page.reload();
  await expect(page.locator("[data-page='1']")).toBeVisible();
  await page.clock.runFor(1000);
  await expect(tip).toHaveCount(0);
});

test("the study tip comes back when the menu of the modes goes with its bar", async ({ page }) => {
  await reader(page);
  // A phone held upright: the mode is a menu in the top bar.
  await page.setViewportSize({ width: 400, height: 800 });
  await page.goto("/surah/1");
  const tip = page.getByRole("complementary", { name: "تلميح" });
  await expect(tip).toBeVisible();
  await button(page, "المصحف").click();
  await expect(page.getByRole("menu")).toBeVisible();
  await expect(tip).toHaveCount(0);
  // Wide enough for the rails: the mode moves to them, and the open menu goes with the bar.
  await page.setViewportSize({ width: 1280, height: 800 });
  await expect(page.getByRole("menu")).toHaveCount(0);
  await expect(tip).toBeVisible();
});

test("a closed study tip stays away when the browser cannot remember it", async ({ page }) => {
  await page.addInitScript(() => {
    const setItem = Storage.prototype.setItem;
    Storage.prototype.setItem = function (this: Storage, key: string, value: string) {
      if (key === "reader-tip-study") throw new DOMException("denied", "SecurityError");
      setItem.call(this, key, value);
    };
  });
  await page.clock.install();
  await reader(page);
  await page.goto("/surah/1");
  const tip = page.getByRole("complementary", { name: "تلميح" });
  await button(tip, "إغلاق التلميح").click();
  await expect(tip).toHaveCount(0);
  await button(page, "البحث").click();
  // The search comes in its own chunk: an Escape before it is there would be lost.
  await expect(page.getByRole("dialog", { name: "البحث" })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
  // The page is bare again: past the 700 ms a tip not yet closed would wait before it comes back (tip.tsx).
  await page.clock.runFor(1000);
  await expect(tip).toHaveCount(0);
});

test("the study tip goes for good once a word is studied from the page", async ({ page }) => {
  await page.clock.install();
  await reader(page);
  await page.goto("/surah/1");
  await expect(page.getByRole("complementary", { name: "تلميح" })).toBeVisible();
  await openWord(page);
  expect(await stored(page, "reader-tip-study")).toBe("1");
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
  // The page is bare again: past the 700 ms a tip not yet learned would wait before it comes back (tip.tsx).
  await page.clock.runFor(1000);
  await expect(page.getByRole("complementary", { name: "تلميح" })).toHaveCount(0);
});

test.describe("on a touch screen", () => {
  test.use({ hasTouch: true });

  test("the study tip speaks of a long press and a touch", async ({ page }) => {
    await reader(page);
    await page.goto("/surah/1");
    await expect(page.getByRole("complementary", { name: "تلميح" })).toContainText(
      "اضغط مطوّلًا على كلمة لدراستها، والمس رقم الآية لخياراتها.",
    );
  });

  test("a swipe walks through the tabs and on into the next segment, and back", async ({
    page,
  }) => {
    await tipSeen(page);
    await reader(page);
    await page.goto("/surah/1");
    await page.locator("[data-page='1'] [data-word='1001001']").first().waitFor();
    const sheet = await openWord(page);
    const chosen = (name: string) =>
      expect(button(sheet, name)).toHaveAttribute("aria-pressed", "true");
    const body = sheet.locator(".study-text");
    const touch = await page.context().newCDPSession(page);
    const swipe = async (by: number, over = body) => {
      const box = await over.boundingBox();
      if (!box) throw new Error("What the finger moves over is not drawn");
      const at = { x: box.x + box.width / 2 - by / 2, y: box.y + box.height * 0.6 };
      const send = (type: "touchStart" | "touchMove" | "touchEnd", x?: number) =>
        touch.send("Input.dispatchTouchEvent", {
          type,
          touchPoints: x === undefined ? [] : [{ x, y: at.y }],
        });
      await send("touchStart", at.x);
      for (const part of [0.25, 0.5, 0.75, 1]) await send("touchMove", at.x + by * part);
      await send("touchEnd");
    };

    await chosen("المعنى");
    // The sheet has slid in: a finger would miss it on its way.
    await body.click({ trial: true });
    await body.evaluate((element) => element.scrollTo({ top: 300 }));
    await swipe(150);
    await chosen("الإعراب");
    await expect.poll(() => body.evaluate((element) => element.scrollTop)).toBe(0);
    // Past the last tab of «الكلمة»: the first one of «الآية», although another was chosen there.
    await button(sheet, "الآية").click();
    await button(sheet, "إعراب الآية").click();
    await button(sheet, "الكلمة").click();
    await chosen("الإعراب");
    await swipe(150);
    await chosen("الآية");
    await chosen("المختصر");
    // And back over the same edge.
    await swipe(-150);
    await chosen("الكلمة");
    await chosen("الإعراب");
    // A row that scrolls sideways keeps the swipes over it, but one that is all in sight is no dead place.
    await button(sheet, "الآية").click();
    await chosen("المختصر");
    const row = sheet.getByRole("group", { name: "الآية", exact: true });
    await swipe(150, row);
    await chosen("التفسير");
    await row.evaluate((element) => {
      element.style.columnGap = "20rem";
    });
    await swipe(150, row);
    await swipe(150);
    // One tab further, not two: past «إعراب الآية» comes «الصفحة».
    await chosen("إعراب الآية");
  });
});
