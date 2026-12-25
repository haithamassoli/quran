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
  await press(page, /^القراءة/);
  await expect(sheet(page).getByText("أتممت وردك")).toHaveCount(0);

  // A quarter of an hour read from a paper mushaf.
  await press(page, "من مصحفي");
  await press(page, "+٥");
  await press(page, "أضف");
  await expect(sheet(page).getByText("أتممت وردك")).toBeVisible();

  await sheet(page).getByText("تقدّمي", { exact: true }).click();
  await expect(sheet(page).getByRole("button", { name: /، تم$/ })).toHaveCount(1);

  // The reader's bar says so too, and still does after a reload.
  await page.reload();
  await expect(page.getByRole("button", { name: "وردي: أتممته اليوم" })).toBeVisible();
});
