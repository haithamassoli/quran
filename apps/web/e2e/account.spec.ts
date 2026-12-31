import { type BrowserContext, expect, type Page, test } from "@playwright/test";
import { fakeServer } from "../src/account/fake-server";
import { reader } from "./reader";

type Server = ReturnType<typeof fakeServer>;

/** A browser of its own at the reader, whose accounts are [server]. The provider's page sends straight back. */
async function browser(context: BrowserContext, server: Server) {
  const page = await context.newPage();
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  const json = (body: object) => ({
    json: body,
    headers: { "access-control-allow-origin": "*" },
  });
  const now = Math.floor(Date.now() / 1000);
  const claims = Buffer.from(JSON.stringify({ iat: now, exp: now + 3600 })).toString("base64url");
  await page.route("**/api/auth/**", (route) => {
    const { pathname } = new URL(route.request().url());
    if (pathname.endsWith("/sign-in/social")) {
      const { callbackURL } = route.request().postDataJSON();
      return route.fulfill(json({ url: `${callbackURL}&ott=once` }));
    }
    if (pathname.endsWith("/one-time-token/verify"))
      return route.fulfill(
        json({
          session: { token: "session" },
          user: { id: "reader", name: "سلمى", email: "salma@example.com" },
        }),
      );
    if (pathname.endsWith("/convex/token")) return route.fulfill(json({ token: `h.${claims}.s` }));
    if (pathname.endsWith("/list-accounts")) return route.fulfill(json([{ providerId: "google" }]));
    return route.fulfill(json({ success: true }));
  });
  await page.route("**/api/mutation", async (route) => {
    const { args } = route.request().postDataJSON();
    const answers = await server.answer(args.spaces.map((part: object) => JSON.stringify(part)));
    return route.fulfill(json({ status: "success", value: `[${answers.join(",")}]` }));
  });
  await page.goto("/");
  await expect(page.locator("[data-page='1'] [data-ayah]")).toBeVisible();
  return page;
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

async function signIn(page: Page) {
  await button(page, "الإعدادات").click();
  await button(page, "الحساب والمزامنة").click();
  await button(page, "المتابعة باستخدام Google").click();
  await expect(page.getByText("اكتملت المزامنة الأولى")).toBeVisible();
  // The token of the session may not stay where it could be copied or gone back to.
  expect(new URL(page.url()).search).toBe("");
}
async function notes(page: Page) {
  await button(page, "الفهرس").click();
  await button(page, "الملاحظات").click();
}

test("a reader can leave while the first sync goes on", async ({ context, request }) => {
  test.skip(
    (await request.get("/account/delete")).status() === 404,
    "This build names no server for accounts (NEXT_PUBLIC_CONVEX_URL and NEXT_PUBLIC_CONVEX_SITE_URL).",
  );
  const page = await browser(context, fakeServer());
  // A slow line: the answer is still on its way when the test ends.
  await page.route("**/api/mutation", () => {});
  await button(page, "الإعدادات").click();
  await button(page, "الحساب والمزامنة").click();
  await button(page, "المتابعة باستخدام Google").click();
  await expect(page.getByText("نجمع بياناتك")).toBeVisible();
  await button(page, "تسجيل الخروج").click();
  await button(page, "الخروج مع إبقاء البيانات هنا").click();
  await expect(button(page, "المتابعة باستخدام Google")).toBeVisible();
});

test("a reader finds the note of one browser in another, and can leave with nothing left behind", async ({
  context,
  browser: chromium,
  request,
}) => {
  test.skip(
    (await request.get("/account/delete")).status() === 404,
    "This build names no server for accounts (NEXT_PUBLIC_CONVEX_URL and NEXT_PUBLIC_CONVEX_SITE_URL).",
  );
  const server = fakeServer();
  const first = await browser(context, server);
  await first.locator("[data-page='1'] [data-ayah]").click();
  await button(first, "إضافة ملاحظة").click();
  await first.locator("textarea").fill("ملاحظة على كل أجهزتي");
  await button(first, "حفظ").click();
  await expect(button(first, "تعديل الملاحظة")).toBeVisible();
  await first.keyboard.press("Escape");
  await signIn(first);

  const elsewhere = await chromium.newContext({ serviceWorkers: "block" });
  const second = await browser(elsewhere, server);
  await signIn(second);
  await button(second, "العودة إلى المصحف").click();
  await notes(second);
  await expect(second.getByText("ملاحظة على كل أجهزتي")).toBeVisible();
  await second.keyboard.press("Escape");

  await button(second, "الإعدادات").click();
  await button(second, "الحساب والمزامنة").click();
  await button(second, "تسجيل الخروج").click();
  const reloaded = second.waitForEvent("load");
  await button(second, "الخروج وحذفها من هذا الجهاز").click();
  await reloaded;
  await notes(second);
  await expect(second.getByText("ملاحظة على كل أجهزتي")).toHaveCount(0);
  // It left this browser, not the account.
  expect(server.live("library")).toContain("note/1:1");
  await elsewhere.close();
});
