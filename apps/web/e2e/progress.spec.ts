import { expect, type Page, test } from "@playwright/test";
import { reader } from "./reader";

const button = (page: Page, name: string | RegExp) =>
  page.getByRole("button", { name, exact: typeof name === "string" }).last();

test("the card of Settings leads to the progress, on to a plan and back the same way", async ({
  page,
}) => {
  await page.setViewportSize({ width: 320, height: 640 });
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await page.goto("/");
  await button(page, "الإعدادات").click();

  // Before anything is begun the card is a row that leads to the wirds, and back to Settings.
  const card = button(page, "تقدّمي");
  await expect(card).toHaveAccessibleDescription(/^ابدأ وردًا/);
  await card.click();
  await button(page, /^ربع ساعة/).click();
  await button(page, "ابدأ").click();
  await button(page, "من مصحفي").click();
  await button(page, "+٥").click();
  await button(page, "أضف").click();
  await button(page, "إغلاق").click();
  await button(page, "الإعدادات").click();
  await expect(card).toHaveAccessibleDescription("أتممت وردك");
  await card.click();

  // The year scrolls inside its card, from the newest week.
  const screen = page.getByRole("dialog", { name: "تقدّمي" });
  const today = screen.locator("[data-day][aria-pressed=true]");
  await expect(today).toBeInViewport();
  expect(
    await screen.evaluate((dialog) =>
      [dialog, ...dialog.children].every((part) => part.scrollWidth <= part.clientWidth),
    ),
  ).toBe(true);
  // The week before is the column to the right, the day after the square under it.
  const day = Number(await today.getAttribute("data-day"));
  await today.focus();
  await page.keyboard.press("ArrowRight");
  await page.keyboard.press("ArrowDown");
  await expect(today).toHaveAttribute("data-day", String(day - 6));
  await expect(today).toBeFocused();
  await expect(screen.getByText("لا نشاط")).toBeVisible();

  // On its side the phone shows the two parts beside each other, with the same day.
  await page.setViewportSize({ width: 640, height: 320 });
  await expect(today).toHaveAttribute("data-day", String(day - 6));
  await expect(today).toBeInViewport();
  await page.setViewportSize({ width: 320, height: 640 });

  // «وردي» opens on what was read, and each way back leads to where it was opened from.
  await button(page, /^وردي/).click();
  await expect(page.getByRole("radio", { name: "تقدّمي" })).toBeChecked();
  await button(page, "رجوع").click();
  await expect(today).toHaveAttribute("data-day", String(day - 6));
  await page.keyboard.press("Escape");
  await expect(card).toBeFocused();
  await expect(page.getByRole("dialog")).toHaveCount(1);
});
