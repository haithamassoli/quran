import { expect, test } from "@playwright/test";
import { reader } from "./reader";

// The worker shows the reminders and must be there to subscribe. From the second visit on it asks for the pages too.
test.use({ serviceWorkers: "allow" });

interface Plan {
  path: string;
  args: { endpoint: string; times: number[] };
}

test("a reader turns the prayers on and off, and the server learns of the times alone", async ({
  page,
  context,
}) => {
  await reader(page, context);
  const told: Plan[] = [];
  await page.route("**/api/mutation", (route) => {
    told.push(route.request().postDataJSON());
    return route.fulfill({
      json: { status: "success", value: Date.now() },
      headers: { "access-control-allow-origin": "*" },
    });
  });
  // Playwright's Chromium has no push service behind it, and says no to notifications whatever it is told.
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    Object.defineProperty(Notification, "permission", { get: () => "granted" });
    let subscription: object | null = null;
    const endpoint = "https://fcm.googleapis.com/fcm/send/reader";
    PushManager.prototype.getSubscription = async () => subscription as PushSubscription | null;
    PushManager.prototype.subscribe = async (options) => {
      subscription = {
        endpoint,
        options: {
          ...options,
          applicationServerKey: Uint8Array.from(options?.applicationServerKey as Uint8Array).buffer,
        },
        unsubscribe: async () => {
          subscription = null;
          return true;
        },
      };
      return subscription as PushSubscription;
    };
  });
  // As a notification opens it.
  await page.goto("/?open=reminders");
  const section = page.getByRole("dialog");
  await expect(section.getByRole("button", { name: "المظهر والألوان" })).toBeVisible();
  test.skip(
    (await section.getByRole("button", { name: "الإشعارات" }).count()) === 0,
    "This build has no key for the reminders (NEXT_PUBLIC_VAPID_PUBLIC_KEY).",
  );
  await expect(page).toHaveURL("/");

  const all = section.getByRole("switch", { name: "الصلوات الخمس" });
  await all.click();
  await expect.poll(() => told.length).toBe(1);
  const { path, args } = told[0] as Plan;
  expect(path).toBe("push:plan");
  expect(Object.keys(args).sort()).toEqual(["endpoint", "times"]);
  // Five a day for forty days, but for those of today that passed, and the word that they ended.
  expect(args.times.length).toBeGreaterThan(190);
  expect(args.times.every((at) => at > Date.now() - 60_000)).toBe(true);

  // The visit after finds everything as it was, and tells the server again in case it lost the plan.
  await page.goto("/?open=reminders");
  // The sheet's code comes after the page: more than the usual 5 seconds on a busy machine.
  await expect(all).toBeChecked({ timeout: 15_000 });
  await expect.poll(() => told.length).toBe(2);
  expect(told[1]?.args.endpoint).toBe(args.endpoint);
  expect(told[1]?.args.times.length).toBeGreaterThan(190);
  await section.getByRole("button", { name: "العشاء" }).click();
  await expect.poll(() => told.length).toBe(3);
  expect(told[2]?.args.times.length).toBeLessThan(args.times.length);

  for (const name of ["الفجر", "الظهر", "العصر", "المغرب"])
    await section.getByRole("button", { name, exact: true }).click();
  await expect.poll(() => told.at(-1)?.args).toEqual({ endpoint: args.endpoint, times: [] });
  await expect.poll(() => page.evaluate(() => caches.has("aywabayan-reminders-v1"))).toBe(false);
});

test("reminders the browser holds back say so, and offer to ask only while it still can", async ({
  page,
  context,
}) => {
  await reader(page, context);
  await page.route("**/api/mutation", (route) => route.abort());
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    let permission: NotificationPermission = "default";
    Object.defineProperty(Notification, "permission", { get: () => permission });
    // Closed without an answer the first time, refused the second.
    let asked = 0;
    Notification.requestPermission = async () => {
      asked += 1;
      if (asked > 1) permission = "denied";
      return permission;
    };
  });
  await page.goto("/?open=reminders");
  const section = page.getByRole("dialog");
  await expect(section.getByRole("button", { name: "المظهر والألوان" })).toBeVisible();
  const door = section.getByRole("button", { name: "الإشعارات" });
  test.skip((await door.count()) === 0, "This build has no key for the reminders.");
  const card = section.getByRole("alert");
  await expect(card).toHaveCount(0);
  await section.getByRole("switch", { name: "الصلوات الخمس" }).click();
  await expect(door).toContainText("متوقفة: تحتاج إلى إذن");
  await card.getByRole("button", { name: "السماح" }).click();
  await expect(card).toContainText("إعدادات المتصفح");
  await expect(card.getByRole("button")).toHaveCount(0);
});
