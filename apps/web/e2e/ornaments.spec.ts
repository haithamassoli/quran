import { expect, test } from "@playwright/test";
import { reader } from "./reader";

test("a painted theme is drawn on the page, kept across visits, changed and undone", async ({
  page,
}) => {
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await reader(page);
  // The outer petals' colour in the pack: only a frame that was really painted turns it pink.
  await page.route("**/api/mushaf/ornaments/**", (route) =>
    route.fulfill({
      contentType: "image/svg+xml",
      body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><rect width="20" height="20" fill="#dfccb6"/></svg>',
    }),
  );
  await page.goto("/");
  const root = page.locator("html");
  // The frame an ayah's number is drawn in: a file of the pack, or the picture painted from it.
  const frame = () =>
    page
      .locator("[data-page='1'] .verse")
      .first()
      .evaluate((marker) => getComputedStyle(marker).backgroundImage);
  const colour = async () =>
    page.evaluate(
      async (url) => {
        const image = new Image();
        image.src = url;
        await image.decode();
        const context = document.createElement("canvas").getContext("2d");
        context?.drawImage(image, 0, 0);
        return [...(context?.getImageData(10, 10, 1, 1).data ?? [])];
      },
      (await frame()).slice(5, -2),
    );
  await expect.poll(frame).toContain("/ornaments/verse_marker.png");

  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  await page.getByRole("radio", { name: "السمة الخضراء" }).check({ force: true });
  await expect.poll(frame).toContain("blob:");
  expect(await colour()).toEqual([0xf4, 0x8f, 0xc3, 0xff]);

  await page.reload();
  await expect(root).toHaveAttribute("data-ornaments", "green");
  await expect.poll(frame).toContain("blob:");

  await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
  await page.getByRole("radio", { name: "السمة الزرقاء" }).check({ force: true });
  await expect(root).toHaveAttribute("data-ornaments", "blue");
  await expect.poll(frame).toContain("blob:");
  expect(await colour()).toEqual([0xa4, 0xc6, 0xd5, 0xff]);
  await page.getByRole("radio", { name: "السمة الأصلية" }).check({ force: true });
  await expect(root).not.toHaveAttribute("data-ornaments");
  await expect.poll(frame).toContain("/ornaments/verse_marker.png");
});
