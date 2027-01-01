import { once } from "node:events";
import { createServer, type IncomingMessage, request as toSite } from "node:http";
import type { AddressInfo } from "node:net";
import { expect, type Page, test } from "@playwright/test";
import { catalog, pageOf } from "./reader";

// What the service worker shows a reader who comes back on a slow network (public/sw.js `takeHome`). Without a route of
// Playwright's, which would turn off the cache of the browser that the code of the copy is in.
test.use({ serviceWorkers: "allow" });

/** What the files of the copy that the worker keeps start with (public/sw.js); nothing without a copy. */
const copied = (page: Page) =>
  page.evaluate(async () => {
    const copy = await caches.match("/", { cacheName: "aywabayan-home-v1" });
    const [, name = ""] = /static\/chunks\/(new-)?/.exec((await copy?.text()) ?? "") ?? [];
    return copy ? name : null;
  });

/** What the site at [origin], and no other, answers at [path]. */
async function answerOf(origin: string, path: string) {
  const { hostname, port } = new URL(origin);
  const [answer] = (await once(toSite({ hostname, port, path }).end(), "response")) as [
    IncomingMessage,
  ];
  return { answer, body: Buffer.concat(await answer.toArray()) };
}

/** The site behind a server of the test's own, whose slowness and deployments the worker and the browser's cache see. */
async function edge(origin: string) {
  const state = {
    /** What the names of the deployment's files start with. */
    deployed: "",
    /** How long a visit waits for its page; the worker's own requests do not. */
    slow: async () => {},
    /** Whether a deployment takes the files of the one before it away, as on the real site. */
    takes: true,
    /** The files of the code that were asked for. */
    asked: [] as string[],
  };
  const server = createServer(async (request, response) => {
    const path = new URL(request.url ?? "/", origin).pathname;
    const chunk = path.startsWith("/_next/static/chunks/");
    if (chunk) state.asked.push(path);
    const older = chunk && !path.includes(state.deployed);
    if (older && state.takes) return void response.writeHead(404).end();
    const pack = /^\/api\/mushaf\/(?:(catalog)|page\/(\d+))$/.exec(path);
    if (pack) {
      const headers = { "Content-Type": "application/json", "Cache-Control": "max-age=86400" };
      return void response
        .writeHead(200, headers)
        .end(JSON.stringify(pack[1] ? catalog() : pageOf(pack[2] ?? "1")));
    }
    if (/^\/api\/mushaf\/(lines|ornaments|frames)\//.test(path))
      return void response
        .writeHead(200, { "Content-Type": "image/svg+xml" })
        .end('<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"></svg>');
    const page = request.headers.accept?.includes("text/html");
    if (page) await state.slow();
    const { answer, body } = await answerOf(origin, path.replace(state.deployed, ""));
    const type = answer.headers["content-type"] ?? "";
    const headers = {
      "Content-Type": type,
      "Cache-Control": answer.headers["cache-control"] ?? "no-store",
    };
    response
      .writeHead(answer.statusCode ?? 500, headers)
      .end(
        state.deployed && !older && /html|javascript/.test(type)
          ? body.toString().replaceAll("static/chunks/", `static/chunks/${state.deployed}`)
          : body,
      );
  }).listen(0);
  await once(server, "listening");
  return { state, server, url: `http://localhost:${(server.address() as AddressInfo).port}` };
}

/** The files that the home page of the deployment of now loads, but for the script of older browsers. */
async function codeOf(url: string) {
  const html = await (await fetch(url)).text();
  const files = html.matchAll(/(?:src|href)="(\/_next\/static\/[^"]+)"(?! noModule)/g);
  return [...new Set(Array.from(files, ([, path = ""]) => path))];
}

const never = () => new Promise<void>(() => {});

/** Has [page] open the reader past its first visit. Answers how to wait for a page of it. */
async function reader(page: Page) {
  // The font host stays out of it. A route would be shorter, and turn the browser's cache off.
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("reader-news", "1");
    const ask = window.fetch;
    window.fetch = (input, init) =>
      String(input).startsWith("https://")
        ? Promise.reject(new TypeError("Failed to fetch"))
        : ask(input, init);
  });
  /** Whether the page came from the copy: the server names the page in the HTML of its address (page-hint.ts). */
  return async (n: number) => {
    await expect(page).toHaveTitle(new RegExp(n.toLocaleString("ar-EG")));
    await expect(page.getByRole("button", { name: "الوضع: المصحف" })).toBeVisible();
    return (await page.locator('meta[name="mushaf-page"]').count()) ? "network" : "copy";
  };
}

test("a slow network opens the reader's last copy, and an older deployment's leads to the new one", async ({
  page,
  baseURL,
}) => {
  const { state, server, url } = await edge(baseURL ?? "");
  const opened = await reader(page);
  await page.goto(`${url}/page/50`);
  expect(await opened(50)).toBe("network");
  await expect.poll(() => copied(page)).toBe("");
  state.slow = never;
  await page.goto(`${url}/page/53`);
  expect(await opened(53)).toBe("copy");
  // The worker keeps the next one a moment after this page is there.
  await expect.poll(() => copied(page)).toBe("");

  state.deployed = "new-";
  await page.goto(`${url}/page/54`);
  expect(await opened(54)).toBe("copy");
  // The new one's files come here while the reader reads, and it is not kept: it has not run here.
  const code = await codeOf(url);
  expect(code.length).toBeGreaterThan(0);
  await expect.poll(() => code.filter((path) => !state.asked.includes(path))).toEqual([]);
  expect(await copied(page)).toBeNull();
  state.asked = [];
  // What it did not open while its deployment was there is gone, and one press away.
  state.slow = async () => {};
  await page.getByRole("button", { name: "الوضع: المصحف" }).click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await page.getByRole("button", { name: "تحديث", exact: true }).click();
  await expect(page.locator('script[src*="/chunks/new-"]').first()).toBeAttached();
  expect(await opened(54)).toBe("network");
  expect(code.filter((path) => state.asked.includes(path))).toEqual([]);

  await expect.poll(() => copied(page)).toBe("new-");
  state.slow = never;
  await page.goto(`${url}/page/55`);
  expect(await opened(55)).toBe("copy");
  await expect(page.locator('script[src*="/chunks/new-"]').first()).toBeAttached();
  // The copy has the title of no place. That of the page follows its turns at once, the address of a quick run a little
  // later (reader/entries.ts): both end on the same page, and a reload keeps them.
  for (let n = 56; n <= 70; n++) {
    await page.keyboard.press("ArrowLeft");
    await expect(page).toHaveTitle(new RegExp(n.toLocaleString("ar-EG")));
  }
  await expect(page).toHaveURL(`${url}/page/70`);
  expect(await opened(70)).toBe("copy");
  state.slow = async () => {};
  await page.reload();
  expect(await opened(70)).toBe("network");
  await expect(page).toHaveURL(`${url}/page/70`);

  server.closeAllConnections();
  server.close();
});

/** Has [page] on the last copy, at page 53, while the site has moved on to "new-". Answers once its files are here. */
async function movedOn(page: Page, { state, url }: Awaited<ReturnType<typeof edge>>) {
  const opened = await reader(page);
  await page.goto(`${url}/page/50`);
  await opened(50);
  await expect.poll(() => copied(page)).toBe("");
  state.slow = never;
  state.deployed = "new-";
  await page.goto(`${url}/page/53`);
  expect(await opened(53)).toBe("copy");
  state.slow = async () => {};
  const code = await codeOf(url);
  const came = () =>
    expect.poll(() => code.filter((path) => !state.asked.includes(path))).toEqual([]);
  return { opened, came };
}

test("the reader offers the new site once it is here, and loads it at the same place", async ({
  page,
  baseURL,
}) => {
  const site = await edge(baseURL ?? "");
  const { opened, came } = await movedOn(page, site);
  await page.keyboard.press("ArrowLeft");
  await opened(54);
  await came();
  const offer = page.locator(".notice", { hasText: "يوجد تحديث جديد للموقع" });
  await offer.getByRole("button", { name: "تحديث" }).click();
  await expect(page.locator('script[src*="/chunks/new-"]').first()).toBeAttached();
  expect(await opened(54)).toBe("network");
  await expect(page).toHaveURL(`${site.url}/page/54`);
  // The new one runs, and has nothing to offer.
  await expect.poll(() => copied(page)).toBe("new-");

  site.server.closeAllConnections();
  site.server.close();
});

test("the offer of the new site waits for what the reader is at", async ({ page, baseURL }) => {
  const site = await edge(baseURL ?? "");
  // The microphone is asked for, and nobody answers.
  await page.addInitScript(() => {
    navigator.mediaDevices.getUserMedia = () => new Promise(() => {});
  });
  await page.clock.install();
  // The sheet and the players of this page are to come, though the site has moved on.
  site.state.takes = false;
  const { came } = await movedOn(page, site);
  const button = (name: string) => page.getByRole("button", { name, exact: true });
  const offer = page.getByText("يوجد تحديث جديد للموقع");
  /** Long past the moment that the offer takes to come. Between two of these no time passes. */
  const nothing = async () => {
    await page.clock.runFor(5000);
    await expect(offer).toHaveCount(0);
  };
  await button("البحث").click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await came();
  await page.clock.pauseAt(Date.now() + 60_000);
  await nothing();

  await page.keyboard.press("Escape");
  // It takes a moment to close, a shorter one than the offer does to come.
  await page.clock.runFor(300);
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await button("التمرير التلقائي").click();
  await expect(button("إنهاء التمرير التلقائي")).toBeVisible();
  await nothing();

  await button("إنهاء التمرير التلقائي").click();
  await button("استماع").click();
  await expect(button("إنهاء التلاوة")).toBeVisible();
  await nothing();

  await button("إنهاء التلاوة").click();
  await button("تتبّع قراءتي").click();
  await button("بدء التتبّع").click();
  await expect(button("إنهاء تتبّع قراءتي")).toBeVisible();
  await nothing();

  await button("إنهاء تتبّع قراءتي").click();
  await button("الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الاستماع" }).click();
  // No station answers: it goes on trying.
  await page.route("https://**", () => {});
  await button("الإذاعة").click();
  // The listening screen, which stays until the radio's has come, has buttons of the same names.
  await expect(page.getByRole("heading", { name: "الإذاعة" })).toBeVisible();
  await page.getByRole("button", { name: /^تشغيل / }).click();
  await expect(button("إيقاف مؤقّت")).toBeVisible();
  // The radio goes on in the mushaf, until the memorization ends it.
  await button("رجوع").click();
  await button("رجوع").click();
  await expect(button("الوضع: المصحف")).toBeVisible();
  await nothing();

  await button("الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await expect(button("إظهار الآية التالية")).toBeVisible();
  await nothing();

  await page.keyboard.press("Escape");
  await expect(button("الوضع: المصحف")).toBeVisible();
  await page.clock.runFor(1000);
  await expect(offer).toBeVisible();

  site.server.closeAllConnections();
  site.server.close();
});

test("a connection that does not answer opens the downloaded reader, with the code of its own deployment", async ({
  page,
  baseURL,
}) => {
  const { state, server, url } = await edge(baseURL ?? "");
  const opened = await reader(page);
  await page.goto(`${url}/page/50`);
  await opened(50);
  // What «تنزيل» keeps (reader/offline.tsx), without the 604 pages.
  await page.evaluate(async () => {
    const cache = await caches.open("aywabayan-reader-v1");
    await cache.addAll(["/api/mushaf/catalog", "/api/mushaf/page/57"]);
    const kept = new Set<string>();
    const follow = async (text: string): Promise<unknown> =>
      Promise.all(
        Array.from(text.matchAll(/static\/(chunks\/[\w.~-]+)/g), async ([, file]) => {
          const path = `/_next/static/${file}`;
          if (kept.has(path)) return;
          kept.add(path);
          const response = await fetch(path);
          if (!response.ok) return;
          await cache.put(path, response.clone());
          if (/\.(?:js|css)$/.test(path)) await follow(await response.text());
        }),
      );
    const shell = await fetch("/");
    await follow(await shell.clone().text());
    await cache.put("/", shell);
  });

  state.deployed = "new-";
  let asked = 0;
  state.slow = () => {
    asked++;
    return never();
  };
  await page.goto(`${url}/page/57?mode=reading`);
  expect(await opened(57)).toBe("copy");
  expect(asked).toBe(1);
  // The server no longer has this deployment's code, and the download has all of it.
  await page.getByRole("button", { name: "الوضع: المصحف" }).click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await expect(page.locator(".practice-stage")).toBeVisible();

  state.slow = async () => {};
  await page.reload();
  await expect(page.locator('script[src*="/chunks/new-"]').first()).toBeAttached();

  server.closeAllConnections();
  server.close();
});
