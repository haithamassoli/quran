import { type BrowserContext, expect, type Page, test } from "@playwright/test";
import { mushaf, pageOf } from "./reader";

// A long tafsir, so that the highlighted passage is far below the top of the study sheet that opens it again.
const sentences = Array.from({ length: 40 }, (_, i) => `هذه الجملة رقم ${i + 1} من التفسير.`);

const reader = (page: Page) =>
  mushaf(page, {
    page: (id) => pageOf(id, { words: [] }),
    tafsir: () => ({ 1001: sentences.join(" ") }),
  });

/**
 * A passage highlighted in the tafsir mode is listed in «التظليلات» with its colour, and its row opens the study sheet
 * on that tafsir scrolled to the passage, still highlighted.
 */
test("a highlighted passage is listed in the index and its row reveals it", async ({ page }) => {
  await reader(page);
  await page.goto("/surah/1");
  await page.getByRole("button", { name: "الوضع: المصحف", exact: true }).click();
  await page.getByRole("menuitem", { name: "وضع التفسير" }).click();

  const passage = page.locator("[data-segment]").filter({ hasText: "رقم ٣٥ من" });
  await passage.click();
  const toolbar = page.getByRole("toolbar", { name: "أدوات الجملة" });
  await toolbar.getByRole("button", { name: "تظليل «تدبّر»" }).click();
  await expect(
    toolbar.getByRole("button", { name: "تظليل «تدبّر»، محدد. المس لإزالته" }),
  ).toHaveAttribute("aria-pressed", "true");
  await page.keyboard.press("Escape");
  await expect(toolbar).toHaveCount(0);
  await expect(page.locator(".annotation[data-color='reflection']")).toHaveText(
    "هذه الجملة رقم ٣٥ من التفسير.",
  );

  await page.getByRole("button", { name: "الفهرس", exact: true }).click();
  await page.getByRole("button", { name: "التظليلات", exact: true }).click();
  const row = page.getByRole("button", { name: /هذه الجملة رقم ٣٥ من التفسير/ });
  await expect(row).toContainText("تدبّر");
  await expect(row).toContainText("كتاب");
  await row.click();

  const study = page.getByRole("dialog", { name: /^تفسير/ });
  const revealed = study.locator(".annotation[data-color='reflection']");
  await expect(revealed).toHaveText("هذه الجملة رقم ٣٥ من التفسير.");
  await expect(revealed).toBeInViewport();
});

/**
 * On a phone on its side the toolbar covers most of the last lines of the text: a passage tapped at the bottom edge
 * scrolls up clear of it rather than staying under it. That needs the room the text keeps under its last lines while
 * the toolbar shows, which the tafsir mode's toolbar (placed in the reader, not the body) once did not get.
 */
test("a passage tapped under the toolbar's place scrolls clear of it", async ({ page }) => {
  await page.setViewportSize({ width: 844, height: 390 });
  await reader(page);
  await page.goto("/surah/1");
  await page.getByRole("button", { name: "الوضع: المصحف", exact: true }).click();
  await page.getByRole("menuitem", { name: "وضع التفسير" }).click();

  const passage = page.locator("[data-segment]").filter({ hasText: "رقم ٢٠ من" });
  // At the very bottom of the text, where the toolbar is about to appear.
  await passage.evaluate((element) => element.scrollIntoView({ block: "end" }));
  await passage.click();
  const toolbar = page.getByRole("toolbar", { name: "أدوات الجملة" });
  await expect(toolbar).toBeVisible();
  await expect
    .poll(async () => {
      const [text, bar] = await Promise.all([passage.boundingBox(), toolbar.boundingBox()]);
      return text && bar ? bar.y - (text.y + text.height) : Number.NEGATIVE_INFINITY;
    })
    .toBeGreaterThanOrEqual(0);
});

/**
 * A tab on the tafsir mode of the synthetic page, with its annotation toolbar. The first tab chooses the mode; a
 * later one opens in it, as the reader left it.
 */
async function tafsirTab(context: BrowserContext, { later = false, clock = false } = {}) {
  const tab = await context.newPage();
  // A clock to stop, the one of every tab here, which holds «تراجع» on the screen while another tab acts.
  if (clock) await tab.clock.install();
  await reader(tab);
  await tab.goto("/surah/1");
  if (!later) {
    await tab.getByRole("button", { name: "الوضع: المصحف", exact: true }).click();
    await tab.getByRole("menuitem", { name: "وضع التفسير" }).click();
  }
  const passage = tab.locator("[data-segment]").filter({ hasText: "رقم ٣٥ من" });
  const toolbar = tab.getByRole("toolbar", { name: "أدوات الجملة" });
  const colour = (name: string) => toolbar.getByRole("button", { name: `تظليل «${name}»` });
  return { tab, passage, toolbar, colour };
}

/** The highlights the collection of [tab] lists. */
async function listed(tab: Page) {
  await tab.getByRole("button", { name: "الفهرس", exact: true }).click();
  await tab.getByRole("button", { name: "التظليلات", exact: true }).click();
  return tab.locator(".annotation-row");
}

/**
 * A passage selected in two tabs before either chose a colour is one annotation: the second tab's colour changes the
 * first tab's highlight instead of adding another over it, which the reader could never reach again.
 */
test("two tabs that highlight the same passage keep one annotation", async ({ context }) => {
  const first = await tafsirTab(context);
  const second = await tafsirTab(context, { later: true });
  await first.passage.click();
  await second.passage.click();
  await first.colour("تدبّر").click();
  await expect(second.tab.locator(".annotation[data-color='reflection']")).toHaveText(
    "هذه الجملة رقم ٣٥ من التفسير.",
  );
  await second.colour("سؤال").click();
  await expect(first.tab.locator(".annotation[data-color='question']")).toHaveText(
    "هذه الجملة رقم ٣٥ من التفسير.",
  );
  await expect(first.tab.locator(".annotation")).toHaveCount(1);

  // Two colours chosen one right after the other, without waiting for the first to be kept: one annotation still.
  await first.tab.locator("[data-segment]").filter({ hasText: "رقم ٣٦ من" }).click();
  await Promise.all([first.colour("فائدة").click(), first.colour("مراجعة").click()]);
  await expect(first.tab.locator(".annotation[data-color='review']")).toHaveText(
    "هذه الجملة رقم ٣٦ من التفسير.",
  );
  await first.tab.keyboard.press("Escape");
  await expect(await listed(first.tab)).toHaveCount(2);
});

/** «تراجع» brings the deleted note back onto the highlight as it is now: a colour another tab chose meanwhile stays. */
test("undoing a deleted note keeps a colour changed meanwhile", async ({ context }) => {
  const first = await tafsirTab(context, { clock: true });
  await first.passage.click();
  await first.colour("فائدة").click();
  await first.toolbar.getByRole("button", { name: "ملاحظة على الجملة" }).click();
  const sheet = first.tab.getByRole("dialog", { name: "ملاحظة" });
  await sheet.getByRole("textbox").fill("ملاحظة القارئ");
  await sheet.getByRole("button", { name: "حفظ" }).click();
  await expect(first.tab.locator("[data-note-marker]")).toHaveCount(1);

  const second = await tafsirTab(context, { later: true });
  // The two tabs share the clock, and a text is cut into its passages when the browser is idle: before it stops.
  await expect(second.passage).toBeVisible();
  await first.tab.locator("[data-note-marker]").click();
  await sheet.getByRole("button", { name: "حذف" }).click();
  const undo = first.tab.getByRole("button", { name: "تراجع" });
  await expect(undo).toBeVisible();
  // «تراجع» shows for five seconds: time stands still while the other tab changes the colour.
  await first.tab.clock.pauseAt(Date.now() + 1000);
  await second.passage.click();
  await second.colour("سؤال").click();
  await expect(first.tab.locator(".annotation[data-color='question']")).toHaveCount(1);
  await undo.click();

  await expect(first.tab.locator("[data-note-marker]")).toHaveCount(1);
  await expect(first.tab.locator(".annotation[data-color='question']")).toHaveCount(1);
});

/** A note on a passage without a colour is a note like the others: «الملاحظات» lists it and leads to the passage. */
test("a note on a passage is listed with the notes and its row reveals the passage", async ({
  context,
}) => {
  const { tab, passage, toolbar } = await tafsirTab(context);
  await passage.click();
  await toolbar.getByRole("button", { name: "ملاحظة على الجملة" }).click();
  await tab.getByRole("dialog", { name: "ملاحظة" }).getByRole("textbox").fill("أعود إليها");
  await tab.getByRole("button", { name: "حفظ", exact: true }).click();
  await tab.getByRole("button", { name: "الفهرس", exact: true }).click();
  await tab.getByRole("button", { name: "الملاحظات", exact: true }).click();
  const row = tab.getByRole("button", { name: /أعود إليها/ });
  await expect(row).toContainText("كتاب");
  await expect(row).toContainText("هذه الجملة رقم ٣٥ من التفسير.");
  await row.click();
  const study = tab.getByRole("dialog", { name: /^تفسير/ });
  await expect(study.locator("[data-segment]").filter({ hasText: "رقم ٣٥ من" })).toBeInViewport();
});
